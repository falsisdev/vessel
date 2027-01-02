package dev.falsis.vessel.data

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.falsis.vessel.ChallengeWebViewActivity
import org.json.JSONObject
import uniffi.vessel_ffi.FfiChallengeResolver
import uniffi.vessel_ffi.FfiDomainSession
import uniffi.vessel_ffi.FfiException
import uniffi.vessel_ffi.FfiWebViewFetchOutcome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Android System WebView implementation of Rust's `FfiChallengeResolver`.
 *
 * - Phones / Tablets: silent background attempt -> interactive `ChallengeWebViewActivity` on user tap.
 * - Android TV (Phase 1): silent attempt only when `FEATURE_WEBVIEW` exists and RAM >= 2048 MB;
 *   never opens an interactive cursor-unfriendly WebView dialog.
 */
class WebViewChallengeResolver(private val context: Context) : FfiChallengeResolver {
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun isTvDevice(): Boolean {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    private fun totalRamMb(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem / (1024L * 1024L)
    }

    override fun isAvailable(): Boolean {
        val hasWebView = context.packageManager.hasSystemFeature(PackageManager.FEATURE_WEBVIEW)
        if (!hasWebView) return false
        return if (isTvDevice()) totalRamMb() >= 2048L else true
    }

    override fun supportsInteractive(): Boolean {
        return isAvailable() && !isTvDevice()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun resolveSilent(url: String, timeoutMs: ULong): FfiWebViewFetchOutcome {
        if (!isAvailable()) {
            return FfiWebViewFetchOutcome.NeedsInteractive
        }
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
            ?: throw FfiException.Vessel("[VesselInvalidInputError]: invalid WebView URL")
        val targetHost = (parsed.host ?: "").lowercase(Locale.ROOT).trimEnd('.')
        val allowedSuffix = parentDomainSuffix(targetHost)
        val boundedMs = timeoutMs.toLong().coerceIn(1_000L, 15_000L)

        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<FfiWebViewFetchOutcome>(FfiWebViewFetchOutcome.NeedsInteractive)
        val webViewRef = AtomicReference<WebView?>(null)
        val settled = AtomicReference(false)
        val pollRunnableRef = AtomicReference<Runnable?>(null)

        fun finish(outcome: FfiWebViewFetchOutcome) {
            if (!settled.compareAndSet(false, true)) return
            resultRef.set(outcome)
            pollRunnableRef.get()?.let { mainHandler.removeCallbacks(it) }
            mainHandler.post {
                webViewRef.getAndSet(null)?.let { wv ->
                    runCatching {
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.removeAllViews()
                        wv.destroy()
                    }
                }
            }
            latch.countDown()
        }

        mainHandler.post {
            try {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                val wv = WebView(context.applicationContext)
                webViewRef.set(wv)
                cm.setAcceptThirdPartyCookies(wv, true)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_NO_CACHE
                }
                val userAgent = wv.settings.userAgentString ?: DEFAULT_UA
                wv.setDownloadListener { _, _, _, _, _ -> }
                wv.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val reqUri = request?.url ?: return true
                        return !isAllowedNavigation(reqUri, allowedSuffix)
                    }
                }

                val probeJs = """
                    (function() {
                      try {
                        if (document.readyState !== 'complete') return null;
                        var t = (document.title || '').toLowerCase();
                        var h = (document.documentElement && document.documentElement.outerHTML) || '';
                        var hl = h.slice(0, 32768).toLowerCase();
                        var inCf =
                          t.indexOf('just a moment') !== -1 ||
                          t.indexOf('bir dakika') !== -1 ||
                          t.indexOf('attention required') !== -1 ||
                          t.indexOf('checking your browser') !== -1 ||
                          hl.indexOf('/cdn-cgi/challenge-platform/') !== -1 ||
                          hl.indexOf('window._cf_chl_opt') !== -1 ||
                          hl.indexOf('challenges.cloudflare.com/turnstile') !== -1 ||
                          hl.indexOf('id="challenge-running"') !== -1 ||
                          hl.indexOf('id="cf-challenge-running"') !== -1;
                        if (inCf) return 'CHALLENGE';
                        return JSON.stringify({
                          url: String(location.href || ''),
                          ct: document.contentType || 'text/html',
                          html: h.length > 2097152 ? h.slice(0, 2097152) : h
                        });
                      } catch (e) {
                        return null;
                      }
                    })();
                """.trimIndent()

                val pollTask = object : Runnable {
                    override fun run() {
                        if (settled.get()) return
                        wv.evaluateJavascript(probeJs) { raw ->
                            if (settled.get()) return@evaluateJavascript
                            if (raw != null && raw != "null" && raw != "\"CHALLENGE\"") {
                                runCatching {
                                    val decoded = JSONObject("{\"v\":$raw}").getString("v")
                                    val payload = JSONObject(decoded)
                                    val finalUrl = payload.optString("url", url)
                                    val ct = payload.optString("ct", "text/html")
                                    val html = payload.optString("html", "")
                                    val cookies = cm.getCookie(finalUrl).orEmpty()
                                        .ifEmpty { cm.getCookie(url).orEmpty() }
                                    cm.flush()
                                    val session = buildSession(targetHost, cookies, userAgent)
                                    finish(
                                        FfiWebViewFetchOutcome.Solved(
                                            session = session,
                                            status = 200u,
                                            finalUrl = finalUrl,
                                            body = html.toByteArray(Charsets.UTF_8),
                                            contentType = ct,
                                        ),
                                    )
                                }
                            } else {
                                mainHandler.postDelayed(this, 350L)
                            }
                        }
                    }
                }
                pollRunnableRef.set(pollTask)
                wv.loadUrl(url)
                mainHandler.postDelayed(pollTask, 600L)
            } catch (_: Throwable) {
                finish(FfiWebViewFetchOutcome.NeedsInteractive)
            }
        }

