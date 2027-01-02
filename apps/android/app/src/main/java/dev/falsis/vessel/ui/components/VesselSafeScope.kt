package dev.falsis.vessel.ui.components

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.falsis.vessel.data.VesselRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob

/**
 * Returns a composition-scoped [CoroutineScope] backed by a [SupervisorJob] parented to the
 * current composition's [Job] and guarded by a [CoroutineExceptionHandler].
 *
 * Unlike bare `rememberCoroutineScope()`, an uncaught exception in any `scope.launch { ... }`
 * click handler will neither crash the Android process nor cancel sibling/future coroutines
 * in the same screen; instead it logs the failure and surfaces a non-fatal toast via [repo].
 */
@Composable
fun rememberSafeCoroutineScope(repo: VesselRepository? = null): CoroutineScope {
    val compositionScope = rememberCoroutineScope()
    return remember(compositionScope, repo) {
        val parentJob = compositionScope.coroutineContext[Job]
        val handler = CoroutineExceptionHandler { _, throwable ->
            if (throwable is CancellationException) return@CoroutineExceptionHandler
            Log.e("VesselUiScope", "Uncaught UI coroutine exception", throwable)
            repo?.notifyError(throwable, "Unexpected UI error")
        }
        CoroutineScope(SupervisorJob(parentJob) + Dispatchers.Main.immediate + handler)
    }
}
