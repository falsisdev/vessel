package dev.falsis.vessel.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.falsis.vessel.BuildConfig
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.DYNAMIC_MATERIAL_THEME_ID
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import uniffi.vessel_ffi.EngineEventListener
import uniffi.vessel_ffi.VesselMobileCore
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

class VesselRepository private constructor(private val appContext: Context) {
    private val repoExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        android.util.Log.e("VesselRepo", "Uncaught repository coroutine exception", throwable)
        notifyError(throwable, "Unexpected background error")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + repoExceptionHandler)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prefsStore by lazy {
        appContext.getSharedPreferences("vessel_mobile_prefs", Context.MODE_PRIVATE)
    }

    private var core: VesselMobileCore? = null

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _engineInfo = MutableStateFlow<EngineInfo?>(null)
    val engineInfo: StateFlow<EngineInfo?> = _engineInfo.asStateFlow()

    private val dynamicMaterialTheme = ThemeSpec(
        id = DYNAMIC_MATERIAL_THEME_ID,
        name = "Material You (Auto)",
        author = "Android",
        isDark = true,
    )

    private val _themes = MutableStateFlow(listOf(dynamicMaterialTheme, ThemeSpec()))
    val themes: StateFlow<List<ThemeSpec>> = _themes.asStateFlow()

    private val _activeTheme = MutableStateFlow(ThemeSpec())
    val activeTheme: StateFlow<ThemeSpec> = _activeTheme.asStateFlow()

    private val _uiPreferences = MutableStateFlow(UiPreferences())
    val uiPreferences: StateFlow<UiPreferences> = _uiPreferences.asStateFlow()

    private val _locale = MutableStateFlow("en")
    val locale: StateFlow<String> = _locale.asStateFlow()

    private val _studioState = MutableStateFlow(StudioState())
    val studioState: StateFlow<StudioState> = _studioState.asStateFlow()

    private val _widgetCatalog = MutableStateFlow<List<WidgetCatalogEntry>>(emptyList())
    val widgetCatalog: StateFlow<List<WidgetCatalogEntry>> = _widgetCatalog.asStateFlow()

    private val _automationRules = MutableStateFlow<List<AutomationRule>>(emptyList())
    val automationRules: StateFlow<List<AutomationRule>> = _automationRules.asStateFlow()

    private val _playerProfiles = MutableStateFlow<List<PlayerProfile>>(emptyList())
    val playerProfiles: StateFlow<List<PlayerProfile>> = _playerProfiles.asStateFlow()

    private val _activePlayerSessionProfile = MutableStateFlow<PlayerProfile?>(null)
    val activePlayerSessionProfile: StateFlow<PlayerProfile?> = _activePlayerSessionProfile.asStateFlow()

    private val _sessionPlayerOverrides = MutableStateFlow<PlayerProfileSettings?>(null)
    val sessionPlayerOverrides: StateFlow<PlayerProfileSettings?> = _sessionPlayerOverrides.asStateFlow()

    private val _homeFeedShelves = MutableStateFlow<List<HomeShelfResult>>(emptyList())
    val homeFeedShelves: StateFlow<List<HomeShelfResult>> = _homeFeedShelves.asStateFlow()

    private val _homeFeedLoading = MutableStateFlow(false)
    val homeFeedLoading: StateFlow<Boolean> = _homeFeedLoading.asStateFlow()

    private val _continueWatching = MutableStateFlow<List<ContinueWatchingEntry>>(emptyList())
    val continueWatching: StateFlow<List<ContinueWatchingEntry>> = _continueWatching.asStateFlow()

    private val _libraryStats = MutableStateFlow(LibraryStats())
    val libraryStats: StateFlow<LibraryStats> = _libraryStats.asStateFlow()

    @Volatile
    private var activeHomeStreamRequestId: String? = null

    @Volatile
    private var homeInitialBackgroundSyncDone: Boolean = false

    private val _lowMemoryPressure = MutableStateFlow(false)
    val lowMemoryPressure: StateFlow<Boolean> = _lowMemoryPressure.asStateFlow()

    private val _plugins = MutableStateFlow<List<PluginListEntry>>(emptyList())
    val plugins: StateFlow<List<PluginListEntry>> = _plugins.asStateFlow()

    private val _searchEvents = MutableSharedFlow<SearchResultEvent>(extraBufferCapacity = 64)
    val searchEvents: SharedFlow<SearchResultEvent> = _searchEvents.asSharedFlow()

    private val _streamEvents = MutableSharedFlow<StreamsProgressEvent>(replay = 32, extraBufferCapacity = 128)
    val streamEvents: SharedFlow<StreamsProgressEvent> = _streamEvents.asSharedFlow()

    private val _metadataEnriched = MutableSharedFlow<MetadataEnrichedEvent>(replay = 8, extraBufferCapacity = 128)
    val metadataEnriched: SharedFlow<MetadataEnrichedEvent> = _metadataEnriched.asSharedFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, DownloadProgressSnapshot>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, DownloadProgressSnapshot>> = _downloadProgress.asStateFlow()

    private val _domainPrompts = MutableStateFlow<List<DomainPermissionPrompt>>(emptyList())
    val domainPrompts: StateFlow<List<DomainPermissionPrompt>> = _domainPrompts.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private val _notificationPermissionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val notificationPermissionRequests: SharedFlow<Unit> = _notificationPermissionRequests.asSharedFlow()

    private val _downloadsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val downloadsChanged: SharedFlow<Unit> = _downloadsChanged.asSharedFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val lastDownloadStatuses = mutableMapOf<String, String>()

    private fun loadPersistedNotifications() {
        runCatching {
            val c = core
            if (c != null) {
                val raw = c.listNotificationsJson()
                val parsed = json.decodeFromString<List<AppNotification>>(raw)
                _notifications.value = parsed.sortedByDescending { it.createdAtEpochMs }.take(200)
                return
            }
            val raw = prefsStore.getString("app_notifications_v1", null) ?: return
            val parsed = json.decodeFromString<List<AppNotification>>(raw)
            _notifications.value = parsed.sortedByDescending { it.createdAtEpochMs }.take(200)
        }
    }

    suspend fun refreshNotifications() = withContext(Dispatchers.IO) {
        loadPersistedNotifications()
    }

    private fun savePersistedNotifications(list: List<AppNotification>) {
        val trimmed = list.sortedByDescending { it.createdAtEpochMs }.take(200)
        _notifications.value = trimmed
        runCatching {
            prefsStore.edit().putString("app_notifications_v1", json.encodeToString(trimmed)).apply()
        }
    }

    fun pushNotification(
        kind: String,
        title: String,
        body: String,
        pluginId: String? = null,
        nativeId: String? = null,
        downloadId: String? = null,
        posterUrl: String? = null,
    ) {
        val c = core
        if (c != null) {
            runCatching {
                val payload = buildJsonObject {
                    put("kind", kind)
                    put("title", title)
                    put("body", body)
                    if (pluginId != null) put("pluginId", pluginId)
                    if (nativeId != null) put("nativeId", nativeId)
                    if (downloadId != null) put("downloadId", downloadId)
                    if (posterUrl != null) put("posterUrl", posterUrl)
                }.toString()
                val inserted = json.decodeFromString<AppNotification>(c.pushNotificationJson(payload))
                _notifications.value = (listOf(inserted) + _notifications.value.filterNot { it.id == inserted.id })
                    .sortedByDescending { it.createdAtEpochMs }
                    .take(200)
                return
            }
        }
        val now = System.currentTimeMillis()
        val entry = AppNotification(
            id = "ntf-$now-${(0..9999).random()}",
            kind = kind,
            title = title,
            body = body,
            read = false,
            createdAtEpochMs = now,
            pluginId = pluginId,
            nativeId = nativeId,
            downloadId = downloadId,
            posterUrl = posterUrl,
        )
        savePersistedNotifications(listOf(entry) + _notifications.value)
    }

    fun setNotificationRead(id: String, read: Boolean) {
        val c = core
        if (c != null) {
            runCatching { c.setNotificationRead(id, read) }
        }
        savePersistedNotifications(_notifications.value.map { if (it.id == id) it.copy(read = read) else it })
    }

    fun markAllNotificationsRead() {
        val c = core
        if (c != null) {
            runCatching { c.markAllNotificationsRead() }
        }
        savePersistedNotifications(_notifications.value.map { it.copy(read = true) })
    }

    fun deleteNotification(id: String) {
        val c = core
        if (c != null) {
            runCatching { c.deleteNotification(id) }
        }
        savePersistedNotifications(_notifications.value.filterNot { it.id == id })
    }

    fun clearNotifications() {
        val c = core
        if (c != null) {
            runCatching { c.clearNotifications() }
        }
        savePersistedNotifications(emptyList())
    }

    private val _oauthEvents = MutableSharedFlow<OAuthCompletedEvent>(extraBufferCapacity = 16)
    val oauthEvents: SharedFlow<OAuthCompletedEvent> = _oauthEvents.asSharedFlow()

    private val _autoCheckUpdates = MutableStateFlow(true)
    val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    private val _skippedUpdateVersion = MutableStateFlow<String?>(null)
    val skippedUpdateVersion: StateFlow<String?> = _skippedUpdateVersion.asStateFlow()

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo: StateFlow<AppUpdateInfo?> = _updateInfo.asStateFlow()

    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()

    private val _downloadingUpdate = MutableStateFlow(false)
    val downloadingUpdate: StateFlow<Boolean> = _downloadingUpdate.asStateFlow()

    private val _updateDownloadPercent = MutableStateFlow<Int?>(null)
    val updateDownloadPercent: StateFlow<Int?> = _updateDownloadPercent.asStateFlow()

    private val _updateError = MutableStateFlow<String?>(null)
    val updateError: StateFlow<String?> = _updateError.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val uiPrefsMutex = Mutex()
    private val studioStateMutex = Mutex()
    private val automationRulesMutex = Mutex()
    private val playerProfilesMutex = Mutex()
    private val appSettingMutex = Mutex()
    private var uiPrefsLoaded = false
    private var studioStateLoaded = false
    private val _lastVisitedTab = MutableStateFlow("home")
    val lastVisitedTab: StateFlow<String> = _lastVisitedTab.asStateFlow()
    private val _onboardingDone = MutableStateFlow(true)
    val onboardingDone: StateFlow<Boolean> = _onboardingDone.asStateFlow()

    fun markOnboardingDone() {
        _onboardingDone.value = true
        prefsStore.edit().putBoolean("onboarding_done", true).apply()
        syncAppSettingToSqliteAsync("app_setting:onboarding_done", "true")
    }
    private val liveStreamPrefsLock = Any()
    private var liveStreamPrefsMap: MutableMap<String, LiveChannelStreamPref> = mutableMapOf()

    suspend fun initialize(): Unit = withContext(Dispatchers.IO) {
        if (core != null) return@withContext
        loadPersistedNotifications()
        pruneAndroidUserDataBloat()
        val savedLocale = prefsStore.getString("locale", null) ?: run {
            val sysLang = java.util.Locale.getDefault().language.lowercase()
            val detected = if (sysLang in VesselI18n.bundledCodes) sysLang else "en"
            prefsStore.edit().putString("locale", detected).apply()
            detected
        }
        _autoCheckUpdates.value = prefsStore.getBoolean("auto_check_updates", true)
        _skippedUpdateVersion.value = prefsStore.getString("skipped_update_version", null)
        _lastVisitedTab.value = prefsStore.getString("last_visited_tab", "home") ?: "home"
        _onboardingDone.value = prefsStore.getBoolean("onboarding_done", false)
        prefsStore.getString("live_channel_preferred_streams", null)?.let { raw ->
            runCatching {
                synchronized(liveStreamPrefsLock) {
                    liveStreamPrefsMap = json.decodeFromString<Map<String, LiveChannelStreamPref>>(raw).toMutableMap()
                }
            }
        }
        prefsStore.getString("ui_preferences_json", null)?.let { raw ->
            runCatching {
                _uiPreferences.value = json.decodeFromString<UiPreferences>(raw)
                uiPrefsLoaded = true
            }
        }
        prefsStore.getString("studio_state_json", null)?.let { raw ->
            runCatching {
                _studioState.value = json.decodeFromString<StudioState>(raw)
                studioStateLoaded = true
            }
        }
        prefsStore.getString("automation_rules_json", null)?.let { raw ->
            runCatching {
                _automationRules.value = json.decodeFromString<List<AutomationRule>>(raw)
            }
        }
        prefsStore.getString("player_profiles_json", null)?.let { raw ->
            runCatching {
                _playerProfiles.value = json.decodeFromString<List<PlayerProfile>>(raw)
            }
        }
        _locale.value = savedLocale
        VesselI18n.init(appContext, savedLocale)

        val dataDir = File(appContext.filesDir, "vessel-data").apply { mkdirs() }
        val publicRoot = resolvePublicRootDir(appContext).apply { mkdirs() }

        // One-time cleanup for legacy/keyless `meta5:` cache entries saved with `logo: null` and
        // infinite 2099 expiry so TMDB title logos reload cleanly across hero, details, and cards.
        if (!prefsStore.getBoolean("purged_stale_meta5_logo_v1", false)) {
            runCatching {
                val dbFile = File(dataDir, "vessel.db")
                if (dbFile.exists() && dbFile.isFile) {
                    val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                        dbFile.absolutePath,
                        null,
                        android.database.sqlite.SQLiteDatabase.OPEN_READWRITE,
                    )
                    try {
                        db.execSQL(
                            "DELETE FROM metadata_cache WHERE cache_key LIKE 'meta5:%' " +
                                "AND (payload_json NOT LIKE '%\"logo\":\"http%' OR payload_json LIKE '%\"logo\":null%')",
                        )
                    } finally {
                        db.close()
                    }
                }
            }
            prefsStore.edit().putBoolean("purged_stale_meta5_logo_v1", true).apply()
        }

        try {
            val listener = object : EngineEventListener {
                override fun onEventJson(eventJson: String) {
                    handleRawEvent(eventJson)
                }
            }
            val secretBridge = AndroidSecretBridge(appContext)
            val instance = VesselMobileCore.open(
                rootDir = publicRoot.absolutePath,
                dataDir = dataDir.absolutePath,
                listener = listener,
                secretBridge = secretBridge,
            )
            instance.registerChallengeResolver(WebViewChallengeResolver(appContext))
            runCatching {
                val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                val memInfo = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
                val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
                instance.configureDeviceMemory(totalRamMb.toULong(), isAndroidTvDevice())
            }
            core = instance
            refreshCoreState()
            _initError.value = null
            _isReady.value = true
        } catch (err: UnsatisfiedLinkError) {
            _initError.value =
                "Native Rust core library (libvessel_ffi.so) not found for this ABI. Build crates/vessel-ffi with cargo-ndk or open with compiled jniLibs."
            _isReady.value = true
        } catch (err: Throwable) {
            _initError.value = err.message ?: err.toString()
            _isReady.value = true
        }
    }

    private fun pruneAndroidUserDataBloat() {
        runCatching {
            val appDataDir = appContext.filesDir.parentFile ?: return
            val webViewDefault = File(appDataDir, "app_webview/Default")
            if (webViewDefault.isDirectory) {
                listOf(
                    "Cache",
                    "Code Cache",
                    "GPUCache",
                    "Service Worker/CacheStorage",
                    "Service Worker/ScriptCache",
                ).forEach { rel ->
                    val dir = File(webViewDefault, rel)
                    if (dir.exists()) {
                        dir.deleteRecursively()
                    }
                }
            }
            val updatesDir = File(appContext.cacheDir, "updates")
            if (updatesDir.isDirectory) {
                updatesDir.listFiles()?.forEach { f ->
                    runCatching { f.deleteRecursively() }
                }
            }
        }
    }

    private fun resolvePublicRootDir(context: Context): File {
        val ext = context.getExternalFilesDir(null)
        if (ext != null) return File(ext, "Vessel")
        val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(dl, "Vessel")
    }

    private fun handleRawEvent(raw: String) {
        val obj: JsonObject = try {
            json.parseToJsonElement(raw).jsonObject
        } catch (_: Throwable) {
            return
        }
        when (obj["type"]?.jsonPrimitive?.content) {
            "search_partial_result" -> {
                runCatching { json.decodeFromJsonElement<SearchResultEvent>(obj) }
                    .onSuccess { _searchEvents.tryEmit(it.copy(done = false)) }
            }
            "search_completed" -> {
                val sid = obj["searchId"]?.jsonPrimitive?.content ?: return
                _searchEvents.tryEmit(SearchResultEvent(searchId = sid, done = true))
            }
            "home_feed_partial_result" -> {
                runCatching { json.decodeFromJsonElement<HomeFeedPartialEvent>(obj) }
                    .onSuccess { ev ->
                        if (activeHomeStreamRequestId == null || ev.requestId == activeHomeStreamRequestId) {
                            val nextShelf = HomeShelfResult(
                                pluginId = ev.pluginId,
                                pluginName = ev.pluginName,
                                sections = ev.sections,
                                error = ev.error,
                            )
                            _homeFeedShelves.update { current ->
                                current.filterNot { it.pluginId == ev.pluginId } + nextShelf
                            }
                            if (ev.sections.isNotEmpty()) {
                                _homeFeedLoading.value = false
                            }
                        }
                    }
            }
            "home_feed_completed" -> {
                val rid = obj["requestId"]?.jsonPrimitive?.content
                if (rid == null || rid == activeHomeStreamRequestId) {
                    _homeFeedLoading.value = false
                    homeInitialBackgroundSyncDone = true
                }
            }
            "download_progress" -> {
                runCatching { json.decodeFromJsonElement<DownloadProgressSnapshot>(obj) }
                    .onSuccess { snap ->
                        val prev = synchronized(lastDownloadStatuses) {
                            lastDownloadStatuses.put(snap.downloadId, snap.status)
                        }
                        _downloadProgress.update { current -> current + (snap.downloadId to snap) }
                        if (prev != snap.status && (snap.status == "completed" || snap.status == "failed")) {
                            _downloadsChanged.tryEmit(Unit)
                            scope.launch(Dispatchers.IO) {
                                val dl = runCatching { listDownloads().firstOrNull { it.id == snap.downloadId } }.getOrNull()
                                if (dl != null) {
                                    val epTag = if (dl.season != null && dl.episode != null) {
                                        " · S%02dE%02d".format(dl.season, dl.episode)
                                    } else ""
                                    if (snap.status == "completed") {
                                        pushNotification(
                                            kind = "download_completed",
                                            title = dev.falsis.vessel.ui.i18n.VesselI18n.tr("downloads.notif_completed", "Download completed"),
                                            body = "${dl.title}$epTag",
                                            pluginId = dl.pluginId,
                                            nativeId = dl.nativeId,
                                            downloadId = dl.id,
                                        )
                                        if (_uiPreferences.value.playback.downloadNotificationsEnabled) {
                                            dev.falsis.vessel.service.DownloadForegroundService.notifyCompleted(appContext, dl)
                                        }
                                    } else {
                                        val errSuffix = dl.errorMessage?.take(80)?.let { " — $it" }.orEmpty()
                                        pushNotification(
                                            kind = "download_failed",
                                            title = dev.falsis.vessel.ui.i18n.VesselI18n.tr("downloads.notif_failed", "Download failed"),
                                            body = "${dl.title}$epTag$errSuffix",
                                            pluginId = dl.pluginId,
                                            nativeId = dl.nativeId,
                                            downloadId = dl.id,
                                        )
                                        if (_uiPreferences.value.playback.downloadNotificationsEnabled) {
                                            dev.falsis.vessel.service.DownloadForegroundService.notifyFailed(appContext, dl, dl.errorMessage)
                                        }
                                    }
                                }
                            }
                        }
                    }
            }
            "domain_permission_requested" -> {
                runCatching { json.decodeFromJsonElement<DomainPermissionPrompt>(obj) }
                    .onSuccess { prompt ->
                        _domainPrompts.update { cur ->
                            if (cur.any { it.pluginId == prompt.pluginId && it.domain == prompt.domain }) cur
                            else cur + prompt
                        }
                    }
            }
            "metadata_enriched" -> {
                runCatching { json.decodeFromJsonElement<MetadataEnrichedEvent>(obj) }
                    .onSuccess { _metadataEnriched.tryEmit(it) }
            }
            "oauth_completed" -> {
                runCatching { json.decodeFromJsonElement<OAuthCompletedEvent>(obj) }
                    .onSuccess { _oauthEvents.tryEmit(it) }
            }
            "streams_partial_result" -> {
                runCatching { json.decodeFromJsonElement<StreamsProgressEvent>(obj) }
                    .onSuccess { _streamEvents.tryEmit(it.copy(done = false)) }
            }
            "streams_review_candidates" -> {
                val rid = obj["requestId"]?.jsonPrimitive?.content ?: return
                val cands = obj["candidates"]?.let { el ->
                    runCatching { json.decodeFromJsonElement<List<CrossSourceMatch>>(el) }.getOrNull()
                }.orEmpty()
                if (cands.isNotEmpty()) {
                    _streamEvents.tryEmit(
                        StreamsProgressEvent(
                            requestId = rid,
                            reviewCandidates = cands,
                            done = false,
                        ),
                    )
                }
            }
            "plugin_update_available" -> {
                if (_uiPreferences.value.playback.updateNotificationsEnabled) {
                    val pluginName = obj["pluginName"]?.jsonPrimitive?.content
                        ?: obj["pluginId"]?.jsonPrimitive?.content
                        ?: "Plugin"
                    val latestVer = obj["latestVersion"]?.jsonPrimitive?.content.orEmpty()
                    val title = dev.falsis.vessel.ui.i18n.VesselI18n.tr("notifications.plugin_update", "Plugin Update Available")
                    val body = if (latestVer.isNotBlank()) "$pluginName · v$latestVer" else pluginName
                    pushNotification(
                        kind = "plugin_update",
                        title = title,
                        body = body,
                        pluginId = obj["pluginId"]?.jsonPrimitive?.content,
                    )
                }
            }
            "streams_completed" -> {
                val rid = obj["requestId"]?.jsonPrimitive?.content ?: return
                val total = obj["totalCount"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                _streamEvents.tryEmit(
                    StreamsProgressEvent(
                        requestId = rid,
                        completedCount = total,
                        totalCount = total,
                        done = true,
                    ),
                )
            }
        }
    }

    fun dismissDomainPrompt(prompt: DomainPermissionPrompt) {
        _domainPrompts.value = _domainPrompts.value.filterNot {
            it.pluginId == prompt.pluginId && it.domain == prompt.domain
        }
    }

    suspend fun respondDomainPrompt(prompt: DomainPermissionPrompt, allow: Boolean, permanent: Boolean) {
        dismissDomainPrompt(prompt)
        if (allow) {
            grantPluginDomain(prompt.pluginId, prompt.domain, permanent)
        }
    }

    fun notify(message: String) {
        _toasts.tryEmit(message)
    }

    fun notifyError(err: Throwable, fallback: String) {
        if (err is kotlinx.coroutines.CancellationException) return
        _toasts.tryEmit(err.message ?: fallback)
    }

    private fun requireCore(): VesselMobileCore =
        core ?: throw IllegalStateException(_initError.value ?: "Vessel native core unavailable")

    private fun syncAppSettingToSqliteAsync(key: String, encodedJson: String) {
        scope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                appSettingMutex.withLock {
                    runCatching { core?.setAppSettingJson(key, encodedJson) }
                }
            }
        }
    }

    private fun readSqlLongSetting(c: VesselMobileCore, key: String): Long {
        return runCatching {
            c.getAppSettingJson(key)?.let { json.decodeFromString<Long>(it) }
        }.getOrNull() ?: 0L
    }

    suspend fun refreshCoreState(forceFromSql: Boolean = false) = withContext(NonCancellable + Dispatchers.IO) {
        val c = core ?: return@withContext
        val nowMs = System.currentTimeMillis()
        val needsMigrationV2 = prefsStore.getInt("prefs_migration_version", 0) < 2
        val needsMigrationV3 = prefsStore.getInt("prefs_migration_version", 0) < 3

        // 1. Locale reconciliation (timestamped: local SharedPreferences wins unless SQLite is strictly newer or forceFromSql)
        val localLocale = prefsStore.getString("locale", null)?.takeIf { it.isNotBlank() }
        val localLocaleTs = prefsStore.getLong("locale_updated_at", 0L)
        val sqlLocale = runCatching {
            c.getAppSettingJson("app_setting:locale")?.let { json.decodeFromString<String>(it) }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        val sqlLocaleTs = readSqlLongSetting(c, "app_setting:locale_updated_at")
        val chosenLocale = when {
            forceFromSql && sqlLocale != null -> sqlLocale
            localLocale != null && (localLocaleTs >= sqlLocaleTs || sqlLocale == null) -> localLocale
            sqlLocale != null -> sqlLocale
            else -> _locale.value
        }
        val chosenLocaleTs = maxOf(localLocaleTs, sqlLocaleTs, if (needsMigrationV2) nowMs else 0L)
        _locale.value = chosenLocale
        prefsStore.edit()
            .putString("locale", chosenLocale)
            .putLong("locale_updated_at", chosenLocaleTs)
            .commit()
        if (sqlLocale != chosenLocale || sqlLocaleTs < chosenLocaleTs) {
            runCatching {
                c.setAppSettingJson("app_setting:locale", json.encodeToString(chosenLocale))
                c.setAppSettingJson("app_setting:locale_updated_at", json.encodeToString(chosenLocaleTs))
            }
        }

        // 2. Auto-check updates reconciliation
        val hasLocalAuto = prefsStore.contains("auto_check_updates")
        val localAuto = prefsStore.getBoolean("auto_check_updates", true)
        val sqlAutoUpdate = runCatching {
            c.getAppSettingJson("app_setting:auto_check_updates")?.let { json.decodeFromString<Boolean>(it) }
        }.getOrNull()
        val chosenAuto = if (forceFromSql && sqlAutoUpdate != null) {
            sqlAutoUpdate
        } else if (hasLocalAuto) {
            localAuto
        } else {
            sqlAutoUpdate ?: true
        }
        _autoCheckUpdates.value = chosenAuto
        prefsStore.edit().putBoolean("auto_check_updates", chosenAuto).apply()
        if (sqlAutoUpdate != chosenAuto) {
            runCatching { c.setAppSettingJson("app_setting:auto_check_updates", json.encodeToString(chosenAuto)) }
        }

        val sqlSkipped = runCatching {
            c.getAppSettingJson("app_setting:skipped_update_version")?.let { json.decodeFromString<String?>(it) }
        }.getOrNull()
        if (!sqlSkipped.isNullOrBlank()) {
            _skippedUpdateVersion.value = sqlSkipped
            prefsStore.edit().putString("skipped_update_version", sqlSkipped).apply()
        } else if (!_skippedUpdateVersion.value.isNullOrBlank()) {
            runCatching { c.setAppSettingJson("app_setting:skipped_update_version", json.encodeToString(_skippedUpdateVersion.value)) }
        }

        val localLastTab = prefsStore.getString("last_visited_tab", null)?.takeIf { it.isNotBlank() }
        val sqlLastTab = runCatching {
            c.getAppSettingJson("app_setting:last_visited_tab")?.let { json.decodeFromString<String>(it) }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        val chosenLastTab = if (forceFromSql && sqlLastTab != null) sqlLastTab else (localLastTab ?: sqlLastTab ?: "home")
        _lastVisitedTab.value = chosenLastTab
        prefsStore.edit().putString("last_visited_tab", chosenLastTab).apply()

        runCatching {
            c.getAppSettingJson("live_channel_preferred_streams")?.let { raw ->
                val decoded = json.decodeFromString<Map<String, LiveChannelStreamPref>>(raw)
                synchronized(liveStreamPrefsLock) {
                    val merged = liveStreamPrefsMap.toMutableMap()
                    decoded.forEach { (k, v) ->
                        val prev = merged[k]
                        if (prev == null || v.updatedAtEpochMs >= prev.updatedAtEpochMs) {
                            merged[k] = v
                        }
                    }
                    liveStreamPrefsMap = merged
                    prefsStore.edit().putString("live_channel_preferred_streams", json.encodeToString(merged)).apply()
                }
            }
        }

        runCatching {
            val info = json.decodeFromString<EngineInfo>(c.getEngineInfoJson())
            _engineInfo.value = info
            VesselI18n.init(appContext, _locale.value, info.localesDir)
        }

        // 3. Theme reconciliation (timestamped: local SharedPreferences wins unless SQLite is strictly newer or forceFromSql)
        runCatching {
            val rawList = json.decodeFromString<List<ThemeSpec>>(c.listThemesJson())
            val list = buildList {
                add(dynamicMaterialTheme)
                rawList.filterNotTo(this) { it.id == DYNAMIC_MATERIAL_THEME_ID }
            }
            _themes.value = list
            val localThemeId = prefsStore.getString("theme_id", null)?.takeIf { it.isNotBlank() }
            val localThemeTs = prefsStore.getLong("theme_id_updated_at", 0L)
            val sqlThemeId = runCatching {
                c.getAppSettingJson("app_setting:theme_id")?.let { json.decodeFromString<String>(it) }
            }.getOrNull()?.takeIf { it.isNotBlank() }
            val sqlThemeTs = readSqlLongSetting(c, "app_setting:theme_id_updated_at")
            val savedThemeId = when {
                forceFromSql && sqlThemeId != null -> sqlThemeId
                localThemeId != null && (localThemeTs >= sqlThemeTs || sqlThemeId == null) -> localThemeId
                sqlThemeId != null -> sqlThemeId
                else -> "catppuccin-mocha"
            }
            val chosenThemeTs = maxOf(localThemeTs, sqlThemeTs, if (needsMigrationV2) nowMs else 0L)
            prefsStore.edit()
                .putString("theme_id", savedThemeId)
                .putLong("theme_id_updated_at", chosenThemeTs)
                .commit()
            if (sqlThemeId != savedThemeId || sqlThemeTs < chosenThemeTs) {
                runCatching {
                    c.setAppSettingJson("app_setting:theme_id", json.encodeToString(savedThemeId))
                    c.setAppSettingJson("app_setting:theme_id_updated_at", json.encodeToString(chosenThemeTs))
                }
            }
            _activeTheme.value = list.firstOrNull { it.id == savedThemeId } ?: list.firstOrNull() ?: ThemeSpec()
        }

        // 4. UiPreferences reconciliation (timestamped: local SharedPreferences is authoritative against stale SQLite/WAL)
        uiPrefsMutex.withLock {
            val localUiRaw = prefsStore.getString("ui_preferences_json", null)
            val localUiDecoded = localUiRaw?.let { runCatching { json.decodeFromString<UiPreferences>(it) }.getOrNull() }
            val localUiTs = prefsStore.getLong("ui_preferences_updated_at", 0L)
            val sqlUiDecoded = runCatching { json.decodeFromString<UiPreferences>(c.getUiPreferencesJson()) }.getOrNull()
            val sqlUiTs = readSqlLongSetting(c, "app_setting:ui_preferences_updated_at")

            val chosenUi = when {
                forceFromSql && sqlUiDecoded != null -> sqlUiDecoded
                localUiDecoded != null && (localUiTs >= sqlUiTs || sqlUiDecoded == null) -> {
                    // During v2 upgrade migration: if local was never saved with a timestamp (ts==0) and equals default while SQLite has non-default, adopt SQLite
                    if (needsMigrationV2 && localUiTs == 0L && localUiDecoded == UiPreferences() && sqlUiDecoded != null && sqlUiDecoded != UiPreferences()) {
                        sqlUiDecoded
                    } else {
                        localUiDecoded
                    }
                }
                sqlUiDecoded != null -> sqlUiDecoded
                else -> _uiPreferences.value
            }
            val chosenUiTs = maxOf(localUiTs, sqlUiTs, if (needsMigrationV2) nowMs else 0L)
            val encodedUi = json.encodeToString(chosenUi)
            _uiPreferences.value = chosenUi
            uiPrefsLoaded = true
            prefsStore.edit()
                .putString("ui_preferences_json", encodedUi)
                .putLong("ui_preferences_updated_at", chosenUiTs)
                .putBoolean("ui_preferences_dirty", false)
                .commit()
            if (sqlUiDecoded != chosenUi || sqlUiTs < chosenUiTs) {
                runCatching {
                    c.setUiPreferencesJson(encodedUi)
                    c.setAppSettingJson("app_setting:ui_preferences_updated_at", json.encodeToString(chosenUiTs))
                }
            }
        }

        runCatching {
            _plugins.value = json.decodeFromString<List<PluginListEntry>>(c.listPluginsJson())
        }

        // 5. StudioState reconciliation (timestamped: local SharedPreferences is authoritative against stale SQLite/WAL)
        studioStateMutex.withLock {
            val localStudioRaw = prefsStore.getString("studio_state_json", null)
            val localStudioDecoded = localStudioRaw?.let { runCatching { json.decodeFromString<StudioState>(it) }.getOrNull() }
            val localStudioTs = prefsStore.getLong("studio_state_updated_at", 0L)
            val sqlStudioDecoded = runCatching { json.decodeFromString<StudioState>(c.getStudioStateJson()) }.getOrNull()
            val sqlStudioTs = readSqlLongSetting(c, "app_setting:studio_state_updated_at")
            val defaultStudio = StudioState()

            val chosenStudio = when {
                forceFromSql && sqlStudioDecoded != null -> sqlStudioDecoded
                localStudioDecoded != null && (localStudioTs >= sqlStudioTs || sqlStudioDecoded == null) -> {
                    if (needsMigrationV2 && localStudioTs == 0L && localStudioDecoded == defaultStudio && sqlStudioDecoded != null && sqlStudioDecoded != defaultStudio) {
                        sqlStudioDecoded
                    } else {
                        localStudioDecoded
                    }
                }
                sqlStudioDecoded != null -> sqlStudioDecoded
                else -> _studioState.value
            }
            val chosenStudioTs = maxOf(localStudioTs, sqlStudioTs, if (needsMigrationV2) nowMs else 0L)
            val encodedStudio = json.encodeToString(chosenStudio)
            _studioState.value = chosenStudio
            studioStateLoaded = true
            prefsStore.edit()
                .putString("studio_state_json", encodedStudio)
                .putLong("studio_state_updated_at", chosenStudioTs)
                .putBoolean("studio_state_dirty", false)
                .commit()
            if (sqlStudioDecoded != chosenStudio || sqlStudioTs < chosenStudioTs) {
                runCatching {
                    c.saveStudioStateJson(encodedStudio)
                    c.setAppSettingJson("app_setting:studio_state_updated_at", json.encodeToString(chosenStudioTs))
                }
            }
        }

        runCatching {
            _widgetCatalog.value = json.decodeFromString<List<WidgetCatalogEntry>>(c.listWidgetCatalogJson())
        }
        // 6. AutomationRules reconciliation (timestamped: local SharedPreferences is authoritative against stale SQLite/WAL)
        automationRulesMutex.withLock {
            val localRulesRaw = prefsStore.getString("automation_rules_json", null)
            val localRulesDecoded = localRulesRaw?.let { runCatching { json.decodeFromString<List<AutomationRule>>(it) }.getOrNull() }
            val localRulesTs = prefsStore.getLong("automation_rules_updated_at", 0L)
            val sqlRulesRaw = runCatching { c.getAppSettingJson("studio_automation_rules") }.getOrNull()
            val sqlRulesDecoded = sqlRulesRaw?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<List<AutomationRule>>(it) }.getOrNull()
            }
            val sqlRulesTs = readSqlLongSetting(c, "app_setting:studio_automation_rules_updated_at")
            val chosenRules = when {
                forceFromSql && sqlRulesDecoded != null -> sqlRulesDecoded
                localRulesDecoded != null && (localRulesTs >= sqlRulesTs || sqlRulesDecoded == null) -> {
                    if (needsMigrationV3 && localRulesTs == 0L && localRulesDecoded.isEmpty() && !sqlRulesDecoded.isNullOrEmpty()) {
                        sqlRulesDecoded
                    } else {
                        localRulesDecoded
                    }
                }
                sqlRulesDecoded != null -> sqlRulesDecoded
                else -> _automationRules.value
            }
            val chosenRulesTs = maxOf(localRulesTs, sqlRulesTs, if (needsMigrationV3) nowMs else 0L)
            val encodedRules = json.encodeToString(chosenRules)
            _automationRules.value = chosenRules
            prefsStore.edit()
                .putString("automation_rules_json", encodedRules)
                .putLong("automation_rules_updated_at", chosenRulesTs)
                .commit()
            if (sqlRulesDecoded != chosenRules || sqlRulesTs < chosenRulesTs) {
                runCatching {
                    c.setAppSettingJson("studio_automation_rules", encodedRules)
                    c.setAppSettingJson("app_setting:studio_automation_rules_updated_at", json.encodeToString(chosenRulesTs))
                }
            }
        }
        // 7. PlayerProfiles reconciliation (timestamped: local SharedPreferences is authoritative)
        playerProfilesMutex.withLock {
            val localRaw = prefsStore.getString("player_profiles_json", null)
            val localDecoded = localRaw?.let { runCatching { json.decodeFromString<List<PlayerProfile>>(it) }.getOrNull() }
            val localTs = prefsStore.getLong("player_profiles_updated_at", 0L)
            val sqlRaw = runCatching { c.getAppSettingJson("studio_player_profiles") }.getOrNull()
            val sqlDecoded = sqlRaw?.takeIf { it.isNotBlank() }?.let {
                runCatching { json.decodeFromString<List<PlayerProfile>>(it) }.getOrNull()
            }
            val sqlTs = readSqlLongSetting(c, "app_setting:studio_player_profiles_updated_at")
            val chosen = when {
                forceFromSql && sqlDecoded != null -> sqlDecoded
                localDecoded != null && (localTs >= sqlTs || sqlDecoded == null) -> localDecoded
                sqlDecoded != null -> sqlDecoded
                else -> _playerProfiles.value
            }
            val chosenTs = maxOf(localTs, sqlTs)
            val encoded = json.encodeToString(chosen)
            _playerProfiles.value = chosen
            prefsStore.edit()
                .putString("player_profiles_json", encoded)
                .putLong("player_profiles_updated_at", chosenTs)
                .commit()
            if (sqlDecoded != chosen || sqlTs < chosenTs) {
                runCatching {
                    c.setAppSettingJson("studio_player_profiles", encoded)
                    c.setAppSettingJson("app_setting:studio_player_profiles_updated_at", json.encodeToString(chosenTs))
                }
            }
        }
        if (needsMigrationV3) {
            prefsStore.edit().putInt("prefs_migration_version", 3).commit()
        }
        runCatching {
            _libraryStats.value = json.decodeFromString<LibraryStats>(c.getLibraryStatsJson())
        }
    }

    fun setLocale(code: String) {
        val now = System.currentTimeMillis()
        _locale.value = code
        prefsStore.edit()
            .putString("locale", code)
            .putLong("locale_updated_at", now)
            .commit()
        syncAppSettingToSqliteAsync("app_setting:locale", json.encodeToString(code))
        syncAppSettingToSqliteAsync("app_setting:locale_updated_at", json.encodeToString(now))
        VesselI18n.init(appContext, code, _engineInfo.value?.localesDir)
    }

    fun selectTheme(themeId: String) {
        val now = System.currentTimeMillis()
        prefsStore.edit()
            .putString("theme_id", themeId)
            .putLong("theme_id_updated_at", now)
            .commit()
        syncAppSettingToSqliteAsync("app_setting:theme_id", json.encodeToString(themeId))
        syncAppSettingToSqliteAsync("app_setting:theme_id_updated_at", json.encodeToString(now))
        _activeTheme.value = _themes.value.firstOrNull { it.id == themeId } ?: ThemeSpec()
    }

    fun setLastVisitedTab(tabKey: String) {
        val clean = tabKey.trim().ifBlank { "home" }
        _lastVisitedTab.value = clean
        prefsStore.edit().putString("last_visited_tab", clean).apply()
        syncAppSettingToSqliteAsync("app_setting:last_visited_tab", json.encodeToString(clean))
    }

    private fun buildLiveChannelMemoryKey(pluginId: String, nativeId: String?, streamId: String?): String {
        val id = (streamId?.takeIf { it.isNotBlank() } ?: nativeId.orEmpty()).trim()
        return "$pluginId::$id"
    }

    fun getPreferredLiveStreamIndex(
        pluginId: String,
        nativeId: String?,
        streamId: String?,
        streams: List<StreamCandidate>,
    ): Int {
        if (streams.isEmpty()) return 0
        val fallbackIdx = streams.indexOfFirst { it.isDefault }.takeIf { it >= 0 } ?: 0
        val key = buildLiveChannelMemoryKey(pluginId, nativeId, streamId)
        val altKey = if (!nativeId.isNullOrBlank() && !streamId.isNullOrBlank() && nativeId != streamId) {
            buildLiveChannelMemoryKey(pluginId, nativeId, nativeId)
        } else null
        val pref = synchronized(liveStreamPrefsLock) {
            liveStreamPrefsMap[key] ?: altKey?.let { liveStreamPrefsMap[it] }
        } ?: return fallbackIdx

        if (pref.url.isNotBlank()) {
            val byUrl = streams.indexOfFirst { it.url == pref.url }
            if (byUrl >= 0) return byUrl
        }
        val prefLabel = pref.label?.trim()?.lowercase()
        if (!prefLabel.isNullOrBlank()) {
            val byLabel = streams.indexOfFirst { it.label.trim().lowercase() == prefLabel }
            if (byLabel >= 0) return byLabel
        }
        if (pref.index in streams.indices) return pref.index
        return fallbackIdx
    }

    fun savePreferredLiveStream(
        pluginId: String,
        nativeId: String?,
        streamId: String?,
        candidate: StreamCandidate?,
        index: Int,
    ) {
        if (candidate == null) return
        val key = buildLiveChannelMemoryKey(pluginId, nativeId, streamId)
        val entry = LiveChannelStreamPref(
            url = candidate.url,
            label = candidate.label,
            index = index,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        val encoded = synchronized(liveStreamPrefsLock) {
            liveStreamPrefsMap[key] = entry
            if (liveStreamPrefsMap.size > 350) {
                val trimmed = liveStreamPrefsMap.entries
                    .sortedByDescending { it.value.updatedAtEpochMs }
                    .take(300)
                    .associate { it.key to it.value }
                    .toMutableMap()
                liveStreamPrefsMap = trimmed
            }
            json.encodeToString(liveStreamPrefsMap.toMap())
        }
        prefsStore.edit().putString("live_channel_preferred_streams", encoded).apply()
        syncAppSettingToSqliteAsync("live_channel_preferred_streams", encoded)
    }

    suspend fun getHomeFeeds(pluginIds: List<String>? = null): List<HomeShelfResult> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getHomeFeedsJson(pluginIds))
    }

    suspend fun loadHomeFeedsProgressive(
        pluginIds: List<String>,
        forceRefresh: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext
        val targetSet = pluginIds.toSet()
        if (pluginIds.isEmpty()) {
            _homeFeedShelves.value = emptyList()
            _homeFeedLoading.value = false
            return@withContext
        }

        if (forceRefresh) {
            runCatching { c.clearRuntimeCaches() }
            homeInitialBackgroundSyncDone = false
        } else {
            // Keep existing loaded shelves and drop only deselected plugins immediately.
            _homeFeedShelves.value = _homeFeedShelves.value.filter { it.pluginId in targetSet }
            if (_homeFeedShelves.value.isEmpty()) {
                runCatching {
                    val cached = json.decodeFromString<List<CachedHomeShelf>>(c.getCachedHomeFeedsJson(pluginIds))
                    if (cached.isNotEmpty()) {
                        _homeFeedShelves.value = cached.map {
                            HomeShelfResult(
                                pluginId = it.pluginId,
                                pluginName = it.pluginName,
                                sections = it.sections,
                            )
                        }
                    }
                }
            }
        }

        val alreadyPresent = _homeFeedShelves.value
            .filter { it.sections.isNotEmpty() }
            .map { it.pluginId }
            .toSet()
        val idsToFetch = when {
            forceRefresh -> pluginIds
            !homeInitialBackgroundSyncDone -> pluginIds
            else -> pluginIds.filterNot { it in alreadyPresent }
        }
        if (idsToFetch.isEmpty()) {
            _homeFeedLoading.value = false
            return@withContext
        }

        _homeFeedLoading.value = _homeFeedShelves.value.isEmpty()
        runCatching {
            activeHomeStreamRequestId = c.startHomeFeedsStream(idsToFetch)
        }.onFailure {
            _homeFeedLoading.value = false
        }
    }

    suspend fun refreshContinueWatching(limit: Int = 20): List<ContinueWatchingEntry> =
        listContinueWatching(limit)

    suspend fun searchStreams(query: String, pluginIds: List<String>? = null): String = withContext(Dispatchers.IO) {
        requireCore().searchStreams(query, null, 1u, pluginIds)
    }

    suspend fun cancelSearch() = withContext(Dispatchers.IO) {
        core?.cancelSearch()
    }

    suspend fun getDetails(pluginId: String, nativeId: String): MediaDetail = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getDetailsJson(pluginId, nativeId, _locale.value))
    }

    suspend fun getStreams(pluginId: String, episodeId: String): StreamResult = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getStreamsJson(pluginId, episodeId))
    }

    suspend fun setMetadataOverride(
        pluginId: String,
        nativeId: String,
        canonicalId: String?,
        isDisabled: Boolean,
    ) = withContext(Dispatchers.IO) {
        requireCore().setMetadataOverride(pluginId, nativeId, canonicalId, isDisabled)
    }

    suspend fun getSkipSegments(payload: GetSkipSegmentsPayload): List<SkipSegment> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getSkipSegmentsJson(json.encodeToString(payload)))
    }

    suspend fun preparePlaybackUrl(candidate: StreamCandidate): String = withContext(Dispatchers.IO) {
        requireCore().preparePlaybackUrl(json.encodeToString(candidate))
    }

    suspend fun fetchTextViaProxy(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val isLocal = url.startsWith("http://127.0.0.1:") || url.startsWith("http://localhost:")
            val targetUrl = if (isLocal) {
                url
            } else {
                preparePlaybackUrl(
                    StreamCandidate(
                        url = url,
                        kind = "auto",
                        label = "Subtitle",
                        headers = headers,
                        flags = listOf("requires_proxy"),
                    ),
                )
            }
            val conn = java.net.URL(targetUrl).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code fetching subtitle")
                }
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }

    suspend fun recordProgress(progress: PlaybackProgress) = withContext(Dispatchers.IO) {
        val withTimestamp = if (progress.lastWatchedAt.isBlank()) {
            progress.copy(lastWatchedAt = Instant.now().toString())
        } else {
            progress
        }
        requireCore().recordProgressJson(json.encodeToString(withTimestamp))
    }

    suspend fun listContinueWatching(limit: Int = 20): List<ContinueWatchingEntry> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        val list = json.decodeFromString<List<ContinueWatchingEntry>>(c.listContinueWatchingJson(limit.toUInt()))
        _continueWatching.value = list
        list
    }

    suspend fun listMediaWatchProgress(pluginId: String, nativeId: String): List<PlaybackProgress> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.listMediaWatchProgressJson(pluginId, nativeId))
    }

    suspend fun deleteWatchProgress(pluginId: String, nativeId: String) = withContext(Dispatchers.IO) {
        requireCore().deleteWatchProgress(pluginId, nativeId)
        _continueWatching.value = _continueWatching.value.filterNot {
            it.progress.media.pluginId == pluginId && it.progress.media.nativeId == nativeId
        }
    }

    suspend fun listLibrary(status: String? = null): List<LibraryItem> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.listLibraryJson(status))
    }

    suspend fun upsertLibrary(item: LibraryItem) = withContext(Dispatchers.IO) {
        requireCore().upsertLibraryJson(json.encodeToString(item))
        refreshLibraryStats()
    }

    suspend fun deleteLibraryItem(pluginId: String, nativeId: String) = withContext(Dispatchers.IO) {
        requireCore().deleteLibraryItem(pluginId, nativeId)
        refreshLibraryStats()
    }

    suspend fun batchMarkEpisodesWatched(payload: BatchMarkEpisodesPayload) = withContext(Dispatchers.IO) {
        requireCore().batchMarkEpisodesWatchedJson(json.encodeToString(payload))
        refreshLibraryStats()
    }

    suspend fun getLibraryStats(): LibraryStats = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext _libraryStats.value
        val stats = json.decodeFromString<LibraryStats>(c.getLibraryStatsJson())
        _libraryStats.value = stats
        stats
    }

    suspend fun refreshLibraryStats() {
        runCatching { getLibraryStats() }
    }

    suspend fun listPlugins(): List<PluginListEntry> = withContext(Dispatchers.IO) {
        val list = json.decodeFromString<List<PluginListEntry>>(requireCore().listPluginsJson())
        _plugins.value = list
        list
    }

    suspend fun resolveSource(rawInput: String): ResolvedSource = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().resolveSourceJson(rawInput))
    }

    suspend fun installSource(rawInput: String, repoId: String? = null): InstallResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<InstallResult>(requireCore().installSourceJson(rawInput, repoId))
        refreshCoreState()
        val curSel = _uiPreferences.value.home.selectedPlugins
        if (curSel != null) {
            val nextSel = if (curSel.isEmpty()) null else (curSel + res.pluginId).distinct()
            runCatching {
                saveUiPreferences(_uiPreferences.value.copy(home = _uiPreferences.value.home.copy(selectedPlugins = nextSel)))
            }
        }
        res
    }

    suspend fun setPluginEnabled(pluginId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setPluginEnabled(pluginId, enabled)
        refreshCoreState()
    }

    suspend fun uninstallPlugin(pluginId: String) = withContext(Dispatchers.IO) {
        requireCore().uninstallPlugin(pluginId)
        refreshCoreState()
    }

    suspend fun checkPluginUpdates(): List<PluginUpdateInfo> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().checkPluginUpdatesJson())
    }

    suspend fun updatePlugin(pluginId: String): UpdatePluginResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<UpdatePluginResult>(requireCore().updatePluginJson(pluginId))
        refreshCoreState()
        res
    }

    suspend fun updateAllPlugins(): BatchUpdateResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<BatchUpdateResult>(requireCore().updateAllPluginsJson())
        refreshCoreState()
        res
    }

    suspend fun grantPluginDomain(pluginId: String, domain: String, permanent: Boolean) = withContext(Dispatchers.IO) {
        requireCore().grantPluginDomain(pluginId, domain, permanent)
        refreshCoreState()
    }

    suspend fun revokePluginDomain(pluginId: String, domain: String) = withContext(Dispatchers.IO) {
        requireCore().revokePluginDomain(pluginId, domain)
        refreshCoreState()
    }

    suspend fun checkPluginsHealth(): List<PluginHealthReport> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().checkPluginsHealthJson())
    }

    suspend fun exportPluginPack(): String = withContext(Dispatchers.IO) {
        requireCore().exportPluginPackJson()
    }

    suspend fun discoverCatalog(query: DiscoverCatalogQuery): DiscoverCatalogPage = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().discoverCatalogJson(json.encodeToString(query)))
    }

    suspend fun getAiringSchedule(): List<AiringScheduleEntry> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getAiringScheduleJson())
    }

    suspend fun listDownloads(): List<StoredDownload> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.listDownloadsJson())
    }

    fun requestNotificationPermissionIfNeeded() {
        _notificationPermissionRequests.tryEmit(Unit)
    }

    suspend fun enqueueDownload(payload: EnqueueDownloadPayload): StoredDownload = withContext(Dispatchers.IO) {
        if (_uiPreferences.value.playback.downloadNotificationsEnabled) {
            requestNotificationPermissionIfNeeded()
        }
        val dl = json.decodeFromString<StoredDownload>(requireCore().enqueueDownloadJson(json.encodeToString(payload)))
        runCatching { dev.falsis.vessel.service.DownloadForegroundService.ensureRunning(appContext) }
        _downloadsChanged.tryEmit(Unit)
        dl
    }

    suspend fun pauseDownload(downloadId: String) = withContext(Dispatchers.IO) {
        requireCore().pauseDownload(downloadId)
        _downloadsChanged.tryEmit(Unit)
    }

    suspend fun pauseAllDownloads() = withContext(Dispatchers.IO) {
        requireCore().pauseAllDownloads()
        _downloadsChanged.tryEmit(Unit)
    }

    suspend fun resumeDownload(downloadId: String): StoredDownload = withContext(Dispatchers.IO) {
        val dl = json.decodeFromString<StoredDownload>(requireCore().resumeDownloadJson(downloadId))
        runCatching { dev.falsis.vessel.service.DownloadForegroundService.ensureRunning(appContext) }
        _downloadsChanged.tryEmit(Unit)
        dl
    }

    suspend fun deleteDownload(downloadId: String) = withContext(Dispatchers.IO) {
        requireCore().deleteDownload(downloadId)
        synchronized(lastDownloadStatuses) { lastDownloadStatuses.remove(downloadId) }
        _downloadProgress.value = _downloadProgress.value - downloadId
        _downloadsChanged.tryEmit(Unit)
    }

    suspend fun getOfflineMediaDetail(pluginId: String, nativeId: String): MediaDetail? = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext null
        val fromCore = runCatching {
            val method = c.javaClass.getMethod("getOfflineMediaDetailJson", String::class.java, String::class.java)
            val raw = method.invoke(c, pluginId, nativeId) as? String ?: return@runCatching null
            if (raw.isBlank() || raw == "null") null
            else json.decodeFromString<MediaDetail>(raw)
        }.getOrNull()
        if (fromCore != null) return@withContext fromCore
        val matched = runCatching {
            listDownloads().filter { it.status == "completed" && it.pluginId == pluginId && it.nativeId == nativeId }
        }.getOrDefault(emptyList())
        val sample = matched.firstOrNull() ?: return@withContext null
        val cleanTitle = sample.title.replace(Regex("\\s+—\\s+S\\d+E\\d+$", RegexOption.IGNORE_CASE), "")
        val isMovie = matched.all { it.season == null && it.episode == null }
        MediaDetail(
            nativeId = nativeId,
            pluginId = pluginId,
            type = if (isMovie) "movie" else "series",
            title = cleanTitle,
            episodes = matched.mapIndexed { idx, dl ->
                Episode(
                    streamId = "offline:${dl.id}",
                    season = dl.season ?: 1,
                    episode = dl.episode ?: (idx + 1),
                    title = dl.streamLabel ?: dl.title,
                )
            },
        )
    }

    suspend fun reorderDownloads(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        requireCore().reorderDownloads(orderedIds)
    }

    suspend fun prepareLocalDownloadPlayback(downloadId: String): LocalPlaybackBundle = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().prepareLocalDownloadPlaybackJson(downloadId))
    }

    suspend fun listIptvProfiles(): List<StoredIptvProfile> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.listIptvProfilesJson())
    }

    suspend fun upsertIptvProfile(payload: UpsertIptvProfilePayload): StoredIptvProfile = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().upsertIptvProfileJson(json.encodeToString(payload)))
    }

    suspend fun syncIptvProfile(profileId: String): Int = withContext(Dispatchers.IO) {
        requireCore().syncIptvProfile(profileId).toInt()
    }

    suspend fun syncIptvEpg(profileId: String): Int = withContext(Dispatchers.IO) {
        requireCore().syncIptvEpg(profileId).toInt()
    }

    suspend fun searchIptvChannels(
        profileId: String? = null,
        query: String? = null,
        groupTitle: String? = null,
        favoritesOnly: Boolean = false,
    ): List<StoredIptvChannel> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.searchIptvChannelsJson(profileId, query, groupTitle, favoritesOnly, 250u))
    }

    suspend fun setIptvFavorite(channelId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setIptvFavorite(channelId, isFavorite)
    }

    suspend fun playIptvChannel(channel: StoredIptvChannel, userAgent: String?): String = withContext(Dispatchers.IO) {
        requireCore().playIptvChannel(json.encodeToString(channel), userAgent)
    }

    suspend fun deleteIptvProfile(profileId: String) = withContext(Dispatchers.IO) {
        requireCore().deleteIptvProfile(profileId)
    }

    suspend fun listIptvGroups(profileId: String): List<String> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        c.listIptvGroups(profileId)
    }

    suspend fun getEpgNowNext(profileId: String, tvgId: String): EpgNowNext = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getEpgNowNextJson(profileId, tvgId, null))
    }

    suspend fun clearRuntimeCaches() = withContext(Dispatchers.IO) {
        core?.clearRuntimeCaches()
    }

    suspend fun solveChallengeInteractive(url: String): String = withContext(Dispatchers.IO) {
        requireCore().solveChallengeInteractiveJson(url)
    }

    suspend fun clearWebviewSessions(): ULong = withContext(Dispatchers.IO) {
        core?.clearWebviewSessions() ?: 0uL
    }

    fun isWebviewEnabled(): Boolean {
        return core?.isWebviewEnabled() ?: true
    }

    suspend fun setWebviewEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setWebviewEnabled(enabled)
    }

    /**
     * Fetches the live grouped Shortcode Store catalog directly from Rust core (`VesselEngine`),
     * which reads the official GitHub Gist registry with cache-busting (no stale local cache).
     */
    suspend fun listShortcodeStore(): List<ShortcodeStoreEntry> = withContext(Dispatchers.IO) {
        val raw = requireCore().listShortcodeStoreJson()
        json.decodeFromString<List<ShortcodeStoreEntry>>(raw)
    }

    /**
     * RAM-safe cross-source automatic title search across all enabled VOD/search plugins.
     * Limits concurrency to 2 on TV/low-RAM devices so QuickJS never triggers OOM.
     */
    suspend fun discoverCrossSourceMatches(
        excludePluginId: String?,
        title: String,
        originalTitle: String? = null,
        year: Int? = null,
        mediaType: String = "movie",
        isTvOrLowRam: Boolean = false,
        onPartialMatch: ((CrossSourceMatch?, Int, Int) -> Unit)? = null,
    ): List<CrossSourceMatch> = withContext(Dispatchers.IO) {
        val q = title.trim()
        if (q.isEmpty()) return@withContext emptyList()
        fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        val queryNorms = buildList {
            add(norm(q))
            originalTitle?.let { orig ->
                val n = norm(orig)
                if (n.isNotEmpty() && !contains(n)) add(n)
            }
        }
        val targets = _plugins.value.filter { p ->
            p.enabled &&
                p.manifest.id != excludePluginId &&
                p.manifest.id != "titles-container" &&
                p.manifest.id != "subtitles-container" &&
                p.manifest.capabilities.contains("vod") &&
                p.manifest.capabilities.contains("search")
        }
        val sem = kotlinx.coroutines.sync.Semaphore(if (isTvOrLowRam) 2 else 4)
        val total = targets.size
        val completed = java.util.concurrent.atomic.AtomicInteger(0)
        kotlinx.coroutines.coroutineScope {
            targets.map { plug ->
                async {
                    sem.acquire()
                    try {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val page = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                            try {
                                searchPluginSync(plug.manifest.id, q, 1)
                            } catch (ce: kotlinx.coroutines.CancellationException) {
                                throw ce
                            } catch (_: Throwable) {
                                null
                            }
                        }
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        var best: CrossSourceMatch? = null
                        if (page != null) {
                            for (item in page.items) {
                                val candNorm = norm(item.title)
                                if (candNorm.isEmpty()) continue
                                var bestScore = 0
                                for (qn in queryNorms) {
                                    var score = when {
                                        candNorm == qn -> 92
                                        candNorm.contains(qn) || qn.contains(candNorm) -> 72
                                        else -> {
                                            val qw = qn.split(" ").toSet()
                                            val cw = candNorm.split(" ").toSet()
                                            val inter = qw.intersect(cw).size
                                            val denom = maxOf(qw.size, cw.size, 1)
                                            (inter * 70) / denom
                                        }
                                    }
                                    if (item.type.equals(mediaType, ignoreCase = true)) score += 5
                                    if (year != null && item.year != null) {
                                        if (year == item.year) score += 8
                                        else if (kotlin.math.abs(year - item.year) <= 1) score += 3
                                    }
                                    if (score.coerceAtMost(100) > bestScore) bestScore = score.coerceAtMost(100)
                                }
                                if (bestScore >= 45 && (best == null || bestScore > best.score)) {
                                    best = CrossSourceMatch(
                                        pluginId = plug.manifest.id,
                                        pluginName = plug.manifest.name,
                                        pluginIconUrl = plug.manifest.icon,
                                        nativeId = item.nativeId,
                                        matchedTitle = item.title,
                                        year = item.year,
                                        poster = item.poster,
                                        score = bestScore,
                                    )
                                }
                            }
                        }
                        val done = completed.incrementAndGet()
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        onPartialMatch?.invoke(best, done, total)
                        best
                    } finally {
                        sem.release()
                    }
                }
            }.mapNotNull { it.await() }
                .sortedWith(compareByDescending<CrossSourceMatch> { it.score }.thenBy { it.pluginName })
        }
    }

    fun onMemoryPressure(critical: Boolean) {
        _lowMemoryPressure.value = critical
        if (critical) {
            scope.launch {
                runCatching { core?.clearRuntimeCaches() }
            }
        }
    }

    suspend fun getPluginSettingsMap(pluginId: String): Map<String, JsonElement> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getPluginSettingsJson(pluginId))
    }

    suspend fun setPluginSettingsMap(pluginId: String, values: Map<String, JsonElement>) = withContext(Dispatchers.IO) {
        requireCore().setPluginSettingsJson(pluginId, json.encodeToString(values))
    }

    suspend fun importThemeJson(themeJson: String): ThemeSpec = withContext(Dispatchers.IO) {
        val spec = json.decodeFromString<ThemeSpec>(requireCore().importThemeJson(themeJson))
        refreshCoreState()
        selectTheme(spec.id)
        spec
    }

    suspend fun setAlwaysProxy(enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setAlwaysProxy(enabled)
        refreshCoreState()
    }

    suspend fun setMetadataEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setMetadataEnabled(enabled)
        refreshCoreState()
    }

    suspend fun setTmdbApiKey(apiKey: String?) = withContext(Dispatchers.IO) {
        requireCore().setTmdbApiKey(apiKey)
    }

    suspend fun setSimklClientId(clientId: String?) = withContext(Dispatchers.IO) {
        requireCore().setSimklClientId(clientId)
    }

    suspend fun getStreamsWithLinked(
        pluginId: String,
        nativeId: String,
        episodeId: String,
        season: Int,
        episode: Int,
        absoluteEpisode: Int? = null,
        isMovie: Boolean = false,
    ): StreamResult = withContext(Dispatchers.IO) {
        json.decodeFromString(
            requireCore().getStreamsWithLinkedJson(
                pluginId,
                nativeId,
                episodeId,
                season.toUInt(),
                episode.toUInt(),
                absoluteEpisode?.toUInt(),
                isMovie,
            ),
        )
    }

    suspend fun searchPluginSync(pluginId: String, query: String, page: Int = 1): SearchPageResult =
        withContext(Dispatchers.IO) {
            json.decodeFromString(requireCore().searchPluginSyncJson(pluginId, query, page.toUInt()))
        }

    suspend fun searchMetadata(
        query: String,
        provider: String = "all",
        preferredLang: String = _locale.value,
    ): MetadataSearchResponse = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().searchMetadataJson(query, provider, preferredLang))
    }

    suspend fun listSubtitlePlugins(): List<SubtitlePluginInfo> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().listSubtitlePluginsJson())
    }

    suspend fun searchSubtitles(
        query: SubtitleQueryPayload,
        targetPlugins: List<String>? = null,
    ): SubtitleSearchOutcome = withContext(Dispatchers.IO) {
        json.decodeFromString(
            requireCore().searchSubtitlesJson(json.encodeToString(query), targetPlugins),
        )
    }

    suspend fun resolveSubtitle(
        pluginId: String,
        subtitleId: String,
        lang: String,
        label: String,
    ): SubtitleTrack = withContext(Dispatchers.IO) {
        json.decodeFromString(
            requireCore().resolveSubtitleJson(pluginId, subtitleId, lang, label),
        )
    }

    suspend fun getLinkedSources(pluginId: String, nativeId: String): List<LinkedMediaSource> =
        withContext(Dispatchers.IO) {
            val c = core ?: return@withContext emptyList()
            json.decodeFromString(c.getLinkedSourcesJson(pluginId, nativeId))
        }

    suspend fun setLinkedSources(
        pluginId: String,
        nativeId: String,
        sources: List<LinkedMediaSource>,
    ): List<LinkedMediaSource> = withContext(Dispatchers.IO) {
        json.decodeFromString(
            requireCore().setLinkedSourcesJson(pluginId, nativeId, json.encodeToString(sources)),
        )
    }

    suspend fun getVirtualMetadataDetail(
        canonicalId: String,
        titleHint: String? = null,
        mediaTypeHint: String? = null,
        preferredLang: String? = _locale.value,
    ): MediaDetail = withContext(Dispatchers.IO) {
        json.decodeFromString(
            requireCore().getVirtualMetadataDetailJson(canonicalId, titleHint, mediaTypeHint, preferredLang),
        )
    }

    suspend fun startStreamsWithLinked(
        pluginId: String,
        nativeId: String,
        episodeId: String,
        season: Int,
        episode: Int,
        absoluteEpisode: Int? = null,
        isMovie: Boolean = false,
        externalIds: ExternalIds? = null,
    ): String = withContext(Dispatchers.IO) {
        val extJson = externalIds?.let { json.encodeToString(it) }
        requireCore().startStreamsWithLinked(
            pluginId,
            nativeId,
            episodeId,
            season.toUInt(),
            episode.toUInt(),
            absoluteEpisode?.toUInt(),
            isMovie,
            extJson,
        )
    }

    fun cancelStreams(requestId: String) {
        scope.launch(Dispatchers.IO) {
            runCatching { core?.cancelStreams(requestId) }
        }
    }

    suspend fun getStreamsWithExternalIds(
        pluginId: String,
        nativeId: String,
        episodeId: String,
        season: Int,
        episode: Int,
        absoluteEpisode: Int? = null,
        isMovie: Boolean = false,
        externalIds: ExternalIds? = null,
    ): StreamResult = withContext(Dispatchers.IO) {
        val extJson = externalIds?.let { json.encodeToString(it) }
        json.decodeFromString(
            requireCore().getStreamsWithExternalIdsJson(
                pluginId,
                nativeId,
                episodeId,
                season.toUInt(),
                episode.toUInt(),
                absoluteEpisode?.toUInt(),
                isMovie,
                extJson,
            ),
        )
    }

    suspend fun getDebridOverview(): DebridOverview = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().getDebridOverviewJson())
    }

    suspend fun setDebridPreferences(prefs: DebridPreferences): DebridPreferences = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().setDebridPreferencesJson(json.encodeToString(prefs)))
    }

    suspend fun saveDebridApiKey(provider: String, apiKey: String) = withContext(Dispatchers.IO) {
        requireCore().saveDebridApiKey(provider, apiKey)
    }

    suspend fun removeDebridCredentials(provider: String) = withContext(Dispatchers.IO) {
        requireCore().removeDebridCredentials(provider)
    }

    suspend fun startRealDebridDeviceAuth(): RealDebridDeviceAuthStart = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().startRealDebridDeviceAuthJson())
    }

    suspend fun pollRealDebridDeviceAuth(deviceCode: String): RealDebridDeviceAuthPoll = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().pollRealDebridDeviceAuthJson(deviceCode))
    }

    suspend fun probeTorrentCache(candidates: List<StreamCandidate>): List<StreamCandidate> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().probeTorrentCacheJson(json.encodeToString(candidates)))
    }

    suspend fun resolveTorrentCandidate(request: ResolveDebridRequest): DebridResolution = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().resolveTorrentCandidateJson(json.encodeToString(request)))
    }

    suspend fun listDebridCloud(): List<DebridCloudItem> = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().listDebridCloudJson())
    }

    suspend fun deleteDebridCloud(target: String, torrentId: String) = withContext(Dispatchers.IO) {
        requireCore().deleteDebridCloud(target, torrentId)
    }

    suspend fun stopActiveTorrentSessions() = withContext(Dispatchers.IO) {
        runCatching { core?.stopActiveTorrentSessions() }
    }

    suspend fun unrestrictDebridCloudLink(target: String, link: String): ResolvedHttpLink = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().unrestrictDebridCloudLinkJson(target, link))
    }

    suspend fun setStreamAddonAutoEnabled(pluginId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setStreamAddonAutoEnabled(pluginId, enabled)
    }

    suspend fun getPlaybackStats(): PlaybackStats = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext PlaybackStats()
        json.decodeFromString(c.getPlaybackStatsJson())
    }

    suspend fun updateUiPreferences(transform: (UiPreferences) -> UiPreferences) = withContext(NonCancellable + Dispatchers.IO) {
        uiPrefsMutex.withLock {
            val c = core
            val base = if (!uiPrefsLoaded && c != null) {
                runCatching { json.decodeFromString<UiPreferences>(c.getUiPreferencesJson()) }
                    .getOrNull()
                    ?.also {
                        _uiPreferences.value = it
                        uiPrefsLoaded = true
                    } ?: _uiPreferences.value
            } else {
                _uiPreferences.value
            }
            saveUiPreferencesLocked(transform(base))
        }
    }

    suspend fun saveUiPreferences(prefs: UiPreferences) = withContext(NonCancellable + Dispatchers.IO) {
        uiPrefsMutex.withLock {
            saveUiPreferencesLocked(prefs)
        }
    }

    private fun saveUiPreferencesLocked(prefs: UiPreferences) {
        val normalizedAspect = when (prefs.cards.aspectRatio) {
            "portrait_3x4" -> "portrait_3x4"
            "portrait_4x5" -> "portrait_4x5"
            "square" -> "square"
            "classic_4x3" -> "classic_4x3"
            "wide16x9", "wide_16x9" -> "wide_16x9"
            "cinema_21x9" -> "cinema_21x9"
            else -> "poster_2x3"
        }
        val normalizedScale = prefs.cards.scalePercent.coerceIn(70, 150)
        val cleanPrefs = prefs.copy(
            cards = prefs.cards.copy(
                aspectRatio = normalizedAspect,
                scalePercent = normalizedScale,
            ),
        )
        val encoded = json.encodeToString(cleanPrefs)
        val now = System.currentTimeMillis()
        _uiPreferences.value = cleanPrefs
        uiPrefsLoaded = true
        prefsStore.edit()
            .putString("ui_preferences_json", encoded)
            .putLong("ui_preferences_updated_at", now)
            .putBoolean("ui_preferences_dirty", true)
            .commit()
        runCatching {
            val c = requireCore()
            c.setUiPreferencesJson(encoded)
            c.setAppSettingJson("app_setting:ui_preferences_updated_at", json.encodeToString(now))
            prefsStore.edit().putBoolean("ui_preferences_dirty", false).apply()
        }.onFailure { err ->
            android.util.Log.w("VesselRepository", "SQLite setUiPreferencesJson failed (kept in SharedPreferences): ${err.message}")
        }
    }

    suspend fun resetUiPreferences() {
        saveUiPreferences(UiPreferences())
        updateStudioState { st ->
            st.copy(
                profiles = st.profiles.map { p ->
                    p.copy(mobileBlueprint = p.mobileBlueprint.copy(topBar = TopBarConfig(enabled = false)))
                },
            )
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        _autoCheckUpdates.value = enabled
        prefsStore.edit().putBoolean("auto_check_updates", enabled).apply()
        syncAppSettingToSqliteAsync("app_setting:auto_check_updates", json.encodeToString(enabled))
    }

    fun skipUpdateVersion(version: String) {
        _skippedUpdateVersion.value = version
        prefsStore.edit().putString("skipped_update_version", version).apply()
        syncAppSettingToSqliteAsync("app_setting:skipped_update_version", json.encodeToString(version))
        _showUpdateDialog.value = false
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun openUpdateDialog() {
        if (_updateInfo.value?.updateAvailable == true) {
            _showUpdateDialog.value = true
        }
    }

    suspend fun checkForAppUpdates(silent: Boolean = false): AppUpdateInfo? = withContext(Dispatchers.IO) {
        if (_checkingUpdate.value) return@withContext _updateInfo.value
        _checkingUpdate.value = true
        _updateError.value = null
        try {
            val conn = (URL("https://api.github.com/repos/falsisdev/vessel/releases?per_page=30")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "Vessel-Android/${BuildConfig.VERSION_NAME}")
            }
            val bodyText = try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errText = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IllegalStateException("[VesselNetworkError]: GitHub releases returned HTTP $code ${errText.take(120)}")
                }
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val arr = json.parseToJsonElement(bodyText).jsonArray
            val releases = arr.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
                .filter { (it["draft"]?.jsonPrimitive?.booleanOrNull ?: false).not() }
            val stable = releases.filter { (it["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false).not() }
            val pool = stable.ifEmpty { releases }
            val chosen = pool.maxWithOrNull { a, b ->
                val va = (a["tag_name"]?.jsonPrimitive?.content ?: "0.0.0").trimStart('v', 'V')
                val vb = (b["tag_name"]?.jsonPrimitive?.content ?: "0.0.0").trimStart('v', 'V')
                compareSemver(va, vb)
            } ?: throw IllegalStateException("[VesselNetworkError]: No GitHub releases found for falsisdev/vessel")

            val tagName = chosen["tag_name"]?.jsonPrimitive?.content ?: "v0.0.0"
            val latestVer = tagName.trimStart('v', 'V').ifBlank { "0.0.0" }
            val currentVer = BuildConfig.VERSION_NAME

            val assets = chosen["assets"]?.jsonArray?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }.orEmpty()
            val apkAsset = pickBestApkAsset(assets)
            val chosenAssetName = apkAsset?.get("name")?.jsonPrimitive?.content?.lowercase().orEmpty()
            val tvMigrationAvailable = isAndroidTvDevice() &&
                isTvApkAssetName(chosenAssetName) &&
                compareSemver(latestVer, currentVer) >= 0
            val updateAvailable = compareSemver(latestVer, currentVer) > 0 || tvMigrationAvailable

            val info = AppUpdateInfo(
                currentVersion = currentVer,
                latestVersion = latestVer,
                tagName = tagName,
                updateAvailable = updateAvailable,
                releaseName = chosen["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "Vessel $tagName",
                releaseNotes = chosen["body"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "No release notes provided.",
                publishedAt = chosen["published_at"]?.jsonPrimitive?.content,
                htmlUrl = chosen["html_url"]?.jsonPrimitive?.content ?: "https://github.com/falsisdev/vessel/releases",
                assetName = apkAsset?.get("name")?.jsonPrimitive?.content,
                assetSizeBytes = apkAsset?.get("size")?.jsonPrimitive?.longOrNull,
                downloadUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content,
            )
            _updateInfo.value = info
            if (updateAvailable && (!silent || _skippedUpdateVersion.value != info.latestVersion)) {
                _showUpdateDialog.value = true
            } else if (!silent && !updateAvailable) {
                notify("${VesselI18n.tr("settings.up_to_date")} (v$currentVer)")
            }
            info
        } catch (err: Throwable) {
            val msg = err.message ?: "[VesselNetworkError]: Failed to check updates"
            _updateError.value = msg
            if (!silent) notify(msg)
            null
        } finally {
            _checkingUpdate.value = false
        }
    }

    suspend fun downloadAndInstallUpdate(info: AppUpdateInfo) = withContext(Dispatchers.IO) {
        val urlStr = info.downloadUrl ?: return@withContext
        if (_downloadingUpdate.value) return@withContext

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
            notify(VesselI18n.tr("settings.install_permission_needed"))
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${appContext.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                appContext.startActivity(permIntent)
            }.onFailure { err ->
                notifyError(err, "Failed to open install permission settings")
            }
            return@withContext
        }

        val parsed = Uri.parse(urlStr)
        val host = parsed.host?.lowercase().orEmpty()
        val trustedHost = parsed.scheme.equals("https", ignoreCase = true) &&
            (host == "github.com" || host.endsWith(".github.com") || host.endsWith(".githubusercontent.com"))
        if (!trustedHost) {
            val errMsg = "[VesselNetworkError]: Refusing update download from untrusted host $host"
            _updateError.value = errMsg
            notify(errMsg)
            return@withContext
        }

        _downloadingUpdate.value = true
        _updateDownloadPercent.value = 0
        _updateError.value = null
        try {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            val safeName = (info.assetName ?: "vessel_${info.latestVersion}_android.apk")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            val destFile = File(updatesDir, safeName)
            val tempFile = File(updatesDir, "$safeName.part")

            if (!(destFile.isFile && info.assetSizeBytes != null && destFile.length() == info.assetSizeBytes)) {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "Vessel-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IllegalStateException("[VesselNetworkError]: APK download failed with HTTP $code")
                    }
                    val total = info.assetSizeBytes ?: conn.contentLengthLong.takeIf { it > 0L }
                    var downloaded = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                downloaded += read
                                _updateDownloadPercent.value = if (total != null && total > 0L) {
                                    ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                } else null
                            }
                            output.flush()
                            runCatching { output.fd.sync() }
                        }
                    }
                    if (destFile.exists()) destFile.delete()
                    if (!tempFile.renameTo(destFile)) {
                        tempFile.copyTo(destFile, overwrite = true)
                        tempFile.delete()
                    }
                } finally {
                    conn.disconnect()
                    if (tempFile.exists()) tempFile.delete()
                }
            } else {
                _updateDownloadPercent.value = 100
            }

            installApkFile(destFile)
        } catch (err: Throwable) {
            val msg = err.message ?: "[VesselNetworkError]: Failed to download update APK"
            _updateError.value = msg
            notify(msg)
        } finally {
            _downloadingUpdate.value = false
        }
    }

    private fun installApkFile(apkFile: File) {
        val installedViaSession = runCatching {
            val installer = appContext.packageManager.packageInstaller
            val params = android.content.pm.PackageInstaller.SessionParams(
                android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            ).apply {
                setAppPackageName(appContext.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("vessel_update.apk", 0L, apkFile.length()).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                        }
                        session.fsync(output)
                    }
                }
                val callbackIntent = Intent(appContext, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_RESULT
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE
                } else {
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = android.app.PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    callbackIntent,
                    flags,
                )
                session.commit(pendingIntent.intentSender)
            }
            true
        }.getOrDefault(false)

        if (!installedViaSession) {
            val apkUri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                appContext.startActivity(installIntent)
            }.onFailure { err ->
                notifyError(err, "Failed to launch APK installer")
            }
        }
    }

    private fun isAndroidTvDevice(): Boolean {
        val pm = appContext.packageManager
        val uiMode = appContext.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK
        return pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) ||
            uiMode == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    }

    private fun isTvApkAssetName(lowerName: String): Boolean {
        return lowerName.contains("_android_tv_") ||
            lowerName.contains("-android-tv-") ||
            lowerName.contains("_tv_") ||
            lowerName.contains("-tv-") ||
            lowerName.endsWith("_tv.apk") ||
            lowerName.endsWith("-tv.apk")
    }

    private fun pickBestApkAsset(assets: List<JsonObject>): JsonObject? {
        val allApks = assets.filter {
            val name = it["name"]?.jsonPrimitive?.content?.lowercase().orEmpty()
            name.endsWith(".apk") && !name.contains("debug")
        }
        if (allApks.isEmpty()) return null

        val isTv = isAndroidTvDevice()
        val tvApks = allApks.filter { isTvApkAssetName(it["name"]?.jsonPrimitive?.content?.lowercase().orEmpty()) }
        val nonTvApks = allApks.filterNot { isTvApkAssetName(it["name"]?.jsonPrimitive?.content?.lowercase().orEmpty()) }

        // Bridge logic: Android TV prefers dedicated TV APKs (falling back to legacy unified APK if none published yet);
        // phones/tablets strictly avoid TV-only APKs.
        val apks = if (isTv) {
            tvApks.ifEmpty { nonTvApks }
        } else {
            nonTvApks.ifEmpty { allApks }
        }

        val supportedAbis = Build.SUPPORTED_ABIS.map { it.lowercase() }
        val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

        var bestAsset: JsonObject? = null
        var bestScore = Int.MIN_VALUE

        for (asset in apks) {
            val n = asset["name"]?.jsonPrimitive?.content?.lowercase().orEmpty()
            val assetAbis = knownAbis.filter { abi ->
                if (abi == "x86") {
                    n.contains("x86") && !n.contains("x86_64")
                } else {
                    n.contains(abi)
                }
            }
            val score = if (assetAbis.isNotEmpty()) {
                // Strictly require the APK's ABI to be supported by this device.
                val bestAbiIndex = assetAbis
                    .map { supportedAbis.indexOf(it) }
                    .filter { it >= 0 }
                    .minOrNull() ?: continue
                1000 - bestAbiIndex * 100
            } else if (n.contains("universal")) {
                100
            } else {
                // Unknown ABI APK (legacy/generic): only use if neither exact ABI nor universal exists.
                20
            }
            if (score > bestScore) {
                bestScore = score
                bestAsset = asset
            }
        }
        return bestAsset
    }

    private fun compareSemver(a: String, b: String): Int {
        fun parse(raw: String): Pair<List<Int>, String?> {
            val trimmed = raw.trim().trimStart('v', 'V').substringBefore('+')
            val parts = trimmed.split('-', limit = 2)
            val nums = parts[0].split('.').map { it.toIntOrNull() ?: 0 }
            val pre = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
            return listOf(
                nums.getOrElse(0) { 0 },
                nums.getOrElse(1) { 0 },
                nums.getOrElse(2) { 0 },
            ) to pre
        }
        val (na, pa) = parse(a)
        val (nb, pb) = parse(b)
        for (i in 0..2) {
            val c = na[i].compareTo(nb[i])
            if (c != 0) return c
        }
        return when {
            pa == null && pb == null -> 0
            pa == null -> 1
            pb == null -> -1
            else -> pa.compareTo(pb)
        }
    }

    suspend fun exportBackupJson(includeSecrets: Boolean): String = withContext(Dispatchers.IO) {
        requireCore().exportBackupJson(includeSecrets)
    }

    suspend fun importBackupJson(rawJson: String, overwrite: Boolean) = withContext(Dispatchers.IO) {
        requireCore().importBackupJson(rawJson, if (overwrite) "reset_and_import" else "smart_merge")
        refreshCoreState(forceFromSql = true)
    }

    suspend fun saveOAuthClientConfig(
        provider: String,
        clientId: String,
        clientSecret: String? = null,
    ) = withContext(Dispatchers.IO) {
        requireCore().saveOauthClientConfig(provider, clientId, clientSecret)
    }

    suspend fun startOAuthBrowserFlow(
        provider: String,
        flow: String = "app_link_pkce",
        redirectUri: String = "vessel://oauth/$provider",
    ): OAuthStartResult = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().startOauthBrowserFlowJson(provider, flow, redirectUri))
    }

    suspend fun completeOAuthCallbackUri(callbackUri: String): Boolean = withContext(Dispatchers.IO) {
        requireCore().completeOauthCallbackUri(callbackUri).isNotBlank()
    }

    suspend fun startOAuthDeviceCode(provider: String): OAuthDevicePrompt = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().startOauthDeviceCodeJson(provider))
    }

    suspend fun pollOAuthDeviceCode(provider: String, deviceCode: String): Boolean = withContext(Dispatchers.IO) {
        requireCore().pollOauthDeviceCode(provider, deviceCode)
    }

    suspend fun listTrackerAccounts(): List<TrackerAccountStatus> = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext emptyList()
        json.decodeFromString(c.listTrackerAccountsJson())
    }

    suspend fun setTrackerPreferences(
        provider: String,
        autoScrobble: Boolean,
        syncLibrary: Boolean,
    ) = withContext(Dispatchers.IO) {
        requireCore().setTrackerPreferences(provider, autoScrobble, syncLibrary)
    }

    suspend fun disconnectTracker(provider: String) = withContext(Dispatchers.IO) {
        requireCore().disconnectTracker(provider)
    }

    suspend fun flushTrackerQueue(): Int = withContext(Dispatchers.IO) {
        requireCore().flushTrackerQueue().toInt()
    }

    suspend fun importFromTracker(provider: String): Int = withContext(Dispatchers.IO) {
        val raw = requireCore().importFromTrackerJson(provider)
        val obj = json.parseToJsonElement(raw).jsonObject
        obj["imported"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
    }

    suspend fun getCloudSyncStatus(): CloudSyncStatus = withContext(Dispatchers.IO) {
        val c = core ?: return@withContext CloudSyncStatus()
        json.decodeFromString(c.getCloudSyncStatusJson())
    }

    suspend fun setCloudSyncAuto(enabled: Boolean) = withContext(Dispatchers.IO) {
        requireCore().setCloudSyncAuto(enabled)
    }

    suspend fun syncGoogleDriveNow(): CloudSyncResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<CloudSyncResult>(requireCore().syncGoogleDriveNowJson())
        refreshCoreState(forceFromSql = true)
        res
    }

    suspend fun disconnectGoogleDrive() = withContext(Dispatchers.IO) {
        requireCore().disconnectGoogleDrive()
    }

    suspend fun vesselCloudCreateKey(): CloudSyncResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<CloudSyncResult>(requireCore().vesselCloudCreateKeyJson())
        refreshCoreState()
        res
    }

    suspend fun vesselCloudGetRecoveryKey(): String = withContext(Dispatchers.IO) {
        requireCore().vesselCloudGetRecoveryKey()
    }

    suspend fun vesselCloudConnectKey(recoveryKey: String): CloudSyncResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<CloudSyncResult>(requireCore().vesselCloudConnectKeyJson(recoveryKey))
        refreshCoreState(forceFromSql = true)
        res
    }

    suspend fun vesselCloudStartPairing(): VesselCloudPairingPrompt = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().vesselCloudStartPairingJson())
    }

    suspend fun vesselCloudPollPairing(pin: String): CloudSyncResult? = withContext(Dispatchers.IO) {
        val raw = requireCore().vesselCloudPollPairingJson(pin) ?: return@withContext null
        val res = json.decodeFromString<CloudSyncResult>(raw)
        refreshCoreState()
        res
    }

    suspend fun vesselCloudApprovePairing(pin: String) = withContext(Dispatchers.IO) {
        requireCore().vesselCloudApprovePairing(pin)
    }

    suspend fun vesselCloudSyncNow(): CloudSyncResult = withContext(Dispatchers.IO) {
        val res = json.decodeFromString<CloudSyncResult>(requireCore().vesselCloudSyncNowJson())
        refreshCoreState(forceFromSql = true)
        res
    }

    suspend fun vesselCloudDisconnect() = withContext(Dispatchers.IO) {
        requireCore().vesselCloudDisconnect()
    }

    suspend fun updateStudioState(transform: (StudioState) -> StudioState): StudioState = withContext(NonCancellable + Dispatchers.IO) {
        studioStateMutex.withLock {
            saveStudioStateLocked(transform(_studioState.value))
        }
    }

    suspend fun saveStudioState(next: StudioState): StudioState = withContext(NonCancellable + Dispatchers.IO) {
        studioStateMutex.withLock {
            saveStudioStateLocked(next)
        }
    }

    private fun saveStudioStateLocked(next: StudioState): StudioState {
        val encoded = json.encodeToString(next)
        val now = System.currentTimeMillis()
        _studioState.value = next
        studioStateLoaded = true
        prefsStore.edit()
            .putString("studio_state_json", encoded)
            .putLong("studio_state_updated_at", now)
            .putBoolean("studio_state_dirty", true)
            .commit()
        return runCatching {
            val c = requireCore()
            val saved = json.decodeFromString<StudioState>(
                c.saveStudioStateJson(encoded),
            )
            c.setAppSettingJson("app_setting:studio_state_updated_at", json.encodeToString(now))
            _studioState.value = saved
            prefsStore.edit()
                .putString("studio_state_json", json.encodeToString(saved))
                .putLong("studio_state_updated_at", now)
                .putBoolean("studio_state_dirty", false)
                .apply()
            saved
        }.getOrElse { err ->
            android.util.Log.w("VesselRepository", "SQLite saveStudioStateJson failed (kept in SharedPreferences): ${err.message}")
            next
        }
    }

    suspend fun activateWorkspaceProfile(profileId: String): StudioState = withContext(Dispatchers.IO) {
        val saved = json.decodeFromString<StudioState>(
            requireCore().activateWorkspaceProfileJson(profileId),
        )
        _studioState.value = saved
        val prof = saved.profiles.firstOrNull { it.id == saved.activeProfileId }
        if (prof != null) {
            if (prof.themeId.isNotBlank()) {
                withContext(Dispatchers.Main) {
                    selectTheme(prof.themeId)
                }
            }
            val mappedMobileLayout = if (prof.mobileBlueprint.toolbar.layout == "floating_bottom") "floating_bottom" else "standard"
            val mappedTvLayout = when (prof.tvBlueprint.toolbar.layout) {
                "expanded_sidebar", "pinned_sidebar", "top_navbar", "collapsed_rail" -> prof.tvBlueprint.toolbar.layout
                else -> _uiPreferences.value.shell.tvNavLayout
            }
            val curShell = _uiPreferences.value.shell
            if (curShell.mobileNavLayout != mappedMobileLayout || curShell.tvNavLayout != mappedTvLayout) {
                runCatching {
                    saveUiPreferences(
                        _uiPreferences.value.copy(
                            shell = curShell.copy(
                                mobileNavLayout = mappedMobileLayout,
                                tvNavLayout = mappedTvLayout,
                            ),
                        ),
                    )
                }
            }
        }
        saved
    }

    suspend fun deleteStudioWidget(isTv: Boolean, instanceId: String) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val remaining = bp.widgets.filterNot { it.instanceId == instanceId }
                    .mapIndexed { i, w -> w.copy(order = i) }
                val nextBp = bp.copy(widgets = remaining)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun updateStudioWidgetConfig(isTv: Boolean, instanceId: String, config: JsonElement) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val nextWidgets = bp.widgets.map { w ->
                    if (w.instanceId == instanceId) w.copy(config = config) else w
                }
                val nextBp = bp.copy(widgets = nextWidgets)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun updateTopBarConfig(isTv: Boolean, topBar: TopBarConfig) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val nextBp = bp.copy(topBar = topBar)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun updateToolbarConfig(isTv: Boolean, toolbar: ToolbarAppearanceConfig) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val nextBp = bp.copy(toolbar = toolbar)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
        if (!isTv) {
            val mapped = if (toolbar.layout == "floating_bottom") "floating_bottom" else "standard"
            val curShell = _uiPreferences.value.shell
            if (curShell.mobileNavLayout != mapped) {
                runCatching { saveUiPreferences(_uiPreferences.value.copy(shell = curShell.copy(mobileNavLayout = mapped))) }
            }
        }
    }

    suspend fun updateActiveProfileAppearance(appearance: AppearanceTokens) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof else prof.copy(appearance = appearance)
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun saveAutomationRules(rules: List<AutomationRule>): List<AutomationRule> = withContext(NonCancellable + Dispatchers.IO) {
        automationRulesMutex.withLock {
            val now = System.currentTimeMillis()
            val encoded = json.encodeToString(rules)
            _automationRules.value = rules
            prefsStore.edit()
                .putString("automation_rules_json", encoded)
                .putLong("automation_rules_updated_at", now)
                .commit()
            runCatching {
                val c = requireCore()
                c.setAppSettingJson("studio_automation_rules", encoded)
                c.setAppSettingJson("app_setting:studio_automation_rules_updated_at", json.encodeToString(now))
            }.onFailure { err ->
                android.util.Log.w("VesselRepository", "SQLite saveAutomationRules failed (kept in SharedPreferences): ${err.message}")
            }
            rules
        }
    }

    fun pluginDisplayName(pluginId: String): String {
        return _plugins.value.firstOrNull { it.manifest.id == pluginId }?.manifest?.name
            ?.takeIf { it.isNotBlank() }
            ?: pluginId
    }

    suspend fun savePlayerProfiles(profiles: List<PlayerProfile>): List<PlayerProfile> = withContext(NonCancellable + Dispatchers.IO) {
        playerProfilesMutex.withLock {
            val now = System.currentTimeMillis()
            val encoded = json.encodeToString(profiles)
            _playerProfiles.value = profiles
            prefsStore.edit()
                .putString("player_profiles_json", encoded)
                .putLong("player_profiles_updated_at", now)
                .commit()
            runCatching {
                val c = requireCore()
                c.setAppSettingJson("studio_player_profiles", encoded)
                c.setAppSettingJson("app_setting:studio_player_profiles_updated_at", json.encodeToString(now))
            }.onFailure { err ->
                android.util.Log.w("VesselRepository", "SQLite savePlayerProfiles failed (kept in SharedPreferences): ${err.message}")
            }
            profiles
        }
    }

    fun resolveMatchingPlayerProfile(ctx: AutomationEvalContext): PlayerProfile? {
        for (prof in _playerProfiles.value) {
            if (!prof.enabled) continue
            if (prof.conditions.isEmpty()) return prof
            val results = prof.conditions.mapNotNull { it as? JsonObject }.map { checkAutomationCondition(it, ctx) }
            val passed = if (prof.conditionLogic == "any") results.any { it } else results.all { it }
            if (passed) return prof
        }
        return null
    }

    fun applySessionPlayerProfile(profile: PlayerProfile?) {
        _activePlayerSessionProfile.value = profile
        _sessionPlayerOverrides.value = profile?.settings
    }

    fun clearPlayerSessionOverrides() {
        _activePlayerSessionProfile.value = null
        _sessionPlayerOverrides.value = null
    }

    private fun mergeSessionOverrides(patch: (PlayerProfileSettings) -> PlayerProfileSettings) {
        val current = _sessionPlayerOverrides.value ?: PlayerProfileSettings()
        _sessionPlayerOverrides.value = patch(current)
    }

    private fun checkAutomationCondition(cond: JsonObject, ctx: AutomationEvalContext = AutomationEvalContext()): Boolean {
        return when (cond["type"]?.jsonPrimitive?.content) {
            "media_type_is" -> {
                val expected = (cond["mediaType"] ?: cond["media_type"])?.jsonPrimitive?.content?.lowercase() ?: return true
                if (expected == "anime") {
                    ctx.isAnime || ctx.mediaType.equals("anime", ignoreCase = true)
                } else {
                    ctx.mediaType.equals(expected, ignoreCase = true)
                }
            }
            "plugin_is" -> {
                val expected = (cond["pluginId"] ?: cond["plugin_id"])?.jsonPrimitive?.content ?: return true
                ctx.pluginId.equals(expected, ignoreCase = true)
            }
            "subtitles_enabled" -> {
                val expected = cond["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                val actual = ctx.subtitlesEnabled ?: true
                actual == expected
            }
            "content_language" -> {
                val expected = cond["language"]?.jsonPrimitive?.content?.lowercase() ?: return true
                val actual = ctx.contentLanguage?.lowercase() ?: return false
                actual == expected || actual.startsWith("$expected-") || actual.startsWith("${expected}_")
            }
            "audio_language" -> {
                val expected = cond["language"]?.jsonPrimitive?.content?.lowercase() ?: return true
                val actual = ctx.audioLanguage?.lowercase() ?: return false
                actual == expected || actual.startsWith("$expected-") || actual.startsWith("${expected}_")
            }
            "subtitle_language" -> {
                val expected = cond["language"]?.jsonPrimitive?.content?.lowercase() ?: return true
                val actual = ctx.subtitleLanguage?.lowercase() ?: return false
                actual == expected || actual.startsWith("$expected-") || actual.startsWith("${expected}_")
            }
            "time_range" -> {
                val startH = (cond["startHour"] ?: cond["start_hour"])?.jsonPrimitive?.content?.toIntOrNull() ?: 22
                val endH = (cond["endHour"] ?: cond["end_hour"])?.jsonPrimitive?.content?.toIntOrNull() ?: 7
                val cal = java.util.Calendar.getInstance()
                val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
                if (startH <= endH) {
                    hour in startH until endH
                } else {
                    hour >= startH || hour < endH
                }
            }
            "network_type" -> {
                val expected = cond["network"]?.jsonPrimitive?.content ?: "wifi"
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                when (expected) {
                    "wifi" -> caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
                    "cellular" -> caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true
                    else -> true
                }
            }
            "device_mode" -> {
                val expected = cond["mode"]?.jsonPrimitive?.content ?: "phone"
                val uiMode = appContext.getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
                val isTv = uiMode?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                val sw = appContext.resources.configuration.smallestScreenWidthDp
                val actual = when {
                    isTv -> "tv"
                    sw >= 600 -> "tablet"
                    else -> "phone"
                }
                actual == expected
            }
            "is_charging" -> {
                val expected = cond["charging"]?.jsonPrimitive?.booleanOrNull ?: true
                val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
                val charging = bm?.isCharging ?: false
                charging == expected
            }
            "battery_below" -> {
                val threshold = cond["percent"]?.jsonPrimitive?.content?.toIntOrNull() ?: 20
                val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
                val level = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                level in 0..threshold
            }
            "orientation" -> {
                val expected = cond["mode"]?.jsonPrimitive?.content ?: "landscape"
                val orient = appContext.resources.configuration.orientation
                val actual = if (orient == android.content.res.Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
                actual == expected
            }
            else -> true
        }
    }

    private suspend fun executeAutomationActions(actions: List<JsonElement>) {
        for (actEl in actions) {
            val act = actEl as? JsonObject ?: continue
            when (act["type"]?.jsonPrimitive?.content) {
                "switch_workspace_profile" -> {
                    val pid = (act["profileId"] ?: act["profile_id"])?.jsonPrimitive?.content
                    if (!pid.isNullOrBlank() && pid != _studioState.value.activeProfileId) {
                        runCatching { activateWorkspaceProfile(pid) }
                    }
                }
                "apply_theme" -> {
                    val tid = (act["themeId"] ?: act["theme_id"])?.jsonPrimitive?.content
                    if (!tid.isNullOrBlank() && tid != _activeTheme.value.id) {
                        withContext(Dispatchers.Main) { selectTheme(tid) }
                    }
                }
                "set_brightness" -> {
                    val pct = act["percent"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(-100, 100) ?: 50
                    mergeSessionOverrides { it.copy(brightnessPercent = pct, useDeviceBrightness = false) }
                }
                "set_device_brightness" -> {
                    val enabled = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    mergeSessionOverrides { it.copy(useDeviceBrightness = enabled) }
                    updateUiPreferences { cur ->
                        cur.copy(playback = cur.playback.copy(useDeviceBrightness = enabled))
                    }
                }
                "set_volume" -> {
                    val pct = act["percent"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(0, 100) ?: 70
                    mergeSessionOverrides { it.copy(volumePercent = pct) }
                    runCatching {
                        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                        if (am != null) {
                            val maxVol = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                            val target = ((pct / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                            am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, target, 0)
                        }
                    }
                }
                "set_playback_speed" -> {
                    val spd = act["speed"]?.jsonPrimitive?.content?.toFloatOrNull()?.coerceIn(0.25f, 3.0f) ?: 1.0f
                    mergeSessionOverrides { it.copy(playbackSpeed = spd) }
                }
                "set_aspect_mode" -> {
                    val mode = act["mode"]?.jsonPrimitive?.content ?: "fit"
                    mergeSessionOverrides { it.copy(aspectMode = mode) }
                }
                "set_subtitles_enabled" -> {
                    val enabled = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    mergeSessionOverrides { it.copy(subtitlesEnabled = enabled) }
                }
                "set_subtitle_size" -> {
                    val px = (act["fontSizePx"] ?: act["font_size_px"])?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(16, 52) ?: 32
                    val bold = act["bold"]?.jsonPrimitive?.booleanOrNull
                    mergeSessionOverrides { it.copy(subtitleFontSizePx = px, subtitleBold = bold ?: it.subtitleBold) }
                    updateUiPreferences { cur ->
                        cur.copy(
                            subtitles = cur.subtitles.copy(
                                fontSizePx = px,
                                bold = bold ?: cur.subtitles.bold,
                            ),
                        )
                    }
                }
                "set_subtitle_language" -> {
                    val lang = act["language"]?.jsonPrimitive?.content ?: "tr"
                    mergeSessionOverrides { it.copy(preferredSubtitleLanguage = lang) }
                }
                "set_subtitle_source" -> {
                    val src = act["source"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "OpenSubtitles"
                    mergeSessionOverrides { it.copy(preferredSubtitleSource = src) }
                }
                "set_audio_language" -> {
                    val lang = act["language"]?.jsonPrimitive?.content ?: "orig"
                    mergeSessionOverrides { it.copy(preferredAudioLanguage = lang) }
                }
                "set_play_behavior" -> {
                    val behavior = act["behavior"]?.jsonPrimitive?.content ?: "always_ask_source"
                    updateUiPreferences { cur ->
                        cur.copy(playback = cur.playback.copy(clickBehavior = behavior))
                    }
                }
                "set_always_proxy" -> {
                    val enabled = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: false
                    mergeSessionOverrides { it.copy(alwaysProxy = enabled) }
                    runCatching { setAlwaysProxy(enabled) }
                }
                "set_auto_play_next" -> {
                    val enabled = act["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    mergeSessionOverrides { it.copy(autoPlayNext = enabled) }
                }
                "apply_player_profile" -> {
                    val pid = (act["profileId"] ?: act["profile_id"])?.jsonPrimitive?.content
                    val found = _playerProfiles.value.firstOrNull { it.id == pid }
                    if (found != null) {
                        applySessionPlayerProfile(found)
                    }
                }
                "clear_cache" -> {
                    runCatching { clearRuntimeCaches() }
                }
                "check_new_episodes" -> {
                    runCatching {
                        val alerts = checkNewEpisodes()
                        if (alerts.isNotEmpty()) {
                            notify("${alerts.size} ${VesselI18n.tr("notifications.channel_name", "New Episodes")}")
                        }
                    }
                }
                "show_notification" -> {
                    val msg = act["message"]?.jsonPrimitive?.content ?: act["title"]?.jsonPrimitive?.content
                    if (!msg.isNullOrBlank()) notify(msg)
                }
            }
        }
    }

    suspend fun runAutomationRuleNow(rule: AutomationRule) {
        executeAutomationActions(rule.actions)
        notify(VesselI18n.trf("shortcuts.ran_rule", "name" to rule.name, fallback = "Ran: ${rule.name}"))
    }

    suspend fun evaluateStudioAutomations(
        triggerType: String,
        screen: String? = null,
        mediaType: String? = null,
        pluginId: String? = null,
        ctx: AutomationEvalContext = AutomationEvalContext(mediaType = mediaType, pluginId = pluginId),
    ) {
        val rules = _automationRules.value.filter { it.enabled }
        if (rules.isEmpty()) return
        for (rule in rules) {
            val trig = rule.trigger as? JsonObject ?: continue
            val tType = trig["type"]?.jsonPrimitive?.content ?: continue
            if (tType != triggerType) continue
            if (triggerType == "screen_enter") {
                val expectedScreen = trig["screen"]?.jsonPrimitive?.content
                if (!expectedScreen.isNullOrBlank() && expectedScreen != screen) continue
            }
            if (triggerType == "playback_start") {
                val expectedMt = trig["mediaType"]?.jsonPrimitive?.content
                val expectedPid = trig["pluginId"]?.jsonPrimitive?.content
                if (!expectedMt.isNullOrBlank()) {
                    val mtMatch = if (expectedMt.equals("anime", ignoreCase = true)) {
                        ctx.isAnime || (mediaType ?: ctx.mediaType).equals("anime", ignoreCase = true)
                    } else {
                        (mediaType ?: ctx.mediaType).equals(expectedMt, ignoreCase = true)
                    }
                    if (!mtMatch) continue
                }
                if (!expectedPid.isNullOrBlank() && expectedPid != (pluginId ?: ctx.pluginId)) continue
            }
            if (rule.conditions.isNotEmpty()) {
                val results = rule.conditions.mapNotNull { it as? JsonObject }.map { checkAutomationCondition(it, ctx) }
                val passed = if (rule.conditionLogic == "any") results.any { it } else results.all { it }
                if (!passed) continue
            }
            executeAutomationActions(rule.actions)
        }
    }

    suspend fun moveStudioWidget(isTv: Boolean, fromIdx: Int, toIdx: Int) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val list = bp.widgets.toMutableList()
                if (fromIdx in list.indices && toIdx in list.indices) {
                    val moved = list.removeAt(fromIdx)
                    list.add(toIdx, moved)
                    val reindexed = list.mapIndexed { i, w -> w.copy(order = i) }
                    val nextBp = bp.copy(widgets = reindexed)
                    if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
                } else prof
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun toggleStudioWidgetVisibility(isTv: Boolean, instanceId: String) {
        val cur = _studioState.value
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val nextWidgets = bp.widgets.map { w ->
                    if (w.instanceId == instanceId) w.copy(visible = !w.visible) else w
                }
                val nextBp = bp.copy(widgets = nextWidgets)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun addStudioWidget(isTv: Boolean, entry: WidgetCatalogEntry) {
        val cur = _studioState.value
        val placement = ScreenWidgetPlacement(
            instanceId = "w-${System.currentTimeMillis()}",
            widgetId = entry.widgetId,
            screen = entry.supportedScreens.firstOrNull() ?: "home",
            slot = "main",
            visible = true,
            colSpan = entry.defaultCols,
            heightMode = entry.defaultHeight,
            order = 999,
        )
        val updatedProfiles = cur.profiles.map { prof ->
            if (prof.id != cur.activeProfileId) prof
            else {
                val bp = if (isTv) prof.tvBlueprint else prof.mobileBlueprint
                val nextBp = bp.copy(widgets = bp.widgets + placement)
                if (isTv) prof.copy(tvBlueprint = nextBp) else prof.copy(mobileBlueprint = nextBp)
            }
        }
        saveStudioState(cur.copy(profiles = updatedProfiles))
    }

    suspend fun renderPluginUiModule(
        pluginId: String,
        moduleId: String,
        contextJson: String = "{}",
    ): UiDslDocument = withContext(Dispatchers.IO) {
        json.decodeFromString(requireCore().renderPluginUiModuleJson(pluginId, moduleId, contextJson))
    }

    suspend fun dispatchPluginUiAction(
        pluginId: String,
        moduleId: String,
        actionId: String,
        payloadJson: String = "{}",
    ): UiDslDocument? = withContext(Dispatchers.IO) {
        val raw = requireCore().dispatchPluginUiActionJson(pluginId, moduleId, actionId, payloadJson)
        runCatching { json.decodeFromString<UiDslDocument>(raw) }.getOrNull()
    }

    suspend fun saveUserTheme(spec: ThemeSpec): ThemeSpec = withContext(Dispatchers.IO) {
        val saved = json.decodeFromString<ThemeSpec>(
            requireCore().saveUserThemeJson(json.encodeToString(spec)),
        )
        refreshCoreState()
        withContext(Dispatchers.Main) {
            selectTheme(saved.id)
        }
        saved
    }

    suspend fun fetchCompanionTvBlueprint(hostOrUrl: String, pin: String): WorkspaceProfile =
        withContext(Dispatchers.IO) {
            val base = hostOrUrl.trim().trimEnd('/')
            val url = if (base.contains("pin=")) base else "$base?pin=${pin.trim()}"
            val imported = json.decodeFromString<WorkspaceProfile>(
                requireCore().fetchCompanionTvBlueprintJson(url),
            )
            val cur = _studioState.value
            val filtered = cur.profiles.filterNot { it.id == imported.id }
            saveStudioState(cur.copy(activeProfileId = imported.id, profiles = filtered + imported))
            imported
        }

    // -------------------------------------------------------------------------
    // New Episode Subscriptions & Alerts (shared SQLite key + SharedPreferences cache)
    // -------------------------------------------------------------------------
    private val _episodeSubscriptions = MutableStateFlow<List<EpisodeSubscription>>(emptyList())
    val episodeSubscriptions: StateFlow<List<EpisodeSubscription>> = _episodeSubscriptions.asStateFlow()

    suspend fun listEpisodeSubscriptions(): List<EpisodeSubscription> = withContext(Dispatchers.IO) {
        val fromSql = runCatching {
            core?.getAppSettingJson("episode_subscriptions_v1")
                ?.takeIf { it.isNotBlank() }
                ?.let { json.decodeFromString<List<EpisodeSubscription>>(it) }
        }.getOrNull()
        val fromPrefs = prefsStore.getString("episode_subscriptions_v1", null)
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<List<EpisodeSubscription>>(it) }.getOrNull() }
        val resolved = fromSql ?: fromPrefs ?: emptyList()
        _episodeSubscriptions.value = resolved
        resolved
    }

    suspend fun toggleEpisodeSubscription(sub: EpisodeSubscription): Boolean = withContext(NonCancellable + Dispatchers.IO) {
        val current = listEpisodeSubscriptions().toMutableList()
        val idx = current.indexOfFirst { it.key() == sub.key() }
        val subscribed = if (idx >= 0) {
            current.removeAt(idx)
            false
        } else {
            current.add(sub.copy(enabled = true, lastCheckedEpochMs = System.currentTimeMillis()))
            true
        }
        val encoded = json.encodeToString(current)
        _episodeSubscriptions.value = current
        prefsStore.edit().putString("episode_subscriptions_v1", encoded).commit()
        runCatching { core?.setAppSettingJson("episode_subscriptions_v1", encoded) }
        subscribed
    }

    suspend fun checkNewEpisodes(): List<NewEpisodeAlert> = withContext(Dispatchers.IO) {
        val list = listEpisodeSubscriptions().toMutableList()
        if (list.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val alerts = mutableListOf<NewEpisodeAlert>()
        var changed = false
        for (i in list.indices) {
            val sub = list[i]
            if (!sub.enabled || sub.pluginId.isBlank() || sub.nativeId.isBlank()) continue
            val detail = runCatching { getDetails(sub.pluginId, sub.nativeId) }.getOrNull() ?: continue
            val currentCount = detail.episodes.size
            val latestEp = detail.episodes.maxWithOrNull(compareBy<Episode>({ it.season }, { it.episode }))
            val latestSeason = latestEp?.season ?: sub.lastSeason
            val latestEpisode = latestEp?.episode ?: sub.lastEpisode
            val hasMore = sub.knownEpisodeCount > 0 && (
                currentCount > sub.knownEpisodeCount ||
                    latestSeason > sub.lastSeason ||
                    (latestSeason == sub.lastSeason && latestEpisode > sub.lastEpisode)
            )
            if (hasMore) {
                alerts.add(
                    NewEpisodeAlert(
                        pluginId = sub.pluginId,
                        nativeId = sub.nativeId,
                        title = detail.title.ifBlank { sub.title },
                        posterUrl = detail.poster ?: sub.posterUrl,
                        previousEpisodeCount = sub.knownEpisodeCount,
                        currentEpisodeCount = currentCount,
                        newEpisodeCount = (currentCount - sub.knownEpisodeCount).coerceAtLeast(1),
                        latestSeason = latestSeason,
                        latestEpisode = latestEpisode,
                        latestEpisodeTitle = latestEp?.title,
                        detectedAtEpochMs = now,
                    ),
                )
            }
            if (currentCount != sub.knownEpisodeCount || latestSeason != sub.lastSeason || latestEpisode != sub.lastEpisode) {
                list[i] = sub.copy(
                    knownEpisodeCount = currentCount,
                    lastSeason = latestSeason,
                    lastEpisode = latestEpisode,
                    lastCheckedEpochMs = now,
                )
                changed = true
            }
        }
        if (changed) {
            val encoded = json.encodeToString(list)
            _episodeSubscriptions.value = list
            prefsStore.edit().putString("episode_subscriptions_v1", encoded).apply()
            runCatching { core?.setAppSettingJson("episode_subscriptions_v1", encoded) }
        }
        alerts
    }

    companion object {
        @Volatile
        private var instance: VesselRepository? = null

        fun get(context: Context): VesselRepository {
            return instance ?: synchronized(this) {
                instance ?: VesselRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
