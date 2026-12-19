package dev.falsis.vessel.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.falsis.vessel.MainActivity
import dev.falsis.vessel.data.DownloadProgressSnapshot
import dev.falsis.vessel.data.StoredDownload
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.data.VesselRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps offline media downloads running reliably when Vessel moves to the background on Android
 * and emits completion / failure notifications with quick actions.
 */
class DownloadForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observerJob: Job? = null
    private var lastBytesSample: Long = 0L
    private var lastSampleAtMs: Long = 0L
    private var lastSpeedBps: Long = 0L

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL -> {
                serviceScope.launch {
                    val repo = VesselRepository.get(applicationContext)
                    val active = repo.listDownloads()
                        .filter { it.status == "downloading" || it.status == "queued" }
                    for (dl in active) {
                        runCatching { repo.pauseDownload(dl.id) }
                    }
                    stopSelfSafely()
                }
                return START_NOT_STICKY
            }
            ACTION_RETRY_ONE -> {
                val dlId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                if (!dlId.isNullOrBlank()) {
                    serviceScope.launch {
                        val repo = VesselRepository.get(applicationContext)
                        runCatching { repo.resumeDownload(dlId) }
                    }
                    val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    mgr.cancel(eventNotificationId(dlId))
                }
                startForegroundCompat(
                    buildNotification(
                        title = VesselI18n.tr("nav.downloads", "Downloads"),
                        text = VesselI18n.tr("downloads.preparing", "Preparing download…"),
                        percent = null,
                    ),
                )
                startObserving()
                return START_STICKY
            }
            ACTION_STOP -> {
                stopSelfSafely()
                return START_NOT_STICKY
            }
        }

        startForegroundCompat(
            buildNotification(
                title = VesselI18n.tr("nav.downloads", "Downloads"),
                text = VesselI18n.tr("downloads.preparing", "Preparing download…"),
                percent = null,
            ),
        )
        startObserving()
        return START_STICKY
    }

    private fun startObserving() {
        if (observerJob != null) return
        val repo = VesselRepository.get(applicationContext)
        observerJob = serviceScope.launch {
            while (true) {
                val downloads = runCatching { repo.listDownloads() }.getOrDefault(emptyList())
                val snapshots = repo.downloadProgress.value
                val active = downloads.filter { dl ->
                    val status = snapshots[dl.id]?.status ?: dl.status
                    status == "downloading" || status == "queued"
                }

                if (active.isEmpty()) {
                    stopSelfSafely()
                    return@launch
                }

                val notification = renderProgressNotification(active, snapshots)
                val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                mgr.notify(NOTIFICATION_ID, notification)
                delay(1000L)
            }
        }
    }

    private fun renderProgressNotification(
        active: List<StoredDownload>,
        snapshots: Map<String, DownloadProgressSnapshot>,
    ): Notification {
        val current = active.firstOrNull { (snapshots[it.id]?.status ?: it.status) == "downloading" }
            ?: active.first()
        val snap = snapshots[current.id]
        val bytesDownloaded = snap?.bytesDownloaded ?: current.bytesDownloaded
        val totalBytes = snap?.totalBytes ?: current.totalBytes
        val segmentsDone = snap?.segmentsDone ?: current.segmentsDone
        val segmentsTotal = snap?.segmentsTotal ?: current.segmentsTotal

        val totalDownloadedAcrossActive = active.sumOf { snapshots[it.id]?.bytesDownloaded ?: it.bytesDownloaded }
        val nowMs = System.currentTimeMillis()
        if (lastSampleAtMs > 0L && nowMs > lastSampleAtMs) {
            val dtMs = nowMs - lastSampleAtMs
            val dBytes = (totalDownloadedAcrossActive - lastBytesSample).coerceAtLeast(0L)
            val instant = (dBytes * 1000L) / dtMs
            lastSpeedBps = if (lastSpeedBps > 0L) ((lastSpeedBps * 2L) + instant) / 3L else instant
        }
        lastSampleAtMs = nowMs
        lastBytesSample = totalDownloadedAcrossActive

        val percent = when {
            segmentsTotal > 0 -> ((segmentsDone * 100f) / segmentsTotal).toInt().coerceIn(0, 100)
            totalBytes != null && totalBytes > 0L -> ((bytesDownloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
            else -> null
        }

        val speedText = if (lastSpeedBps > 0L) " · ${formatBytes(lastSpeedBps)}/s" else ""
        val etaText = if (lastSpeedBps > 0L && totalBytes != null && totalBytes > bytesDownloaded) {
            val remainSecs = (totalBytes - bytesDownloaded) / lastSpeedBps
            " · ${formatEta(remainSecs)}"
        } else ""

        val epLabel = formatEpisodeTag(current.season, current.episode)
        val queueSuffix = if (active.size > 1) " (+${active.size - 1})" else ""
        val title = buildString {
            append(current.title)
            if (epLabel != null) append(" · $epLabel")
            append(queueSuffix)
        }
        val progressDetail = when {
            totalBytes != null && totalBytes > 0L ->
                "${percent ?: 0}% · ${formatBytes(bytesDownloaded)} / ${formatBytes(totalBytes)}$speedText$etaText"
            segmentsTotal > 0 ->
                "${percent ?: 0}% · $segmentsDone/$segmentsTotal$speedText"
            else ->
                "${formatBytes(bytesDownloaded)}$speedText"
        }

        return buildNotification(
            title = title,
            text = progressDetail,
            percent = percent,
        )
    }

    private fun buildNotification(
        title: String,
        text: String,
        percent: Int?,
    ): Notification {
        val openDownloadsIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_DOWNLOADS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseAllIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply {
                action = ACTION_PAUSE_ALL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openDownloadsIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                VesselI18n.tr("downloads.pause_all", "Pause All"),
                pauseAllIntent,
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (percent != null) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopSelfSafely() {
        observerJob?.cancel()
        observerJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "vessel_downloads"
        private const val CHANNEL_EVENTS_ID = "vessel_downloads_events"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_PAUSE_ALL = "dev.falsis.vessel.action.PAUSE_ALL_DOWNLOADS"
        private const val ACTION_RETRY_ONE = "dev.falsis.vessel.action.RETRY_DOWNLOAD"
        private const val ACTION_STOP = "dev.falsis.vessel.action.STOP_DOWNLOAD_SERVICE"

        const val EXTRA_DOWNLOAD_ID = "dev.falsis.vessel.extra.DOWNLOAD_ID"
        const val EXTRA_OPEN_DOWNLOADS = "dev.falsis.vessel.extra.OPEN_DOWNLOADS"
        const val EXTRA_OPEN_DETAILS_PLUGIN = "dev.falsis.vessel.extra.OPEN_DETAILS_PLUGIN"
        const val EXTRA_OPEN_DETAILS_NATIVE = "dev.falsis.vessel.extra.OPEN_DETAILS_NATIVE"
        const val EXTRA_PLAY_DOWNLOAD_ID = "dev.falsis.vessel.extra.PLAY_DOWNLOAD_ID"

        fun ensureRunning(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        private fun hasNotificationPermission(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }

        private fun eventNotificationId(downloadId: String): Int {
            return 4500 + (downloadId.hashCode() and 0x7FFF)
        }

        private fun formatEpisodeTag(season: Int?, episode: Int?): String? {
            return when {
                season != null && episode != null -> "S%02dE%02d".format(season, episode)
                episode != null -> "E%02d".format(episode)
                else -> null
            }
        }

        private fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB")
            var value = bytes.toDouble()
            var idx = 0
            while (value >= 1024.0 && idx < units.lastIndex) {
                value /= 1024.0
                idx++
            }
            return if (idx == 0) "$bytes B" else String.format("%.1f %s", value, units[idx])
        }

        private fun formatEta(seconds: Long): String {
            if (seconds <= 0L) return "<1s"
            val mins = seconds / 60L
            val secs = seconds % 60L
            return when {
                mins >= 60L -> "${mins / 60L}h ${mins % 60L}m"
                mins > 0L -> "${mins}m ${secs}s"
                else -> "${secs}s"
            }
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        VesselI18n.tr("downloads.notif_channel_progress", "Download Progress"),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = VesselI18n.tr("downloads.notif_channel_progress_desc", "Active offline download progress")
                        setShowBadge(false)
                    },
                )
            }
            if (mgr.getNotificationChannel(CHANNEL_EVENTS_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_EVENTS_ID,
                        VesselI18n.tr("downloads.notif_channel_events", "Download Alerts"),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = VesselI18n.tr("downloads.notif_channel_events_desc", "Completed and failed download notifications")
                        setShowBadge(true)
                    },
                )
            }
        }

        fun notifyCompleted(context: Context, dl: StoredDownload) {
            if (!hasNotificationPermission(context)) return
            ensureChannels(context)
            val epLabel = formatEpisodeTag(dl.season, dl.episode)
            val body = if (epLabel != null) "${dl.title} · $epLabel" else dl.title
            val nid = eventNotificationId(dl.id)

            val openDetailsIntent = PendingIntent.getActivity(
                context,
                nid,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_OPEN_DETAILS_PLUGIN, dl.pluginId)
                    putExtra(EXTRA_OPEN_DETAILS_NATIVE, dl.nativeId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val playNowIntent = PendingIntent.getActivity(
                context,
                nid + 100000,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_PLAY_DOWNLOAD_ID, dl.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notif = NotificationCompat.Builder(context, CHANNEL_EVENTS_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(VesselI18n.tr("downloads.notif_completed", "Download completed"))
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(openDetailsIntent)
                .addAction(
                    android.R.drawable.ic_media_play,
                    VesselI18n.tr("downloads.play_now", "Play Now"),
                    playNowIntent,
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.notify(nid, notif)
        }

        fun notifyFailed(context: Context, dl: StoredDownload, errorMsg: String?) {
            if (!hasNotificationPermission(context)) return
            ensureChannels(context)
            val epLabel = formatEpisodeTag(dl.season, dl.episode)
            val label = if (epLabel != null) "${dl.title} · $epLabel" else dl.title
            val detail = if (!errorMsg.isNullOrBlank()) "$label — ${errorMsg.take(80)}" else label
            val nid = eventNotificationId(dl.id)

            val openDownloadsIntent = PendingIntent.getActivity(
                context,
                nid,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_OPEN_DOWNLOADS, true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val retryIntent = PendingIntent.getService(
                context,
                nid + 200000,
                Intent(context, DownloadForegroundService::class.java).apply {
                    action = ACTION_RETRY_ONE
                    putExtra(EXTRA_DOWNLOAD_ID, dl.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notif = NotificationCompat.Builder(context, CHANNEL_EVENTS_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(VesselI18n.tr("downloads.notif_failed", "Download failed"))
                .setContentText(detail)
                .setAutoCancel(true)
                .setContentIntent(openDownloadsIntent)
                .addAction(
                    android.R.drawable.ic_popup_sync,
                    VesselI18n.tr("common.retry", "Retry"),
                    retryIntent,
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.notify(nid, notif)
        }
    }
}
