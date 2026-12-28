//! Sandboxed QuickJS (`AsyncRuntime`) lifecycle, memory ceiling, and interrupt watchdog.

use std::fmt;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::time::{Duration, Instant};

use rquickjs::{AsyncContext, AsyncRuntime, CatchResultExt, FromJs};
use tokio::sync::{Mutex as AsyncMutex, watch};
use vessel_domain::{PluginId, VesselError, VesselResult};

/// Default per-plugin QuickJS heap ceiling (24 MiB on Android, 32 MiB on desktop).
#[cfg(target_os = "android")]
pub const DEFAULT_MEMORY_LIMIT_BYTES: usize = 24 * 1024 * 1024;

/// Default per-plugin QuickJS heap ceiling (32 MiB).
#[cfg(not(target_os = "android"))]
pub const DEFAULT_MEMORY_LIMIT_BYTES: usize = 32 * 1024 * 1024;

/// Default per-plugin QuickJS call stack limit (512 KiB).
pub const DEFAULT_MAX_STACK_SIZE_BYTES: usize = 512 * 1024;

/// Default per-call JS execution timeout (`15s`).
pub const DEFAULT_EXECUTION_TIMEOUT: Duration = Duration::from_secs(15);

/// Resource limits enforced on a single isolated plugin QuickJS runtime.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SandboxLimits {
    pub memory_limit_bytes: usize,
    pub max_stack_size_bytes: usize,
    pub execution_timeout: Duration,
}

impl Default for SandboxLimits {
    fn default() -> Self {
        Self {
            memory_limit_bytes: DEFAULT_MEMORY_LIMIT_BYTES,
            max_stack_size_bytes: DEFAULT_MAX_STACK_SIZE_BYTES,
            execution_timeout: DEFAULT_EXECUTION_TIMEOUT,
        }
    }
}

/// Snapshot of runtime memory usage reported by QuickJS.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SandboxMemoryStats {
    pub malloc_size: usize,
    pub malloc_limit: usize,
    pub memory_used_size: usize,
}

pub(crate) struct InterruptState {
    epoch: Instant,
    /// Relative nanosecond deadline from `epoch`; `0` means no active execution deadline.
    deadline_ns: AtomicU64,
    next_op_id: AtomicU64,
    active_op_id: AtomicU64,
    cancelled_op_id: AtomicU64,
    timed_out: AtomicBool,
    cancelled: AtomicBool,
    cancel_notify: tokio::sync::Notify,
}

impl InterruptState {
    fn new() -> Self {
        Self {
            epoch: Instant::now(),
            deadline_ns: AtomicU64::new(0),
            next_op_id: AtomicU64::new(1),
            active_op_id: AtomicU64::new(0),
            cancelled_op_id: AtomicU64::new(0),
            timed_out: AtomicBool::new(false),
            cancelled: AtomicBool::new(false),
            cancel_notify: tokio::sync::Notify::new(),
        }
    }

    fn arm(&self, timeout: Duration, op_id: u64) {
        self.timed_out.store(false, Ordering::Release);
        self.active_op_id.store(op_id, Ordering::Release);
        let now_ns = u64::try_from(self.epoch.elapsed().as_nanos()).unwrap_or(u64::MAX);
        let timeout_ns = u64::try_from(timeout.as_nanos()).unwrap_or(u64::MAX);
        // Reserve `0` as the disarmed sentinel so even `Duration::ZERO` triggers immediately.
        let deadline = now_ns.saturating_add(timeout_ns).max(1);
        self.deadline_ns.store(deadline, Ordering::Release);
    }

    fn disarm(&self) {
        self.deadline_ns.store(0, Ordering::Release);
        self.active_op_id.store(0, Ordering::Release);
    }

    fn trigger_timeout(&self) {
        self.timed_out.store(true, Ordering::Release);
        self.cancel_notify.notify_waiters();
    }

    fn trigger_cancel_op(&self, op_id: u64) {
        self.cancelled_op_id.store(op_id, Ordering::Release);
        self.cancel_notify.notify_waiters();
    }

