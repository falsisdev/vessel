package dev.falsis.vessel.ui.components

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvDevice
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.delay

fun extractYoutubeVideoId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = url.trim()
    val patterns = listOf(
        Regex("""(?:youtube\.com/watch\?v=|youtu\.be/|youtube\.com/embed/|youtube\.com/shorts/)([A-Za-z0-9_-]{6,15})"""),
        Regex("""^([A-Za-z0-9_-]{11})$"""),
    )
    for (p in patterns) {
        val m = p.find(trimmed)
        if (m != null) return m.groupValues[1]
    }
    return null
}

private fun isDirectVideoUrl(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains(".webm")
}

/**
 * Muted looping background trailer layer.
 * Uses direct ExoPlayer stream via `vessel-proxy` (`/trailer/stream/{id}`) so YouTube iframe
 * Error 152/153 restrictions are bypassed cleanly on both Mobile and Android TV, with WebView
 * fallback only if direct stream extraction fails.
 */
@OptIn(UnstableApi::class)
@Composable
fun TrailerBackgroundLayer(
    trailerUrl: String?,
    enabled: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier,
    proxyBaseUrl: String? = null,
    onFirstFrame: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val repo = remember(context) { runCatching { VesselRepository.get(context) }.getOrNull() }
    val lowMem by repo?.lowMemoryPressure?.collectAsState() ?: remember { mutableStateOf(false) }
    val isLowRamDevice = remember(context) {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> lifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val effectiveActive = active && lifecycleResumed && !lowMem && !isLowRamDevice
    val resolvedProxy = remember(proxyBaseUrl) {
        proxyBaseUrl?.takeIf { it.isNotBlank() }
            ?: runCatching { repo?.engineInfo?.value?.proxyBaseUrl }.getOrNull()
    }
    val videoId = remember(trailerUrl) { extractYoutubeVideoId(trailerUrl) }
    val streamUrl = remember(trailerUrl, videoId, resolvedProxy) {
        when {
            trailerUrl.isNullOrBlank() -> null
            isDirectVideoUrl(trailerUrl) -> trailerUrl
            videoId != null && !resolvedProxy.isNullOrBlank() -> "${resolvedProxy.trimEnd('/')}/trailer/stream/$videoId"
            else -> null
        }
    }

    var delayedReady by remember(trailerUrl, enabled, effectiveActive) { mutableStateOf(false) }
    var streamFailed by remember(trailerUrl) { mutableStateOf(false) }
    var firstFrameReady by remember(trailerUrl) { mutableStateOf(false) }

    LaunchedEffect(trailerUrl, enabled, effectiveActive) {
        delayedReady = false
        firstFrameReady = false
        streamFailed = false
        if (enabled && effectiveActive && !trailerUrl.isNullOrBlank() && streamUrl != null) {
            delay(1000)
            delayedReady = true
        }
    }

    if (!enabled || !effectiveActive || !delayedReady || trailerUrl.isNullOrBlank() || streamUrl == null || streamFailed) {
        return
    }

    val player = remember(streamUrl) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_500, 6_000, 1_000, 2_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                setMediaItem(MediaItem.fromUri(streamUrl))
                prepare()
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (!firstFrameReady) {
                    firstFrameReady = true
                    onFirstFrame?.invoke()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                streamFailed = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            runCatching { player.release() }
        }
    }

    Box(modifier = modifier.alpha(if (firstFrameReady) 1f else 0f)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    isFocusable = false
                    isFocusableInTouchMode = false
                    isClickable = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
            },
        )
    }
}

/**
 * Interactive Modal Trailer Player (audio enabled) usable from Hero Spotlight and Details Screen.
 */
@OptIn(UnstableApi::class)
@Composable
fun TrailerPlayerDialog(
    trailerUrl: String?,
    title: String,
    proxyBaseUrl: String? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvDevice.current

    val resolvedProxy = remember(proxyBaseUrl) {
        proxyBaseUrl?.takeIf { it.isNotBlank() }
            ?: runCatching { VesselRepository.get(context).engineInfo.value?.proxyBaseUrl }.getOrNull()
    }
    val videoId = remember(trailerUrl) { extractYoutubeVideoId(trailerUrl) }
    val streamUrl = remember(trailerUrl, videoId, resolvedProxy) {
        when {
            trailerUrl.isNullOrBlank() -> null
            isDirectVideoUrl(trailerUrl) -> trailerUrl
            videoId != null && !resolvedProxy.isNullOrBlank() -> "${resolvedProxy.trimEnd('/')}/trailer/stream/$videoId"
            else -> null
        }
    }

    var useWebFallback by remember(trailerUrl) { mutableStateOf(streamUrl == null) }
    var isBuffering by remember(trailerUrl) { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.bgSurface,
            modifier = Modifier
                .fillMaxWidth(if (isTv) 0.85f else 0.94f)
                .widthIn(max = 880.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$title — ${VesselI18n.tr("details.trailer")}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!trailerUrl.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    val openTarget = if (videoId != null) {
                                        "https://www.youtube.com/watch?v=$videoId"
                                    } else trailerUrl
                                    runCatching { uriHandler.openUri(openTarget) }
                                },
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Harici Aç",
                                    tint = palette.textMuted,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = VesselI18n.tr("common.close"), tint = palette.textPrimary)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (streamUrl != null && !useWebFallback) {
                        val player = remember(streamUrl) {
                            ExoPlayer.Builder(context).build().apply {
                                volume = 1f
                                playWhenReady = true
                                setMediaItem(MediaItem.fromUri(streamUrl))
                                prepare()
                            }
                        }

                        DisposableEffect(player) {
                            val listener = object : Player.Listener {
                                override fun onPlaybackStateChanged(playbackState: Int) {
                                    isBuffering = playbackState == Player.STATE_BUFFERING
                                }

                                override fun onRenderedFirstFrame() {
                                    isBuffering = false
                                }

                                override fun onPlayerError(error: PlaybackException) {
                                    useWebFallback = true
                                }
                            }
                            player.addListener(listener)
                            onDispose {
                                player.removeListener(listener)
                                runCatching { player.release() }
                            }
                        }

                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = true
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    this.player = player
                                }
                            },
                            update = { view ->
                                if (view.player !== player) {
                                    view.player = player
                                }
                            },
                        )

                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    } else {
                        val fallbackUrl = remember(videoId, trailerUrl, resolvedProxy) {
                            when {
                                videoId != null && !resolvedProxy.isNullOrBlank() ->
                                    "${resolvedProxy.trimEnd('/')}/trailer/$videoId?muted=0&controls=1"
                                videoId != null ->
                                    "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&controls=1&playsinline=1&rel=0"
                                else -> trailerUrl.orEmpty()
                            }
                        }
                        if (fallbackUrl.isNotBlank()) {
                            TrailerWebView(
                                url = fallbackUrl,
                                interactive = true,
                                onReady = { isBuffering = false },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TrailerWebView(
    url: String,
    interactive: Boolean,
    onReady: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isFocusable = interactive
                isFocusableInTouchMode = interactive
                isClickable = interactive
                if (!interactive) {
                    setOnTouchListener { _, _ -> true }
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    userAgentString =
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                }

                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        return false
                    }

                    override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        onReady()
                    }
                }
                loadUrl(url)
            }
        },
        update = { view ->
            if (view.url != url) {
                view.loadUrl(url)
            }
        },
        onRelease = { view ->
            runCatching {
                view.stopLoading()
                view.loadUrl("about:blank")
                view.clearCache(true)
                view.destroy()
            }
        },
    )
}