        val completed = latch.await(boundedMs, TimeUnit.MILLISECONDS)
        if (!completed) {
            finish(FfiWebViewFetchOutcome.NeedsInteractive)
        }
        return resultRef.get()
    }

    override fun resolveInteractive(url: String, timeoutMs: ULong): FfiDomainSession {
        if (!supportsInteractive()) {
            throw FfiException.Vessel("[VesselNetworkError]: Interactive browser verification is not supported on this device")
        }
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
            ?: throw FfiException.Vessel("[VesselInvalidInputError]: invalid WebView URL")
        val targetHost = (parsed.host ?: "").lowercase(Locale.ROOT).trimEnd('.')
        val requestId = UUID.randomUUID().toString()
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<Result<FfiDomainSession>?>(null)

        pendingInteractive[requestId] = { outcome ->
            if (resultRef.compareAndSet(null, outcome)) {
                latch.countDown()
            }
        }

        try {
            val intent = Intent(context, ChallengeWebViewActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(ChallengeWebViewActivity.EXTRA_REQUEST_ID, requestId)
                putExtra(ChallengeWebViewActivity.EXTRA_URL, url)
                putExtra(ChallengeWebViewActivity.EXTRA_HOST, targetHost)
            }
            runCatching {
                context.startActivity(intent)
            }.getOrElse { err ->
                throw FfiException.Vessel(
                    "[VesselNetworkError]: Failed to open verification window: ${err.message ?: err.javaClass.simpleName}",
                )
            }

            val boundedMs = timeoutMs.toLong().coerceIn(5_000L, 120_000L)
            if (!latch.await(boundedMs, TimeUnit.MILLISECONDS)) {
                throw FfiException.Vessel("[VesselTimeoutError]: request timed out")
            }
            return resultRef.get()?.getOrThrow()
                ?: throw FfiException.Vessel("[VesselCancelledError]: operation cancelled")
        } finally {
            pendingInteractive.remove(requestId)
        }
    }

    override fun clearCookies() {
        val latch = CountDownLatch(1)
        mainHandler.post {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies {
                    runCatching { cm.flush() }
                    latch.countDown()
                }
            }.onFailure {
                latch.countDown()
            }
        }
        latch.await(3_000L, TimeUnit.MILLISECONDS)
    }

    companion object {
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val DEFAULT_TTL_MS = 4L * 60L * 60L * 1000L

        private val pendingInteractive =
            ConcurrentHashMap<String, (Result<FfiDomainSession>) -> Unit>()

        internal fun completeInteractive(requestId: String, result: Result<FfiDomainSession>) {
            pendingInteractive.remove(requestId)?.invoke(result)
        }

        internal fun parentDomainSuffix(host: String): String {
            val clean = host.trim().trimEnd('.').lowercase(Locale.ROOT)
            val parts = clean.split('.')
            return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts[parts.size - 1]}" else clean
        }

        internal fun isAllowedNavigation(uri: Uri, allowedSuffix: String): Boolean {
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            if (scheme == "about" || scheme == "data" || scheme == "blob") return true
            if (scheme != "http" && scheme != "https") return false
            val host = (uri.host ?: return false).trim().trimEnd('.').lowercase(Locale.ROOT)
            return host == allowedSuffix ||
                host.endsWith(".$allowedSuffix") ||
                host == "cloudflare.com" ||
                host.endsWith(".cloudflare.com") ||
                host.endsWith(".cloudflareinsights.com")
        }

        internal fun isChallengeTitle(title: String?): Boolean {
            val lower = title.orEmpty().lowercase(Locale.ROOT)
            return lower.contains("just a moment") ||
                lower.contains("bir dakika") ||
                lower.contains("attention required") ||
                lower.contains("checking your browser")
        }

        internal fun buildSession(host: String, cookies: String, userAgent: String): FfiDomainSession {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val now = System.currentTimeMillis()
            return FfiDomainSession(
                host = host.trim().trimEnd('.').lowercase(Locale.ROOT),
                cookieHeader = cookies.trim(),
                userAgent = userAgent.trim().ifEmpty { DEFAULT_UA },
                createdAt = fmt.format(Date(now)),
                expiresAt = fmt.format(Date(now + DEFAULT_TTL_MS)),
            )
        }
    }
}