    pub(crate) fn is_interrupted(&self) -> bool {
        if self.cancelled.load(Ordering::Acquire) || self.timed_out.load(Ordering::Acquire) {
            return true;
        }
        let active = self.active_op_id.load(Ordering::Acquire);
        active != 0 && self.cancelled_op_id.load(Ordering::Acquire) == active
    }

    pub(crate) async fn wait_interrupted(&self) {
        loop {
            let notified = self.cancel_notify.notified();
            if self.is_interrupted() {
                return;
            }
            notified.await;
            if self.is_interrupted() {
                return;
            }
        }
    }

    fn should_interrupt(&self) -> bool {
        if self.cancelled.load(Ordering::Acquire) || self.timed_out.load(Ordering::Acquire) {
            return true;
        }
        let active = self.active_op_id.load(Ordering::Acquire);
        if active != 0 && self.cancelled_op_id.load(Ordering::Acquire) == active {
            return true;
        }
        let deadline = self.deadline_ns.load(Ordering::Acquire);
        if deadline != 0 {
            let now_ns = u64::try_from(self.epoch.elapsed().as_nanos()).unwrap_or(u64::MAX);
            if now_ns >= deadline {
                self.timed_out.store(true, Ordering::Release);
                self.cancel_notify.notify_waiters();
                return true;
            }
        }
        false
    }
}

/// Shared crate-internal handle letting host SDK futures (`http`, `sleep`) abort cooperatively
/// without ever dropping an in-flight QuickJS `AsyncContext::async_with` future.
pub(crate) type SandboxInterrupt = Arc<InterruptState>;

/// Per-call cancellation handle for aborting an in-flight sandbox call without poisoning others.
#[derive(Clone)]
pub struct CallCancellation {
    op_id: u64,
    cancel_tx: Arc<watch::Sender<bool>>,
    interrupt: Arc<InterruptState>,
}

impl CallCancellation {
    /// Signals this specific invocation to abort cleanly.
    pub fn cancel(&self) {
        let _ = self.cancel_tx.send(true);
        if self.interrupt.active_op_id.load(Ordering::Acquire) == self.op_id {
            self.interrupt.trigger_cancel_op(self.op_id);
        }
    }

    /// Returns `true` if this call handle was already cancelled.
    pub fn is_cancelled(&self) -> bool {
        *self.cancel_tx.borrow()
    }

    async fn cancelled(&self) {
        let mut rx = self.cancel_tx.subscribe();
        let _ = rx.wait_for(|cancelled| *cancelled).await;
    }
}

struct ExecutionGuard<'a>(&'a InterruptState);

impl Drop for ExecutionGuard<'_> {
    fn drop(&mut self) {
        self.0.disarm();
    }
}

fn map_qjs_err(plugin_id: &PluginId, err: rquickjs::Error) -> VesselError {
    VesselError::PluginRuntime {
        plugin_id: plugin_id.to_string(),
        message: err.to_string(),
    }
}

/// Isolated `rquickjs` sandbox owning its own `AsyncRuntime` and `AsyncContext`.
///
/// Each active plugin runs inside its own `PluginSandbox` so slow or misbehaving scripts cannot
/// block other plugins or exhaust host memory.
pub struct PluginSandbox {
    plugin_id: PluginId,
    limits: SandboxLimits,
    context: AsyncContext,
    runtime: AsyncRuntime,
    interrupt: Arc<InterruptState>,
    exec_lock: AsyncMutex<()>,
}

impl fmt::Debug for PluginSandbox {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("PluginSandbox")
            .field("plugin_id", &self.plugin_id)
            .field("limits", &self.limits)
            .finish_non_exhaustive()
    }
}

impl PluginSandbox {
    /// Provisions a new isolated QuickJS runtime and full ES context with enforced resource limits.
    pub async fn new(plugin_id: PluginId, limits: SandboxLimits) -> VesselResult<Self> {
        let runtime = AsyncRuntime::new().map_err(|err| map_qjs_err(&plugin_id, err))?;
        runtime.set_memory_limit(limits.memory_limit_bytes).await;
        runtime
            .set_max_stack_size(limits.max_stack_size_bytes)
            .await;

        let interrupt = Arc::new(InterruptState::new());
        let interrupt_hook = Arc::clone(&interrupt);
        runtime
            .set_interrupt_handler(Some(Box::new(move || interrupt_hook.should_interrupt())))
            .await;

        let context = AsyncContext::full(&runtime)
            .await
            .map_err(|err| map_qjs_err(&plugin_id, err))?;

        Ok(Self {
            plugin_id,
            limits,
            context,
            runtime,
            interrupt,
            exec_lock: AsyncMutex::new(()),
        })
    }

