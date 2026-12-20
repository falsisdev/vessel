package dev.falsis.vessel

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import dev.falsis.vessel.data.WebViewChallengeResolver
import uniffi.vessel_ffi.FfiException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Visible full-screen WebView activity launched ONLY when the user explicitly taps
 * "Verify in Browser" on a phone or tablet.
 */
class ChallengeWebViewActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val finished = AtomicBoolean(false)
    private var webView: WebView? = null
    private var pollTask: Runnable? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        val host = intent.getStringExtra(EXTRA_HOST).orEmpty()
        if (requestId.isEmpty() || url.isEmpty()) {
            finish()
            return
        }

        title = host.ifEmpty { "Verification" }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                cancelAndFinish(requestId)
            }
        })

        val allowedSuffix = WebViewChallengeResolver.parentDomainSuffix(host)
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)

        val wv = WebView(this)
        webView = wv
        cm.setAcceptThirdPartyCookies(wv, true)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        val userAgent = wv.settings.userAgentString.orEmpty()
        wv.setDownloadListener { _, _, _, _, _ -> }

        var lastTitle = ""
        var sawChallenge = false
        var nonChallengeTicks = 0
        val startedAt = System.currentTimeMillis()

        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(view: WebView?, title: String?) {
                lastTitle = title.orEmpty()
                if (WebViewChallengeResolver.isChallengeTitle(lastTitle)) {
                    sawChallenge = true
                    nonChallengeTicks = 0
                }
            }
        }
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val uri = request?.url ?: return true
                return !WebViewChallengeResolver.isAllowedNavigation(uri, allowedSuffix)
            }
        }

        setContentView(wv)
        wv.loadUrl(url)

        val task = object : Runnable {
            override fun run() {
                if (finished.get()) return
                val cookies = cm.getCookie(wv.url ?: url).orEmpty()
                    .ifEmpty { cm.getCookie(url).orEmpty() }
                val hasClearance = cookies.contains("cf_clearance=", ignoreCase = true)
                if (!WebViewChallengeResolver.isChallengeTitle(lastTitle) && lastTitle.isNotBlank()) {
                    nonChallengeTicks++
                } else {
                    nonChallengeTicks = 0
                }

                val elapsed = System.currentTimeMillis() - startedAt
                if ((hasClearance && elapsed >= 1_200L) || (sawChallenge && nonChallengeTicks >= 3)) {
                    if (finished.compareAndSet(false, true)) {
                        cm.flush()
                        val session = WebViewChallengeResolver.buildSession(host, cookies, userAgent)
                        WebViewChallengeResolver.completeInteractive(requestId, Result.success(session))
                        finish()
                    }
                    return
                }
                mainHandler.postDelayed(this, 350L)
            }
        }
        pollTask = task
        mainHandler.postDelayed(task, 600L)
    }

    private fun cancelAndFinish(requestId: String) {
        if (finished.compareAndSet(false, true)) {
            WebViewChallengeResolver.completeInteractive(
                requestId,
                Result.failure(FfiException.Vessel("[VesselCancelledError]: operation cancelled")),
            )
            finish()
        }
    }

    override fun onDestroy() {
        pollTask?.let { mainHandler.removeCallbacks(it) }
        pollTask = null
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        if (requestId.isNotEmpty() && finished.compareAndSet(false, true)) {
            WebViewChallengeResolver.completeInteractive(
                requestId,
                Result.failure(FfiException.Vessel("[VesselCancelledError]: operation cancelled")),
            )
        }
        webView?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.removeAllViews()
                wv.destroy()
            }
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_REQUEST_ID = "vessel_cf_request_id"
        const val EXTRA_URL = "vessel_cf_url"
        const val EXTRA_HOST = "vessel_cf_host"
    }
}
