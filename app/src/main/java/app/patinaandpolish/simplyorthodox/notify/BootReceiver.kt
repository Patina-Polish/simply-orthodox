package app.patinaandpolish.simplyorthodox.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms the reminders after a reboot or an app update.
 *
 * A user *force-stop* deliberately kills the app's scheduled work and is not
 * re-armed here; we only restore across reboots/updates, honoring that intent.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Reminders.create(context).rearmAll()
            }
        }
    }
}