    /// Creates a scoped per-call cancellation handle that does not poison subsequent sandbox calls.
    pub fn new_call_cancellation(&self) -> CallCancellation {
        let op_id = self.interrupt.next_op_id.fetch_add(1, Ordering::Relaxed);
        let (cancel_tx, _) = watch::channel(false);
        CallCancellation {
            op_id,
            cancel_tx: Arc::new(cancel_tx),
            interrupt: Arc::clone(&self.interrupt),
        }
    }

    /// Provisions a new sandbox using Vessel's default 32 MiB / 15s limits.
    pub async fn with_defaults(plugin_id: PluginId) -> VesselResult<Self> {
        Self::new(plugin_id, SandboxLimits::default()).await
    }

    /// Identifier of the plugin isolated inside this sandbox.
    pub fn plugin_id(&self) -> &PluginId {
        &self.plugin_id
    }

    /// Active memory, stack, and execution timeout configuration.
    pub fn limits(&self) -> SandboxLimits {
        self.limits
    }

    /// Exposes the interrupt handle for cooperative cancellation inside host SDK async calls.
    pub(crate) fn interrupt_state(&self) -> SandboxInterrupt {
        Arc::clone(&self.interrupt)
    }

    /// Signals any in-flight JS execution to abort at the next QuickJS interrupt checkpoint.
    pub fn cancel(&self) {
        self.interrupt.cancelled.store(true, Ordering::Release);
        self.interrupt.cancel_notify.notify_waiters();
    }

    /// Clears a previous cancellation signal before starting a fresh operation.
    pub fn reset_cancel(&self) {
        self.interrupt.cancelled.store(false, Ordering::Release);
    }

    /// Returns a snapshot of QuickJS memory allocation counters for this runtime.
    pub async fn memory_stats(&self) -> SandboxMemoryStats {
        let usage = self.runtime.memory_usage().await;
        SandboxMemoryStats {
            malloc_size: usize::try_from(usage.malloc_size.max(0)).unwrap_or(usize::MAX),
            malloc_limit: usize::try_from(usage.malloc_limit.max(0)).unwrap_or(usize::MAX),
            memory_used_size: usize::try_from(usage.memory_used_size.max(0)).unwrap_or(usize::MAX),
        }
    }

    /// Triggers QuickJS cyclic garbage collection inside this runtime.
    pub async fn run_gc(&self) {
        self.runtime.run_gc().await;
    }

    /// Registers an ES module resolver and loader on this runtime.
    pub(crate) async fn set_loader<R, L>(&self, resolver: R, loader: L)
    where
        R: rquickjs::loader::Resolver + 'static,
        L: rquickjs::loader::Loader + 'static,
    {
        self.runtime.set_loader(resolver, loader).await;
    }

    /// Evaluates a JavaScript snippet under this sandbox's timeout and memory constraints.
    pub async fn eval<T>(&self, script: &str) -> VesselResult<T>
    where
        T: for<'js> FromJs<'js> + Send + 'static,
    {
        self.eval_with_timeout(script, self.limits.execution_timeout)
            .await
    }

    /// Evaluates a JavaScript snippet with a caller-supplied per-call timeout override.
    pub async fn eval_with_timeout<T>(&self, script: &str, timeout: Duration) -> VesselResult<T>
    where
        T: for<'js> FromJs<'js> + Send + 'static,
    {
        let source = script.to_owned();
        self.run_in_context(timeout, async |ctx| {
            ctx.eval::<T, _>(source)
                .catch(&ctx)
                .map_err(|err| err.to_string())
        })
        .await
    }

