package dev.falsis.vessel.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.falsis.vessel.MainActivity
import dev.falsis.vessel.R
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import java.util.concurrent.TimeUnit

/**
 * Periodic background worker that checks subscribed series for newly published episodes
 * and posts native Android system notifications.
 */
class NewEpisodeCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = VesselRepository.get(applicationContext)
        repo.initialize()
        val alerts = runCatching { repo.checkNewEpisodes() }.getOrDefault(emptyList())
        if (alerts.isEmpty()) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                VesselI18n.tr("notifications.channel_name", "New Episodes"),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            mgr.createNotificationChannel(channel)
        }

        alerts.forEachIndexed { idx, alert ->
            val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                applicationContext,
                2000 + idx,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val body = if (alert.newEpisodeCount > 1) {
                VesselI18n.trf(
                    "notifications.new_episodes_body",
                    "count" to alert.newEpisodeCount,
                    "season" to alert.latestSeason,
                    "episode" to alert.latestEpisode,
                    fallback = "${alert.newEpisodeCount} new episodes (latest S${alert.latestSeason}:E${alert.latestEpisode})",
                )
            } else {
                VesselI18n.trf(
                    "notifications.new_episode_single_body",
                    "season" to alert.latestSeason,
                    "episode" to alert.latestEpisode,
                    fallback = "New episode available: S${alert.latestSeason}:E${alert.latestEpisode}",
                )
            }
            val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(alert.title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            mgr.notify(3000 + alert.nativeId.hashCode(), notif)
        }

        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "vessel_new_episodes"
        private const val WORK_NAME = "vessel_new_episode_check"

        fun schedule(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val req = PeriodicWorkRequestBuilder<NewEpisodeCheckWorker>(6, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req,
                )
            }
        }
    }
}
