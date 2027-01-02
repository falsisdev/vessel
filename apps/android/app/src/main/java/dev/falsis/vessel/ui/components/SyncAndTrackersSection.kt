package dev.falsis.vessel.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.CloudSyncStatus
import dev.falsis.vessel.data.OAuthDevicePrompt
import dev.falsis.vessel.data.TrackerAccountStatus
import dev.falsis.vessel.data.VesselCloudPairingPrompt
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import dev.falsis.vessel.ui.theme.LocalVesselUiTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class OAuthSetupGuide(
    val portalUrl: String,
    val redirectUri: String?,
    val steps: List<String>,
)

private fun androidGuideFor(provider: String, isTv: Boolean): OAuthSetupGuide? = when (provider) {
    "google_drive" -> OAuthSetupGuide(
        portalUrl = "https://console.cloud.google.com/apis/credentials",
        redirectUri = null,
        steps = if (isTv) {
            listOf(
                VesselI18n.tr("sync.guide_google_drive_tv_1"),
                VesselI18n.tr("sync.guide_google_drive_tv_2"),
                VesselI18n.tr("sync.guide_google_drive_tv_3"),
            )
        } else {
            listOf(
                VesselI18n.tr("sync.guide_google_drive_android_1"),
                VesselI18n.tr("sync.guide_google_drive_android_2"),
                VesselI18n.tr("sync.guide_google_drive_android_3"),
            )
        },
    )
    "anilist" -> OAuthSetupGuide(
        portalUrl = "https://anilist.co/settings/developer",
        redirectUri = "vessel://oauth/anilist",
        steps = listOf(
            VesselI18n.tr("sync.guide_anilist_android_1"),
            VesselI18n.tr("sync.guide_anilist_android_2"),
            VesselI18n.tr("sync.guide_anilist_android_3"),
        ),
    )
    else -> null
}

@Composable
fun CloudSyncSection(repo: VesselRepository) {
    SyncAndTrackersContent(repo = repo, showCloud = true, showTrackers = false)
}

@Composable
fun WatchTrackersSection(repo: VesselRepository) {
    SyncAndTrackersContent(repo = repo, showCloud = false, showTrackers = true)
}

