package dev.falsis.vessel.ui.screens.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MPV_DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

private class VesselMpvSurfaceView(
    context: Context,
    private val observer: MPV.EventObserver,
    private val onSurfaceReady: () -> Unit,
) : BaseMPVView(context, null) {
    @Volatile
    var initialized = false
        private set

    @Volatile
    var hasAttachedSurface = false
        private set

    @Volatile
    var viewDestroyed = false
        private set

    override fun initOptions() {
        // Hardware-decoded lightweight GPU pipeline on Android/TV
        mpv.setOptionString("profile", "fast")
        mpv.setOptionString("vo", "gpu")
        mpv.setOptionString("gpu-context", "android")
        mpv.setOptionString("opengl-es", "yes")
        mpv.setOptionString("hwdec", "mediacodec,mediacodec-copy")
        mpv.setOptionString("hwdec-codecs", "all")
        mpv.setOptionString("ao", "audiotrack,opensles")
        mpv.setOptionString("video-sync", "audio")
        mpv.setOptionString("framedrop", "vo")

        // Disable desktop OSC, Lua scripts & built-in key bindings to avoid init lag and overhead
        mpv.setOptionString("osc", "no")
        mpv.setOptionString("load-scripts", "no")
        mpv.setOptionString("input-default-bindings", "no")
        mpv.setOptionString("input-builtin-bindings", "no")
        mpv.setOptionString("osd-level", "0")

        // Fast demuxer probing + bounded network streaming cache (24 MiB fwd / 8 MiB back)
        mpv.setOptionString("tls-verify", "no")
        mpv.setOptionString("ytdl", "no")
        mpv.setOptionString("vd-lavc-threads", "4")
        mpv.setOptionString("demuxer-lavf-probesize", "524288")
        mpv.setOptionString("demuxer-lavf-analyzeduration", "1.5")
        mpv.setOptionString("cache", "yes")
        mpv.setOptionString("cache-pause-initial", "no")
        mpv.setOptionString("cache-secs", "12")
        mpv.setOptionString("demuxer-readahead-secs", "10")
        mpv.setOptionString("demuxer-max-bytes", "25165824")
        mpv.setOptionString("demuxer-max-back-bytes", "8388608")
        mpv.setOptionString("network-timeout", "15")
        mpv.setOptionString("stream-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_delay_max=3")

        // Playback & subtitle defaults
        mpv.setOptionString("keep-open", "always")
        mpv.setOptionString("save-position-on-quit", "no")
        mpv.setOptionString("sub-auto", "fuzzy")
        mpv.setOptionString("sub-ass-override", "scale")
        mpv.setOptionString("user-agent", MPV_DEFAULT_USER_AGENT)
    }

    override fun postInitOptions() {
        mpv.addObserver(observer)
    }

    override fun observeProperties() {
        mpv.observeProperty("pause", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("paused-for-cache", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("eof-reached", MPV.mpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("time-pos", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("demuxer-cache-duration", MPV.mpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("track-list", MPV.mpvFormat.MPV_FORMAT_NODE)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (viewDestroyed || !initialized || !mpv.isInitialized) return
        super.surfaceCreated(holder)
        hasAttachedSurface = true
        onSurfaceReady()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (viewDestroyed || !initialized || !mpv.isInitialized) return
        super.surfaceChanged(holder, format, width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        hasAttachedSurface = false
        if (viewDestroyed || !initialized || !mpv.isInitialized) return
        runCatching { super.surfaceDestroyed(holder) }
    }

    fun markDestroying() {
        viewDestroyed = true
        hasAttachedSurface = false
    }

    fun ensureInitialized(appContext: Context) {
        if (initialized || viewDestroyed) return
        val configDir = File(appContext.filesDir, "mpv-config").apply { mkdirs() }
        val cacheDir = File(appContext.cacheDir, "mpv-cache").apply { mkdirs() }
        // Ensure cacert/subfont copied to filesDir exist inside configDir as well
        val rootFont = File(appContext.filesDir, "subfont.ttf")
        val cfgFont = File(configDir, "subfont.ttf")
        if (rootFont.exists() && (!cfgFont.exists() || cfgFont.length() != rootFont.length())) {
            runCatching { rootFont.copyTo(cfgFont, overwrite = true) }
        }
        initialize(configDir.absolutePath, cacheDir.absolutePath)
        initialized = true
    }
}

/**
 * Native `libmpv` + `libass` playback controller powered by `mpv-android-lib`.
 * Handles styled `.ass`/`.ssa` subtitles, MKV/Hi10p/PGS tracks, and hardware decoding on VOD.
 */
@OptIn(UnstableApi::class)
class MpvKitController(private val context: Context) : VesselPlayerController {
    override val engine: PlayerBackendEngine = PlayerBackendEngine.MPVKIT

    private val _state = MutableStateFlow(PlayerPlaybackState())
    override val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<PlayerTrackItem>>(emptyList())
    override val audioTracks: StateFlow<List<PlayerTrackItem>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<PlayerTrackItem>>(emptyList())
    override val subtitleTracks: StateFlow<List<PlayerTrackItem>> = _subtitleTracks.asStateFlow()

    private val _stats = MutableStateFlow(PlayerStatsSnapshot())
    override val stats: StateFlow<PlayerStatsSnapshot> = _stats.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val statsLock = Any()

    @Volatile
    private var released = false

    @Volatile
    private var surfaceView: VesselMpvSurfaceView? = null

    @Volatile
    private var pendingUrl: String? = null

    @Volatile
    private var pendingHeaders: Map<String, String> = emptyMap()

    @Volatile
    private var pendingStartMs: Long = 0L

    @Volatile
    private var pendingIsLive: Boolean = false

    @Volatile
    private var pendingLoadNeedsIssue: Boolean = false

    @Volatile
    private var pendingResizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT

    @Volatile
    private var appliedResizeMode: Int? = null

    @Volatile
    private var pendingSpeed: Float = 1.0f

    @Volatile
    private var appliedSpeed: Float? = null

    @Volatile
    private var pendingVolume: Float = 1.0f

    @Volatile
    private var appliedVolume: Float? = null

    @Volatile
    private var pausedForCache: Boolean = false

    @Volatile
    private var pausedByUser: Boolean = false

    @Volatile
    private var eofReached: Boolean = false

    @Volatile
    private var lastPositionEmitAtMs: Long = 0L

    @Volatile
    private var lastCacheEmitAtMs: Long = 0L

    @Volatile
    private var statsEnabled: Boolean = false
    private var statsJob: Job? = null

    init {
        // Warm up mpv asset files (subfont.ttf / cacert.pem) on background IO thread once.
        controllerScope.launch {
            runCatching {
                val appCtx = context.applicationContext
                Utils.copyAssets(appCtx)
                val cfgDir = File(appCtx.filesDir, "mpv-config").apply { mkdirs() }
                val rootFont = File(appCtx.filesDir, "subfont.ttf")
                val cfgFont = File(cfgDir, "subfont.ttf")
                if (rootFont.exists() && (!cfgFont.exists() || cfgFont.length() != rootFont.length())) {
                    rootFont.copyTo(cfgFont, overwrite = true)
                }
            }
        }
    }

    // Never invoke synchronous mpv JNI getters/setters from libmpv's C event thread;
    // marshal follow-up calls onto mainHandler and update Kotlin StateFlows atomically.
    private val eventObserver = object : MPV.EventObserver {
        override fun eventProperty(property: String) {
            if (released) return
            if (property == "track-list") {
                mainHandler.post { if (!released) refreshTracks() }
            }
        }

        override fun eventProperty(property: String, value: Long) = Unit

        override fun eventProperty(property: String, value: Boolean) {
            if (released) return
            when (property) {
                "pause" -> {
                    pausedByUser = value
                    _state.update { it.copy(isPlaying = !value && !pausedForCache && !eofReached) }
                }
                "paused-for-cache" -> {
                    pausedForCache = value
                    _state.update {
                        it.copy(
                            isBuffering = value,
                            isPlaying = !pausedByUser && !value && !eofReached,
                        )
                    }
                }
                "eof-reached" -> {
                    eofReached = value
                    if (value) {
                        _state.update { it.copy(isPlaying = false, isBuffering = false) }
                    }
                }
            }
        }

        override fun eventProperty(property: String, value: String) = Unit

        override fun eventProperty(property: String, value: Double) {
            if (released) return
            when (property) {
                "time-pos" -> {
                    val posMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                    val now = android.os.SystemClock.elapsedRealtime()
                    val prevPos = _state.value.positionMs
                    if (_state.value.isBuffering ||
                        now - lastPositionEmitAtMs >= 250L ||
                        kotlin.math.abs(posMs - prevPos) >= 1000L
                    ) {
                        lastPositionEmitAtMs = now
                        _state.update {
                            it.copy(
                                positionMs = posMs,
                                isBuffering = false,
                            )
                        }
                    }
                }
                "duration" -> {
                    val durMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                    if (durMs > 0L) {
                        _state.update { cur -> if (cur.durationMs == durMs) cur else cur.copy(durationMs = durMs) }
                    }
                }
                "demuxer-cache-duration" -> {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastCacheEmitAtMs >= 500L) {
                        lastCacheEmitAtMs = now
                        val cachedMs = (value * 1000.0).toLong().coerceAtLeast(0L)
                        _state.update { cur -> cur.copy(bufferedPositionMs = cur.positionMs + cachedMs) }
                    }
                }
            }
        }

        override fun eventProperty(property: String, value: MPVNode) {
            if (released) return
            if (property == "track-list") {
                parseTrackListNode(value)
            }
        }

        override fun event(eventId: Int, data: MPVNode) {
            if (released) return
            when (eventId) {
                MPV.mpvEvent.MPV_EVENT_START_FILE -> {
                    eofReached = false
                    lastPositionEmitAtMs = 0L
                    _state.update {
                        it.copy(
                            isBuffering = true,
                            error = null,
                            unrecognizedFormat = false,
                        )
                    }
                }
                MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> {
                    _state.update {
                        it.copy(
                            isPlaying = !pausedByUser,
                            isBuffering = false,
                            error = null,
                            unrecognizedFormat = false,
                        )
                    }
                    mainHandler.post {
                        if (released) return@post
                        val mpv = activeMpvOrNull() ?: return@post
                        runCatching {
                            mpv.setPropertyBoolean("pause", pausedByUser)
                            mpv.setPropertyDouble("speed", pendingSpeed.toDouble())
                            appliedSpeed = pendingSpeed
                            mpv.setPropertyDouble("volume", (pendingVolume * 100.0).coerceIn(0.0, 100.0))
                            appliedVolume = pendingVolume
                        }
                        refreshTracks()
                    }
                }
                MPV.mpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                    _state.update {
                        it.copy(
                            isPlaying = !pausedByUser && !pausedForCache && !eofReached,
                            isBuffering = false,
                            error = null,
                        )
                    }
                }
                MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                    val reason = runCatching { data.get("reason")?.asString() }.getOrNull()
                    if (reason == "error") {
                        val errMsg = runCatching { data.get("file_error")?.asString() }.getOrNull()
                            ?: "libmpv playback error"
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                error = errMsg,
                                unrecognizedFormat = errMsg.contains("format", ignoreCase = true) ||
                                    errMsg.contains("demuxer", ignoreCase = true) ||
                                    errMsg.contains("codec", ignoreCase = true),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun activeMpvOrNull(): MPV? {
        if (released) return null
        val view = surfaceView ?: return null
        if (view.viewDestroyed || !view.initialized) return null
        val mpv = view.mpv
        return if (mpv.isInitialized) mpv else null
    }

    fun getOrCreateView(viewContext: Context): BaseMPVView {
        surfaceView?.let { existing ->
            return existing
        }
        val view = VesselMpvSurfaceView(
            context = viewContext,
            observer = eventObserver,
            onSurfaceReady = {
                if (!released && pendingLoadNeedsIssue) {
                    val url = pendingUrl
                    if (url != null) {
                        issueLoadCommand(url, pendingHeaders, pendingStartMs, pendingIsLive)
                    }
                }
            },
        ).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isFocusable = false
            isFocusableInTouchMode = false
            ensureInitialized(context.applicationContext)
        }
        surfaceView = view
        appliedResizeMode = null
        applyResizeModeInternal(pendingResizeMode)
        if (view.hasAttachedSurface && pendingLoadNeedsIssue) {
            pendingUrl?.let { queuedUrl ->
                issueLoadCommand(queuedUrl, pendingHeaders, pendingStartMs, pendingIsLive)
            }
        }
        return view
    }

    override fun load(
        url: String,
        headers: Map<String, String>,
        startPositionMs: Long,
        isLive: Boolean,
    ) {
        if (released) return
        pendingUrl = url
        pendingHeaders = headers
        pendingStartMs = startPositionMs
        pendingIsLive = isLive
        pendingLoadNeedsIssue = true
        pausedByUser = false
        pausedForCache = false
        eofReached = false
        lastPositionEmitAtMs = 0L
        _state.update {
            it.copy(
                isBuffering = true,
                error = null,
                unrecognizedFormat = false,
            )
        }
        val view = surfaceView
        if (view != null && view.initialized && view.hasAttachedSurface && !view.viewDestroyed) {
            issueLoadCommand(url, headers, startPositionMs, isLive)
        }
    }

    private fun issueLoadCommand(
        url: String,
        headers: Map<String, String>,
        startPositionMs: Long,
        isLive: Boolean,
    ) {
        val mpv = activeMpvOrNull() ?: return
        pendingLoadNeedsIssue = false
        runCatching {
            val ua = headers.entries.firstOrNull { it.key.equals("user-agent", ignoreCase = true) }?.value
                ?.replace("\r", "")
                ?.replace("\n", "")
                ?: MPV_DEFAULT_USER_AGENT
            mpv.setOptionString("user-agent", ua)
            val extraHeaders = headers
                .filterKeys { !it.equals("user-agent", ignoreCase = true) }
                .entries
                .joinToString(",") { (k, v) ->
                    "${k.replace("\r", "").replace("\n", "")}: ${v.replace("\r", "").replace("\n", "")}"
                }
            mpv.setOptionString("http-header-fields", extraHeaders)
            mpv.setOptionString(
                "start",
                if (!isLive && startPositionMs > 2000L) {
                    String.format(Locale.US, "%.2f", startPositionMs / 1000.0)
                } else {
                    "none"
                },
            )
            mpv.setOptionString("force-seekable", if (isLive) "no" else "yes")
            mpv.setPropertyBoolean("pause", false)
            mpv.command("loadfile", url, "replace")
        }
    }

    override fun play() {
        pausedByUser = false
        activeMpvOrNull()?.let { mpv ->
            runCatching { mpv.setPropertyBoolean("pause", false) }
        }
        _state.update { it.copy(isPlaying = true) }
    }

    override fun pause() {
        pausedByUser = true
        activeMpvOrNull()?.let { mpv ->
            runCatching { mpv.setPropertyBoolean("pause", true) }
        }
        _state.update { it.copy(isPlaying = false) }
    }

    override fun seekTo(positionMs: Long) {
        val clampedMs = positionMs.coerceAtLeast(0L)
        val sec = clampedMs / 1000.0
        lastPositionEmitAtMs = 0L
        activeMpvOrNull()?.let { mpv ->
            runCatching {
                mpv.command("seek", String.format(Locale.US, "%.2f", sec), "absolute+keyframes")
            }
        }
        _state.update { it.copy(positionMs = clampedMs) }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        pendingSpeed = clamped
        if (appliedSpeed == clamped) return
        activeMpvOrNull()?.let { mpv ->
            runCatching {
                mpv.setPropertyDouble("speed", clamped.toDouble())
                appliedSpeed = clamped
            }
        }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        pendingVolume = clamped
        if (appliedVolume == clamped) return
        activeMpvOrNull()?.let { mpv ->
            runCatching {
                mpv.setPropertyDouble("volume", clamped * 100.0)
                appliedVolume = clamped
            }
        }
    }

    override fun selectAudioTrack(id: String) {
        val numId = id.toIntOrNull() ?: return
        activeMpvOrNull()?.let { mpv ->
            runCatching { mpv.setPropertyInt("aid", numId) }
        }
        refreshTracks()
    }

    override fun selectSubtitleTrack(id: String?) {
        val mpv = activeMpvOrNull() ?: return
        runCatching {
            if (id == null) {
                mpv.setPropertyString("sid", "no")
            } else {
                mpv.setPropertyString("sid", id)
            }
        }
        refreshTracks()
    }

    override fun addExternalSubtitle(urlOrPath: String) {
        if (urlOrPath.isBlank()) return
        activeMpvOrNull()?.let { mpv ->
            runCatching { mpv.command("sub-add", urlOrPath, "select") }
        }
        refreshTracks()
    }

    override fun setSubtitleDelayMs(delayMs: Long) {
        activeMpvOrNull()?.let { mpv ->
            runCatching { mpv.setPropertyDouble("sub-delay", delayMs / 1000.0) }
        }
    }

    override fun setResizeMode(mode: Int) {
        pendingResizeMode = mode
        applyResizeModeInternal(mode)
    }

    private fun applyResizeModeInternal(mode: Int) {
        if (appliedResizeMode == mode) return
        val mpv = activeMpvOrNull() ?: return
        runCatching {
            when (mode) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> {
                    mpv.setPropertyString("keepaspect", "yes")
                    mpv.setPropertyDouble("panscan", 1.0)
                }
                AspectRatioFrameLayout.RESIZE_MODE_FILL -> {
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("keepaspect", "no")
                }
                else -> {
                    mpv.setPropertyDouble("panscan", 0.0)
                    mpv.setPropertyString("keepaspect", "yes")
                }
            }
            appliedResizeMode = mode
        }
    }

    override fun setStatsPollingEnabled(enabled: Boolean) {
        if (statsEnabled == enabled) return
        statsEnabled = enabled
        statsJob?.cancel()
        statsJob = null
        if (enabled && !released) {
            statsJob = controllerScope.launch {
                while (isActive && !released && statsEnabled) {
                    pollStatsSafely()
                    delay(1000L)
                }
            }
        }
    }

    private fun refreshTracks() {
        val mpv = activeMpvOrNull() ?: return
        val node = runCatching { mpv.getPropertyNode("track-list") }.getOrNull() ?: return
        parseTrackListNode(node)
    }

    private fun parseTrackListNode(node: MPVNode) {
        val items = runCatching { node.asArray() }.getOrNull() ?: return
        val nextAudio = mutableListOf<PlayerTrackItem>()
        val nextSubs = mutableListOf<PlayerTrackItem>()
        var audioOrdinal = 1
        var subOrdinal = 1

        for (entry in items) {
            val type = runCatching { entry.get("type")?.asString() }.getOrNull() ?: continue
            val idLong = runCatching { entry.get("id")?.asInt() }.getOrNull() ?: continue
            val lang = runCatching { entry.get("lang")?.asString() }.getOrNull()
                ?.takeIf { it.isNotBlank() && it != "und" }?.uppercase(Locale.US)
            val titleRaw = runCatching { entry.get("title")?.asString() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
            val codec = runCatching { entry.get("codec")?.asString() }.getOrNull()
                ?.takeIf { it.isNotBlank() }?.uppercase(Locale.US)
            val selected = runCatching { entry.get("selected")?.asBoolean() }.getOrNull() == true

            when (type) {
                "audio" -> {
                    val ch = runCatching { entry.get("demux-channel-count")?.asInt() }.getOrNull()
                    val title = titleRaw ?: lang?.let { "Audio $audioOrdinal ($it)" } ?: "Audio $audioOrdinal"
                    val meta = listOfNotNull(
                        lang,
                        ch?.let { "${it}ch" },
                        codec,
                    ).joinToString(" · ")
                    nextAudio += PlayerTrackItem(
                        id = idLong.toString(),
                        label = title,
                        meta = meta,
                        selected = selected,
                    )
                    audioOrdinal++
                }
                "sub" -> {
                    val ext = runCatching { entry.get("external")?.asBoolean() }.getOrNull() == true
                    val title = titleRaw ?: lang?.let { "Subtitle $subOrdinal ($it)" } ?: "Subtitle $subOrdinal"
                    val meta = listOfNotNull(
                        lang,
                        codec,
                        if (ext) "External (libass)" else "Embedded",
                    ).joinToString(" · ")
                    nextSubs += PlayerTrackItem(
                        id = idLong.toString(),
                        label = title,
                        meta = meta,
                        selected = selected,
                    )
                    subOrdinal++
                }
            }
        }

        _audioTracks.value = nextAudio
        _subtitleTracks.value = nextSubs
    }

    private fun pollStatsSafely() {
        synchronized(statsLock) {
            val mpv = activeMpvOrNull() ?: return
            val w = runCatching { mpv.getPropertyInt("width") }.getOrNull()?.takeIf { it > 0 }
            val h = runCatching { mpv.getPropertyInt("height") }.getOrNull()?.takeIf { it > 0 }
            val res = if (w != null && h != null) "${w}x${h}" else null
            val vBitrate = runCatching { mpv.getPropertyInt("video-bitrate") }.getOrNull()?.takeIf { it > 0 }?.toLong()
            val aBitrate = runCatching { mpv.getPropertyInt("audio-bitrate") }.getOrNull()?.takeIf { it > 0 }?.toLong()
            val vCodec = runCatching { mpv.getPropertyString("video-codec") }.getOrNull()?.takeIf { it.isNotBlank() }
            val aCodec = runCatching { mpv.getPropertyString("audio-codec") }.getOrNull()?.takeIf { it.isNotBlank() }
            val cacheDur = runCatching { mpv.getPropertyDouble("demuxer-cache-duration") }.getOrNull()?.takeIf { it >= 0.0 }
            _stats.value = PlayerStatsSnapshot(
                videoBitrateBps = vBitrate,
                audioBitrateBps = aBitrate,
                resolution = res,
                videoCodec = vCodec,
                audioCodec = aCodec,
                bufferSeconds = cacheDur,
            )
        }
    }

    override fun release() {
        if (released) return
        released = true
        statsEnabled = false
        statsJob?.cancel()
        statsJob = null
        mainHandler.removeCallbacksAndMessages(null)
        val view = surfaceView
        surfaceView = null
        if (view != null) {
            view.markDestroying()
            synchronized(statsLock) {
                runCatching { view.mpv.removeObserver(eventObserver) }
                runCatching {
                    if (view.initialized && view.mpv.isInitialized) {
                        view.mpv.command("stop")
                        view.destroy()
                    }
                }
            }
        }
        controllerScope.cancel()
    }
}
