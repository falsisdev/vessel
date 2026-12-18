package dev.falsis.vessel.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import dev.falsis.vessel.ui.i18n.VesselI18n

/**
 * Receives callbacks from Android's [PackageInstaller] session commits for in-app APK updates.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                        .onFailure { Log.e("VesselUpdater", "Failed to launch installer confirmation", it) }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                Log.i("VesselUpdater", "APK update installed successfully")
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                // User cancelled the install prompt; stay quiet.
            }

            else -> {
                Log.w("VesselUpdater", "APK install failed (status=$status): $message")
                val hint = VesselI18n.tr("settings.play_protect_hint")
                val detail = message.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                runCatching {
                    VesselRepository.get(context.applicationContext).notify("$hint$detail")
                }
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "dev.falsis.vessel.action.UPDATE_INSTALL_RESULT"
    }
}