    /// Runs an async closure against the sandbox's `Ctx` under active timeout, cancel, and error rules.
    pub(crate) async fn run_in_context<F, R>(&self, timeout: Duration, f: F) -> VesselResult<R>
    where
        F: for<'js> AsyncFnOnce(rquickjs::Ctx<'js>) -> Result<R, String> + Send,
        R: Send + 'static,
    {
        self.run_in_context_cancellable(timeout, None, f).await
    }

    /// Runs an async closure against `Ctx` with an optional per-call `CallCancellation`.
    pub(crate) async fn run_in_context_cancellable<F, R>(
        &self,
        timeout: Duration,
        cancel: Option<&CallCancellation>,
        f: F,
    ) -> VesselResult<R>
    where
        F: for<'js> AsyncFnOnce(rquickjs::Ctx<'js>) -> Result<R, String> + Send,
        R: Send + 'static,
    {
        if self.interrupt.cancelled.load(Ordering::Acquire)
            || cancel.is_some_and(CallCancellation::is_cancelled)
        {
            return Err(VesselError::Cancelled);
        }

        let _exec_guard = match cancel {
            Some(c) => {
                tokio::select! {
                    biased;
                    () = c.cancelled() => return Err(VesselError::Cancelled),
                    res = tokio::time::timeout(timeout, self.exec_lock.lock()) => match res {
                        Ok(guard) => guard,
                        Err(_) => return Err(VesselError::Timeout),
                    }
                }
            }
            None => tokio::time::timeout(timeout, self.exec_lock.lock())
                .await
                .map_err(|_| VesselError::Timeout)?,
        };

        if self.interrupt.cancelled.load(Ordering::Acquire)
            || cancel.is_some_and(CallCancellation::is_cancelled)
        {
            return Err(VesselError::Cancelled);
        }

        let op_id = cancel.map_or(0, |c| c.op_id);
        self.interrupt.arm(timeout, op_id);
        let _guard = ExecutionGuard(&self.interrupt);

        if cancel.is_some_and(CallCancellation::is_cancelled) {
            return Err(VesselError::Cancelled);
        }

        // Never drop `AsyncContext::async_with` mid-flight via `tokio::select!` or `timeout`:
        // aborting QuickJS futures corrupts runtime state and crashes the process on back press.
        // Instead, signal timeout/cancel cooperatively via `InterruptState` so both QuickJS's
        // interrupt handler and in-flight host async calls (`http`, `sleep`) unwind cleanly.
        let watchdog_interrupt = Arc::clone(&self.interrupt);
        let watchdog_cancel = cancel.cloned();
        let watchdog = tokio::spawn(async move {
            match watchdog_cancel {
                Some(c) => {
                    tokio::select! {
                        () = tokio::time::sleep(timeout) => {
                            watchdog_interrupt.trigger_timeout();
                        }
                        () = c.cancelled() => {
                            watchdog_interrupt.trigger_cancel_op(c.op_id);
                        }
                    }
                }
                None => {
                    tokio::time::sleep(timeout).await;
                    watchdog_interrupt.trigger_timeout();
                }
            }
        });

        let eval_result = self.context.async_with(f).await;
        watchdog.abort();

        let was_timed_out = self.interrupt.timed_out.load(Ordering::Acquire);
        let was_cancelled = self.interrupt.cancelled.load(Ordering::Acquire)
            || (op_id != 0 && self.interrupt.cancelled_op_id.load(Ordering::Acquire) == op_id)
            || cancel.is_some_and(CallCancellation::is_cancelled);

        match eval_result {
            Ok(value) => {
                if was_cancelled {
                    Err(VesselError::Cancelled)
                } else if was_timed_out {
                    Err(VesselError::Timeout)
                } else {
                    Ok(value)
                }
            }
            Err(message) => {
                if was_timed_out {
                    Err(VesselError::Timeout)
                } else if was_cancelled {
                    Err(VesselError::Cancelled)
                } else if let Some(domain_err) =
                    crate::security::parse_domain_blocked_message(&message)
                {
                    Err(domain_err)
                } else if let Some(challenge_err) =
                    crate::security::parse_challenge_required_message(&message)
                {
                    Err(challenge_err)
                } else {
                    Err(VesselError::PluginRuntime {
                        plugin_id: self.plugin_id.to_string(),
                        message,
                    })
                }
            }
        }
    }

    /// Drains remaining pending QuickJS jobs, clears cyclic globals, and tears down the context before runtime drop.
    pub async fn shutdown(self) {
        let _ = self
            .eval_with_timeout::<()>(
                "try { delete globalThis.__vessel_provider; delete globalThis.__vessel_call; delete globalThis.vessel; } catch (_) {}",
                Duration::from_millis(250),
            )
            .await;
        let Self {
            context, runtime, ..
        } = self;
        runtime.idle().await;
        runtime.run_gc().await;
        drop(context);
        runtime.idle().await;
        runtime.run_gc().await;
    }
}