@Composable
fun SyncAndTrackersSection(repo: VesselRepository) {
    SyncAndTrackersContent(repo = repo, showCloud = true, showTrackers = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyncAndTrackersContent(
    repo: VesselRepository,
    showCloud: Boolean,
    showTrackers: Boolean,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val isTv = LocalIsTvLayout.current
    val context = LocalContext.current
    val scope = rememberSafeCoroutineScope(repo)
    val uriHandler = LocalUriHandler.current

    var cloudStatus by remember { mutableStateOf<CloudSyncStatus?>(null) }
    var trackers by remember { mutableStateOf<List<TrackerAccountStatus>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var syncingCloud by remember { mutableStateOf(false) }
    var syncingDrive by remember { mutableStateOf(false) }
    var flushingQueue by remember { mutableStateOf(false) }
    var busyProvider by remember { mutableStateOf<String?>(null) }
    var devicePrompt by remember { mutableStateOf<OAuthDevicePrompt?>(null) }

    // Vessel Cloud pairing & recovery states
    var pairingPrompt by remember { mutableStateOf<VesselCloudPairingPrompt?>(null) }
    var showRecoveryConnect by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var showApprovePin by remember { mutableStateOf(false) }
    var approvePinInput by remember { mutableStateOf("") }
    var revealedRecoveryKey by remember { mutableStateOf<String?>(null) }
    var advancedDriveExpanded by remember { mutableStateOf(false) }

    val expandedConfig = remember { mutableStateMapOf<String, Boolean>() }
    val clientIds = remember { mutableStateMapOf<String, String>() }
    val clientSecrets = remember { mutableStateMapOf<String, String>() }

    suspend fun refreshAll() {
        runCatching {
            if (showCloud) cloudStatus = repo.getCloudSyncStatus()
            if (showTrackers) trackers = repo.listTrackerAccounts()
        }.onFailure {
            repo.notifyError(it, "Failed to load sync & tracker accounts")
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        refreshAll()
    }

    LaunchedEffect(repo) {
        repo.oauthEvents.collect { evt ->
            if (evt.success) {
                repo.notify(VesselI18n.tr("sync.oauth_success"))
            } else if (!evt.error.isNullOrBlank()) {
                repo.notify(evt.error)
            }
            refreshAll()
        }
    }

    // Poll Vessel Cloud 6-digit pairing PIN
    LaunchedEffect(pairingPrompt?.pin) {
        val active = pairingPrompt ?: return@LaunchedEffect
        val maxAttempts = (active.expiresInSecs.coerceAtLeast(30L) / 2L).toInt()
        for (i in 0 until maxAttempts) {
            delay(2500L)
            if (pairingPrompt?.pin != active.pin) break
            val res = runCatching { repo.vesselCloudPollPairing(active.pin) }
                .onFailure { err ->
                    pairingPrompt = null
                    repo.notifyError(err, "Pairing failed")
                }
                .getOrNull()
            if (res != null) {
                pairingPrompt = null
                cloudStatus = res.status
                repo.notify(VesselI18n.tr("sync.vessel_cloud_paired"))
                refreshAll()
                break
            }
        }
        if (pairingPrompt?.pin == active.pin) {
            pairingPrompt = null
        }
    }

    // Poll OAuth Device Code (e.g. Google Drive on Android/TV)
    LaunchedEffect(devicePrompt?.deviceCode) {
        val active = devicePrompt ?: return@LaunchedEffect
        val intervalMs = (active.intervalSecs.coerceAtLeast(3L)) * 1000L
        val maxAttempts = ((active.expiresInSecs.coerceAtLeast(60L)) / (active.intervalSecs.coerceAtLeast(3L))).toInt()
        for (i in 0 until maxAttempts) {
            delay(intervalMs)
            if (devicePrompt?.deviceCode != active.deviceCode) break
            val done = runCatching { repo.pollOAuthDeviceCode(active.provider, active.deviceCode) }
                .onFailure { err ->
                    val msg = err.message.orEmpty()
                    if (!msg.contains("pending", ignoreCase = true) && !msg.contains("slow_down", ignoreCase = true)) {
                        devicePrompt = null
                        repo.notifyError(err, "Device authorization failed")
                    }
                }
                .getOrNull() ?: continue
            if (done) {
                devicePrompt = null
                repo.notify(VesselI18n.tr("sync.oauth_success"))
                refreshAll()
                break
            }
        }
    }

    fun startOAuth(provider: String, preferDevice: Boolean) {
        busyProvider = provider
        scope.launch {
            runCatching {
                if (preferDevice) {
                    val prompt = repo.startOAuthDeviceCode(provider)
                    devicePrompt = prompt
                } else {
                    val res = repo.startOAuthBrowserFlow(provider)
                    val authUrl = res.authUrl
                    if (!authUrl.isNullOrBlank()) {
                        uriHandler.openUri(authUrl)
                        repo.notify(VesselI18n.tr("sync.browser_auth_opened"))
                    } else if (!res.deviceCode.isNullOrBlank() && !res.userCode.isNullOrBlank() && !res.verificationUri.isNullOrBlank()) {
                        devicePrompt = OAuthDevicePrompt(
                            provider = provider,
                            deviceCode = res.deviceCode,
                            userCode = res.userCode,
                            verificationUri = res.verificationUri,
                            verificationUriComplete = res.verificationUriComplete,
                            expiresInSecs = res.expiresInSecs ?: 600L,
                            intervalSecs = res.intervalSecs ?: 5L,
                        )
                    }
                }
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                if (msg.contains("clientId is not configured", ignoreCase = true)) {
                    expandedConfig[provider] = true
                    repo.notify("${VesselI18n.tr("sync.missing_client_hint")} ($msg)")
                } else {
                    repo.notifyError(err, "Failed to start OAuth")
                }
            }
            busyProvider = null
        }
    }

    fun saveClient(provider: String) {
        val cid = clientIds[provider].orEmpty().trim()
        val secret = clientSecrets[provider].orEmpty().trim()
        if (cid.isEmpty()) {
            repo.notify(VesselI18n.tr("sync.client_id_required"))
            return
        }
        busyProvider = provider
        scope.launch {
            runCatching {
                repo.saveOAuthClientConfig(provider, cid, secret.takeIf { it.isNotEmpty() })
            }.onSuccess {
                clientIds[provider] = ""
                clientSecrets[provider] = ""
                expandedConfig[provider] = false
                repo.notify(VesselI18n.tr("sync.client_config_saved"))
                refreshAll()
            }.onFailure { err ->
                repo.notifyError(err, "Failed to save OAuth client config")
            }
            busyProvider = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showCloud) {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(VesselI18n.tr("sync.drive_title"), fontWeight = FontWeight.Bold)
                            Text(VesselI18n.tr("sync.drive_subtitle"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                    }

                    if (loading && cloudStatus == null) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        val cloud = cloudStatus ?: CloudSyncStatus()

                        // Primary Card: Vessel Cloud
                        Surface(shape = RoundedCornerShape(12.dp), color = palette.bgElevated) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(VesselI18n.tr("sync.vessel_cloud_title"), fontWeight = FontWeight.SemiBold)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (cloud.vesselCloudConnected) Color(0x2822C55E) else palette.bgSurface,
                                    ) {
                                        Text(
                                            text = if (cloud.vesselCloudConnected) {
                                                VesselI18n.tr("sync.vessel_cloud_connected_badge")
                                            } else {
                                                VesselI18n.tr("debrid.not_configured")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cloud.vesselCloudConnected) Color(0xFF4ADE80) else palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                    cloud.vesselCloudKeyPreview?.let { preview ->
                                        Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.16f)) {
                                            Text(
                                                text = preview,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(999.dp), color = palette.bgSurface) {
                                        Text(
                                            text = VesselI18n.tr("sync.tombstones_count").replace("{count}", cloud.activeTombstones.toString()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = VesselI18n.tr("sync.vessel_cloud_subtitle"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                )

                                val meta = buildList {
                                    if (cloud.deviceId.isNotBlank()) add("${VesselI18n.tr("sync.device_label")} ${cloud.deviceId.take(12)}")
                                    if (!cloud.vesselCloudLastSyncedAt.isNullOrBlank()) {
                                        add("${VesselI18n.tr("sync.last_synced")}: ${cloud.vesselCloudLastSyncedAt.take(19)}")
                                    }
                                }.joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                                cloud.vesselCloudLastError?.takeIf { it.isNotBlank() }?.let { err ->
                                    Text(err, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!cloud.vesselCloudConnected) {
                                        VesselButton(
                                            height = tokens.compactButtonHeight,
                                            enabled = busyProvider != "vessel_cloud",
                                            onClick = {
                                                busyProvider = "vessel_cloud"
                                                scope.launch {
                                                    runCatching { repo.vesselCloudCreateKey() }
                                                        .onSuccess { res ->
                                                            cloudStatus = res.status
                                                            val total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
                                                            repo.notify(VesselI18n.tr("sync.drive_synced").replace("{count}", total.toString()))
                                                        }
                                                        .onFailure { repo.notifyError(it, "Vessel Cloud creation failed") }
                                                    busyProvider = null
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(VesselI18n.tr("sync.vessel_cloud_create"), style = MaterialTheme.typography.labelSmall)
                                        }

                                        VesselOutlinedButton(
                                            height = tokens.compactButtonHeight,
                                            enabled = busyProvider != "vessel_cloud_pair",
                                            onClick = {
                                                busyProvider = "vessel_cloud_pair"
                                                scope.launch {
                                                    runCatching { repo.vesselCloudStartPairing() }
                                                        .onSuccess { prompt -> pairingPrompt = prompt }
                                                        .onFailure { repo.notifyError(it, "Failed to start pairing") }
                                                    busyProvider = null
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(VesselI18n.tr("sync.vessel_cloud_pair_pin"), style = MaterialTheme.typography.labelSmall)
                                        }

                                        if (!isTv) {
                                            VesselOutlinedButton(
                                                height = tokens.compactButtonHeight,
                                                onClick = { showRecoveryConnect = !showRecoveryConnect },
                                            ) {
                                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(VesselI18n.tr("sync.vessel_cloud_connect_key"), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    } else {
                                        VesselButton(
                                            height = tokens.compactButtonHeight,
                                            enabled = !syncingCloud,
                                            onClick = {
                                                syncingCloud = true
                                                scope.launch {
                                                    runCatching { repo.vesselCloudSyncNow() }
                                                        .onSuccess { res ->
                                                            cloudStatus = res.status
                                                            val total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
                                                            repo.notify(VesselI18n.tr("sync.drive_synced").replace("{count}", total.toString()))
                                                        }
                                                        .onFailure { repo.notifyError(it, "Vessel Cloud sync failed") }
                                                    syncingCloud = false
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(VesselI18n.tr("sync.sync_now"), style = MaterialTheme.typography.labelSmall)
                                        }

                                        VesselOutlinedButton(
                                            height = tokens.compactButtonHeight,
                                            onClick = { showApprovePin = !showApprovePin },
                                        ) {
                                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(VesselI18n.tr("sync.vessel_cloud_approve_pin"), style = MaterialTheme.typography.labelSmall)
                                        }

                                        VesselOutlinedButton(
                                            height = tokens.compactButtonHeight,
                                            onClick = {
                                                if (revealedRecoveryKey != null) {
                                                    revealedRecoveryKey = null
                                                } else {
                                                    scope.launch {
                                                        runCatching { repo.vesselCloudGetRecoveryKey() }
                                                            .onSuccess { revealedRecoveryKey = it }
                                                            .onFailure { repo.notifyError(it, "Failed to read recovery key") }
                                                    }
                                                }
                                            },
                                        ) {
                                            Icon(
                                                if (revealedRecoveryKey != null) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (revealedRecoveryKey != null) VesselI18n.tr("sync.vessel_cloud_hide_key") else VesselI18n.tr("sync.vessel_cloud_show_key"),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }

                                        VesselOutlinedButton(
                                            height = tokens.compactButtonHeight,
                                            enabled = busyProvider != "vessel_cloud",
                                            onClick = {
                                                busyProvider = "vessel_cloud"
                                                scope.launch {
                                                    runCatching { repo.vesselCloudDisconnect() }
                                                        .onSuccess {
                                                            revealedRecoveryKey = null
                                                            showApprovePin = false
                                                            repo.notify(VesselI18n.tr("sync.disconnected"))
                                                            refreshAll()
                                                        }
                                                        .onFailure { repo.notifyError(it, "Disconnect failed") }
                                                    busyProvider = null
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(VesselI18n.tr("debrid.disconnect"), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                // 6-digit PIN + QR display on new device
                                pairingPrompt?.let { prompt ->
                                    val spacedPin = if (prompt.pin.length == 6) "${prompt.pin.take(3)} ${prompt.pin.drop(3)}" else prompt.pin
                                    Surface(shape = RoundedCornerShape(12.dp), color = palette.accent.copy(alpha = 0.12f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = VesselI18n.tr("sync.vessel_cloud_pin_prompt"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                Text(
                                                    text = spacedPin,
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.accent,
                                                )
                                                Text(
                                                    text = VesselI18n.tr("sync.vessel_cloud_pin_waiting"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textMuted,
                                                )
                                                VesselOutlinedButton(
                                                    height = tokens.compactButtonHeight,
                                                    onClick = { pairingPrompt = null },
                                                ) {
                                                    Text(VesselI18n.tr("common.cancel"), style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (prompt.qrRows.isNotEmpty()) {
                                                QrMatrixBox(rows = prompt.qrRows)
                                            }
                                        }
                                    }
                                }

                                // Manual recovery key entry
                                if (showRecoveryConnect && !cloud.vesselCloudConnected) {
                                    VesselOutlinedTextField(
                                        value = recoveryInput,
                                        onValueChange = { recoveryInput = it },
                                        placeholder = { Text(VesselI18n.tr("sync.vessel_cloud_key_placeholder")) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = recoveryInput.isEmpty()),
                                    )
                                    VesselButton(
                                        height = tokens.compactButtonHeight,
                                        enabled = busyProvider != "vessel_cloud_connect" && recoveryInput.isNotBlank(),
                                        onClick = {
                                            val key = recoveryInput.trim()
                                            busyProvider = "vessel_cloud_connect"
                                            scope.launch {
                                                runCatching { repo.vesselCloudConnectKey(key) }
                                                    .onSuccess { res ->
                                                        cloudStatus = res.status
                                                        recoveryInput = ""
                                                        showRecoveryConnect = false
                                                        val total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
                                                        repo.notify(VesselI18n.tr("sync.drive_synced").replace("{count}", total.toString()))
                                                    }
                                                    .onFailure { repo.notifyError(it, "Connect failed") }
                                                busyProvider = null
                                            }
                                        },
                                    ) {
                                        Text(VesselI18n.tr("sync.vessel_cloud_connect_btn"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                // Approve another device by 6-digit PIN
                                if (showApprovePin && cloud.vesselCloudConnected) {
                                    Text(
                                        text = VesselI18n.tr("sync.vessel_cloud_approve_pin_hint"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                    )
                                    VesselOutlinedTextField(
                                        value = approvePinInput,
                                        onValueChange = { next ->
                                            val filtered = next.filter { it.isDigit() }.take(6)
                                            approvePinInput = filtered
                                        },
                                        placeholder = { Text(VesselI18n.tr("sync.vessel_cloud_pin_placeholder")) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = approvePinInput.isEmpty()),
                                    )
                                    VesselButton(
                                        height = tokens.compactButtonHeight,
                                        enabled = busyProvider != "vessel_cloud_approve" && approvePinInput.length == 6,
                                        onClick = {
                                            val pin = approvePinInput.trim()
                                            busyProvider = "vessel_cloud_approve"
                                            scope.launch {
                                                runCatching { repo.vesselCloudApprovePairing(pin) }
                                                    .onSuccess {
                                                        approvePinInput = ""
                                                        showApprovePin = false
                                                        repo.notify(VesselI18n.tr("sync.vessel_cloud_pin_approved"))
                                                    }
                                                    .onFailure { repo.notifyError(it, "Approval failed") }
                                                busyProvider = null
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(VesselI18n.tr("sync.vessel_cloud_approve_btn"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                // Revealed recovery key
                                revealedRecoveryKey?.let { key ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = palette.bgSurface) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = VesselI18n.tr("sync.vessel_cloud_recovery_key"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                            )
                                            VesselOutlinedButton(
                                                height = tokens.compactButtonHeight,
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Vessel Cloud Recovery Key", key))
                                                    repo.notify(VesselI18n.tr("sync.vessel_cloud_key_copied"))
                                                },
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(VesselI18n.tr("sync.vessel_cloud_copy_key"), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        VesselSwitchRow(
                            title = VesselI18n.tr("sync.auto_sync"),
                            subtitle = VesselI18n.tr("sync.auto_sync_desc"),
                            checked = cloud.autoSync,
                            onCheckedChange = { next ->
                                scope.launch {
                                    runCatching { repo.setCloudSyncAuto(next) }
                                        .onSuccess { refreshAll() }
                                        .onFailure { repo.notifyError(it, "Failed to update cloud sync preference") }
                                }
                            },
                        )

                        // Collapsible Advanced Section: Google Drive
                        Surface(shape = RoundedCornerShape(12.dp), color = palette.bgElevated) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { advancedDriveExpanded = !advancedDriveExpanded }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            if (advancedDriveExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = VesselI18n.tr("sync.advanced_google_drive"),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (cloud.connected) Color(0x2822C55E) else palette.bgSurface,
                                    ) {
                                        Text(
                                            text = if (cloud.connected) {
                                                cloud.accountEmail ?: VesselI18n.tr("debrid.connected")
                                            } else {
                                                VesselI18n.tr("debrid.not_configured")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cloud.connected) Color(0xFF4ADE80) else palette.textMuted,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                if (advancedDriveExpanded) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        cloud.lastSyncedAt?.takeIf { it.isNotBlank() }?.let { syncedAt ->
                                            Text(
                                                text = "${VesselI18n.tr("sync.last_synced")}: ${syncedAt.take(19)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                            )
                                        }
                                        cloud.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                                            Text(err, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            VesselOutlinedButton(
                                                height = tokens.compactButtonHeight,
                                                onClick = {
                                                    expandedConfig["google_drive"] = !(expandedConfig["google_drive"] ?: false)
                                                },
                                            ) {
                                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(VesselI18n.tr("sync.configure_oauth"), style = MaterialTheme.typography.labelSmall)
                                            }

                                            VesselButton(
                                                height = tokens.compactButtonHeight,
                                                enabled = busyProvider != "google_drive",
                                                onClick = { startOAuth("google_drive", preferDevice = true) },
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (cloud.connected) VesselI18n.tr("sync.reconnect") else VesselI18n.tr("debrid.connect_device"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }

                                            if (devicePrompt?.provider == "google_drive") {
                                                devicePrompt?.let { prompt ->
                                                    Surface(shape = RoundedCornerShape(10.dp), color = palette.accent.copy(alpha = 0.14f)) {
                                                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Text(prompt.userCode, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = palette.accent)
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                VesselButton(height = tokens.compactButtonHeight, onClick = { uriHandler.openUri(prompt.verificationUriComplete ?: prompt.verificationUri) }) {
                                                                    Text(prompt.verificationUri, style = MaterialTheme.typography.labelSmall)
                                                                }
                                                                VesselOutlinedButton(height = tokens.compactButtonHeight, onClick = { devicePrompt = null }) {
                                                                    Text(VesselI18n.tr("common.cancel"), style = MaterialTheme.typography.labelSmall)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            if (cloud.connected) {
                                                VesselOutlinedButton(
                                                    height = tokens.compactButtonHeight,
                                                    enabled = !syncingDrive,
                                                    onClick = {
                                                        syncingDrive = true
                                                        scope.launch {
                                                            runCatching { repo.syncGoogleDriveNow() }
                                                                .onSuccess { res ->
                                                                    cloudStatus = res.status
                                                                    val total = res.merge.libraryApplied + res.merge.progressApplied + res.merge.overridesApplied
                                                                    repo.notify(VesselI18n.tr("sync.drive_synced").replace("{count}", total.toString()))
                                                                }
                                                                .onFailure { repo.notifyError(it, "Cloud sync failed") }
                                                            syncingDrive = false
                                                        }
                                                    },
                                                ) {
                                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(VesselI18n.tr("sync.sync_now"), style = MaterialTheme.typography.labelSmall)
                                                }

                                                VesselOutlinedButton(
                                                    height = tokens.compactButtonHeight,
                                                    enabled = busyProvider != "google_drive",
                                                    onClick = {
                                                        busyProvider = "google_drive"
                                                        scope.launch {
                                                            runCatching { repo.disconnectGoogleDrive() }
                                                                .onSuccess {
                                                                    repo.notify(VesselI18n.tr("sync.disconnected"))
                                                                    refreshAll()
                                                                }
                                                                .onFailure { repo.notifyError(it, "Disconnect failed") }
                                                            busyProvider = null
                                                        }
                                                    },
                                                ) {
                                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(VesselI18n.tr("debrid.disconnect"), style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }

                                        if (expandedConfig["google_drive"] == true) {
                                            OAuthClientFields(
                                                repo = repo,
                                                provider = "google_drive",
                                                isTv = isTv,
                                                clientId = clientIds["google_drive"].orEmpty(),
                                                clientSecret = clientSecrets["google_drive"].orEmpty(),
                                                busy = busyProvider == "google_drive",
                                                onClientIdChange = { clientIds["google_drive"] = it },
                                                onClientSecretChange = { clientSecrets["google_drive"] = it },
                                                onSave = { saveClient("google_drive") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showTrackers) {
            Surface(shape = RoundedCornerShape(14.dp), color = palette.bgSurface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Column {
                                Text(VesselI18n.tr("sync.trackers_title"), fontWeight = FontWeight.Bold)
                                Text(VesselI18n.tr("sync.trackers_subtitle"), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                        }
                        val totalQueued = trackers.sumOf { it.pendingQueueCount }
                        VesselOutlinedButton(
                            height = tokens.compactButtonHeight,
                            enabled = !flushingQueue,
                            onClick = {
                                flushingQueue = true
                                scope.launch {
                                    runCatching { repo.flushTrackerQueue() }
                                        .onSuccess { count ->
                                            repo.notify(VesselI18n.tr("sync.queue_flushed").replace("{count}", count.toString()))
                                            refreshAll()
                                        }
                                        .onFailure { repo.notifyError(it, "Flush queue failed") }
                                    flushingQueue = false
                                }
                            },
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (totalQueued > 0) "${VesselI18n.tr("sync.flush_queue")} ($totalQueued)"
                                else VesselI18n.tr("sync.flush_queue"),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }

                    devicePrompt?.let { prompt ->
                        Surface(shape = RoundedCornerShape(12.dp), color = palette.accent.copy(alpha = 0.12f)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    VesselI18n.tr("debrid.device_auth_prompt").replace("{url}", prompt.verificationUri),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    prompt.userCode,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VesselButton(
                                        height = tokens.compactButtonHeight,
                                        onClick = { uriHandler.openUri(prompt.verificationUriComplete ?: prompt.verificationUri) },
                                    ) {
                                        Text(prompt.verificationUri, style = MaterialTheme.typography.labelSmall)
                                    }
                                    VesselOutlinedButton(
                                        height = tokens.compactButtonHeight,
                                        onClick = { devicePrompt = null },
                                    ) {
                                        Text(VesselI18n.tr("common.cancel"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    if (loading && trackers.isEmpty()) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        trackers.filter { it.implemented }.forEach { acc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.bgElevated,
                                modifier = Modifier.alpha(if (acc.implemented) 1f else 0.62f),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(acc.displayName, fontWeight = FontWeight.SemiBold)
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (acc.connected) Color(0x2822C55E) else palette.bgSurface,
                                        ) {
                                            Text(
                                                text = when {
                                                    acc.connected -> acc.username ?: VesselI18n.tr("debrid.connected")
                                                    acc.implemented -> VesselI18n.tr("debrid.not_configured")
                                                    else -> VesselI18n.tr("sync.coming_soon_slot")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (acc.connected) Color(0xFF4ADE80) else palette.textMuted,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (acc.implemented && acc.hasClientConfig) {
                                            Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.16f)) {
                                                Text(
                                                    text = VesselI18n.tr("sync.builtin_ready"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        if (acc.pendingQueueCount > 0) {
                                            Surface(shape = RoundedCornerShape(999.dp), color = palette.accent.copy(alpha = 0.16f)) {
                                                Text(
                                                    text = VesselI18n.tr("sync.pending_count").replace("{count}", acc.pendingQueueCount.toString()),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (acc.implemented) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            VesselButton(
                                                height = tokens.compactButtonHeight,
                                                enabled = busyProvider != acc.provider,
                                                onClick = {
                                                    val useDevice = isTv && (acc.provider == "trakt" || acc.provider == "simkl")
                                                    startOAuth(acc.provider, preferDevice = useDevice)
                                                },
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    if (acc.connected) {
                                                        VesselI18n.tr("sync.reconnect")
                                                    } else {
                                                        VesselI18n.tr("sync.connect_oauth", "Connect {provider}")
                                                            .replace("{provider}", acc.displayName)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }

                                            if (acc.connected) {
                                                VesselOutlinedButton(
                                                    height = tokens.compactButtonHeight,
                                                    enabled = busyProvider != acc.provider,
                                                    onClick = {
                                                        busyProvider = acc.provider
                                                        scope.launch {
                                                            runCatching { repo.importFromTracker(acc.provider) }
                                                                .onSuccess { count ->
                                                                    repo.notify(
                                                                        VesselI18n.tr("sync.tracker_imported", "Imported {count} items from tracker")
                                                                            .replace("{count}", count.toString()),
                                                                    )
                                                                }
                                                                .onFailure { repo.notifyError(it, "Import failed") }
                                                            busyProvider = null
                                                        }
                                                    },
                                                ) {
                                                    Text(VesselI18n.tr("sync.import_library", "Import Library"), style = MaterialTheme.typography.labelSmall)
                                                }
                                            }

                                            VesselOutlinedButton(
                                                height = tokens.compactButtonHeight,
                                                onClick = {
                                                    expandedConfig[acc.provider] = !(expandedConfig[acc.provider] ?: false)
                                                },
                                            ) {
                                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(VesselI18n.tr("sync.configure_oauth"), style = MaterialTheme.typography.labelSmall)
                                            }

                                            if (acc.connected) {
                                                VesselOutlinedButton(
                                                    height = tokens.compactButtonHeight,
                                                    enabled = busyProvider != acc.provider,
                                                    onClick = {
                                                        busyProvider = acc.provider
                                                        scope.launch {
                                                            runCatching { repo.disconnectTracker(acc.provider) }
                                                                .onSuccess {
                                                                    repo.notify(VesselI18n.tr("sync.disconnected"))
                                                                    refreshAll()
                                                                }
                                                                .onFailure { repo.notifyError(it, "Disconnect failed") }
                                                            busyProvider = null
                                                        }
                                                    },
                                                ) {
                                                    Text(VesselI18n.tr("debrid.disconnect"), style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }

                                        if (expandedConfig[acc.provider] == true) {
                                            OAuthClientFields(
                                                repo = repo,
                                                provider = acc.provider,
                                                isTv = isTv,
                                                clientId = clientIds[acc.provider].orEmpty(),
                                                clientSecret = clientSecrets[acc.provider].orEmpty(),
                                                busy = busyProvider == acc.provider,
                                                onClientIdChange = { clientIds[acc.provider] = it },
                                                onClientSecretChange = { clientSecrets[acc.provider] = it },
                                                onSave = { saveClient(acc.provider) },
                                            )
                                        }

                                        HorizontalDivider(color = palette.border.copy(alpha = 0.25f))
                                        VesselSwitchRow(
                                            title = VesselI18n.tr("sync.auto_scrobble"),
                                            checked = acc.autoScrobble,
                                            onCheckedChange = { next ->
                                                scope.launch {
                                                    runCatching { repo.setTrackerPreferences(acc.provider, next, acc.syncLibrary) }
                                                        .onSuccess { refreshAll() }
                                                        .onFailure { repo.notifyError(it, "Update failed") }
                                                }
                                            },
                                        )
                                        VesselSwitchRow(
                                            title = VesselI18n.tr("sync.sync_library"),
                                            checked = acc.syncLibrary,
                                            onCheckedChange = { next ->
                                                scope.launch {
                                                    runCatching { repo.setTrackerPreferences(acc.provider, acc.autoScrobble, next) }
                                                        .onSuccess { refreshAll() }
                                                        .onFailure { repo.notifyError(it, "Update failed") }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrMatrixBox(rows: List<String>) {
    val gridSize = rows.size
    if (gridSize == 0) return
    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(6.dp),
    ) {
        Canvas(modifier = Modifier.size(104.dp)) {
            val cellSize = size.width / gridSize.toFloat()
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch ->
                    if (ch == '1') {
                        drawRect(
                            color = Color(0xFF11111B),
                            topLeft = Offset(x * cellSize, y * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OAuthClientFields(
    repo: VesselRepository,
    provider: String,
    isTv: Boolean,
    clientId: String,
    clientSecret: String,
    busy: Boolean,
    onClientIdChange: (String) -> Unit,
    onClientSecretChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val palette = LocalVesselPalette.current
    val tokens = LocalVesselUiTokens.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val guide = androidGuideFor(provider, isTv)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (guide != null) {
            Surface(shape = RoundedCornerShape(10.dp), color = palette.bgSurface) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = VesselI18n.tr("sync.oauth_setup_guide"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                    )
                    guide.steps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        guide.redirectUri?.let { uri ->
                            VesselOutlinedButton(
                                height = tokens.compactButtonHeight,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Redirect URI", uri))
                                    repo.notify("${VesselI18n.tr("sync.copied_redirect_uri")}: $uri")
                                },
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(VesselI18n.tr("sync.copy_redirect_uri"), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        VesselOutlinedButton(
                            height = tokens.compactButtonHeight,
                            onClick = { runCatching { uriHandler.openUri(guide.portalUrl) } },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(VesselI18n.tr("sync.open_dev_portal"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        VesselOutlinedTextField(
            value = clientId,
            onValueChange = onClientIdChange,
            placeholder = { Text(VesselI18n.tr("sync.client_id_placeholder")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = clientId.isEmpty()),
        )
        VesselOutlinedTextField(
            value = clientSecret,
            onValueChange = onClientSecretChange,
            placeholder = { Text(VesselI18n.tr("sync.client_secret_placeholder")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().vesselDpadInputEscape(isTextEmpty = clientSecret.isEmpty()),
        )
        VesselButton(
            height = tokens.compactButtonHeight,
            enabled = !busy && provider.isNotBlank(),
            onClick = onSave,
        ) {
            Text(VesselI18n.tr("common.save"), style = MaterialTheme.typography.labelSmall)
        }
    }
}