#[cfg(test)]
mod tests {
    use std::time::Duration;

    use vessel_domain::{PluginId, VesselError};

    use super::{
        DEFAULT_EXECUTION_TIMEOUT, DEFAULT_MEMORY_LIMIT_BYTES, PluginSandbox, SandboxLimits,
    };
    use crate::strip_typescript;

    fn anthology_id() -> PluginId {
        PluginId::new("anthology").expect("valid plugin id")
    }

    #[tokio::test]
    async fn executes_hello_vessel_and_typescript_output_in_isolated_sandbox() {
        let plugin_id = anthology_id();
        let sandbox = PluginSandbox::with_defaults(plugin_id.clone())
            .await
            .expect("create plugin sandbox");

        assert_eq!(
            sandbox.limits().memory_limit_bytes,
            DEFAULT_MEMORY_LIMIT_BYTES
        );
        assert_eq!(
            sandbox.limits().execution_timeout,
            DEFAULT_EXECUTION_TIMEOUT
        );

        let mem = sandbox.memory_stats().await;
        assert_eq!(mem.malloc_limit, DEFAULT_MEMORY_LIMIT_BYTES);

        let sum: i32 = sandbox.eval("1 + 1").await.expect("eval arithmetic");
        assert_eq!(sum, 2);

        let ts_source = r#"
            const greet = (target: string): string => `Hello ${target}`;
            greet("Vessel");
        "#;
        let compiled_js =
            strip_typescript(&plugin_id, "hello.ts", ts_source).expect("strip hello.ts");
        let greeting: String = sandbox.eval(&compiled_js).await.expect("eval greeting");
        assert_eq!(greeting, "Hello Vessel");

        // Built-in ES globals work without exposing OS/filesystem/process globals.
        let safe_globals: bool = sandbox
            .eval(
                "typeof std === 'undefined' && typeof os === 'undefined' && typeof process === 'undefined'",
            )
            .await
            .expect("check sandbox globals");
        assert!(safe_globals);

        sandbox.shutdown().await;
    }

    #[tokio::test]
    async fn enforces_memory_limit_when_plugin_allocates_excessive_ram() {
        let limits = SandboxLimits {
            memory_limit_bytes: 512 * 1024,
            ..SandboxLimits::default()
        };
        let sandbox = PluginSandbox::new(anthology_id(), limits)
            .await
            .expect("create low-memory sandbox");

        let err = sandbox
            .eval::<usize>(
                r#"
                const chunks = [];
                for (let i = 0; i < 64; i++) {
                    chunks.push("x".repeat(65536));
                }
                chunks.length;
                "#,
            )
            .await
            .expect_err("reject allocation exceeding 512 KiB limit");

        assert!(
            matches!(err, VesselError::PluginRuntime { ref plugin_id, .. } if plugin_id == "anthology"),
            "unexpected error: {err:?}"
        );

        sandbox.run_gc().await;
        sandbox.shutdown().await;
    }

    #[tokio::test]
    async fn interrupts_infinite_loop_on_execution_timeout() {
        let limits = SandboxLimits {
            execution_timeout: Duration::from_millis(40),
            ..SandboxLimits::default()
        };
        let sandbox = PluginSandbox::new(anthology_id(), limits)
            .await
            .expect("create short-timeout sandbox");

        let err = sandbox
            .eval::<()>("while (true) {}")
            .await
            .expect_err("interrupt infinite loop");
        assert_eq!(err, VesselError::Timeout);
        assert_eq!(err.to_string(), "[VesselTimeoutError]: request timed out");

        // Runtime remains usable cleanly after a timeout interrupt.
        let recovered: i32 = sandbox.eval("40 + 2").await.expect("recover after timeout");
        assert_eq!(recovered, 42);

        sandbox.shutdown().await;
    }

    #[tokio::test]
    async fn honours_explicit_cancellation_and_reset() {
        let sandbox = PluginSandbox::with_defaults(anthology_id())
            .await
            .expect("create sandbox");

        sandbox.cancel();
        let err = sandbox
            .eval::<i32>("1 + 1")
            .await
            .expect_err("cancel before eval");
        assert_eq!(err, VesselError::Cancelled);

        sandbox.reset_cancel();
        let value: String = sandbox
            .eval("'anthology-ok'")
            .await
            .expect("eval after reset_cancel");
        assert_eq!(value, "anthology-ok");

        sandbox.shutdown().await;
    }

    #[tokio::test]
    async fn call_cancellation_aborts_single_call_without_poisoning_subsequent_calls() {
        let sandbox = PluginSandbox::with_defaults(anthology_id())
            .await
            .expect("create sandbox");

        let cancel = sandbox.new_call_cancellation();
        let trigger = cancel.clone();
        std::thread::spawn(move || {
            std::thread::sleep(Duration::from_millis(25));
            trigger.cancel();
        });

        let err = sandbox
            .run_in_context_cancellable(Duration::from_secs(5), Some(&cancel), async |ctx| {
                ctx.eval::<(), _>("while (true) {}")
                    .map_err(|err| err.to_string())
            })
            .await
            .expect_err("abort infinite loop via scoped call cancel");
        assert_eq!(err, VesselError::Cancelled);

        let recovered: i32 = sandbox
            .eval("21 + 21")
            .await
            .expect("subsequent call on same sandbox must succeed");
        assert_eq!(recovered, 42);

        sandbox.shutdown().await;
    }

    #[tokio::test]
    async fn call_cancellation_unwinds_async_promise_without_dropping_context() {
        let sandbox = PluginSandbox::with_defaults(anthology_id())
            .await
            .expect("create sandbox");

        let interrupt = sandbox.interrupt_state();
        let cancel = sandbox.new_call_cancellation();
        let trigger = cancel.clone();
        tokio::spawn(async move {
            tokio::time::sleep(Duration::from_millis(30)).await;
            trigger.cancel();
        });

        let started = std::time::Instant::now();
        let err = sandbox
            .run_in_context_cancellable(Duration::from_secs(5), Some(&cancel), async move |ctx| {
                let wait_interrupt = std::sync::Arc::clone(&interrupt);
                ctx.globals()
                    .set(
                        "__test_wait",
                        rquickjs::Function::new(
                            ctx.clone(),
                            rquickjs::prelude::Async(move || {
                                let st = std::sync::Arc::clone(&wait_interrupt);
                                async move {
                                    tokio::select! {
                                        () = tokio::time::sleep(Duration::from_secs(10)) => {}
                                        () = st.wait_interrupted() => {}
                                    }
                                }
                            }),
                        )
                        .map_err(|e| e.to_string())?,
                    )
                    .map_err(|e| e.to_string())?;
                let promise: rquickjs::Promise<'_> = ctx
                    .eval("(async () => { await globalThis.__test_wait(); return 1; })()")
                    .map_err(|e| e.to_string())?;
                let _: i32 = promise.into_future().await.map_err(|e| e.to_string())?;
                Ok(())
            })
            .await
            .expect_err("async promise must cancel cooperatively");

        assert_eq!(err, VesselError::Cancelled);
        assert!(
            started.elapsed() < Duration::from_secs(2),
            "cancel should unwind promptly, took {:?}",
            started.elapsed()
        );

        let recovered: i32 = sandbox
            .eval("10 + 32")
            .await
            .expect("runtime must remain healthy after async cancel");
        assert_eq!(recovered, 42);

        sandbox.shutdown().await;
    }
}
