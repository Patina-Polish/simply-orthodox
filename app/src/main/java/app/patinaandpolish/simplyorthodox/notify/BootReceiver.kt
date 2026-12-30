package app.patinaandpolish.simplyorthodox.notify

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager

/**
 * Re-arms the reminders after a reboot or an app update, and once the user allows
 * exact alarms.
 *
 * A user *force-stop* deliberately kills the app's alarms and is not re-armed here;
 * we only restore across reboots/updates, honoring that intent.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                // Left over from versions that queued reminders in WorkManager.
                val work = WorkManager.getInstance(context)
                ReminderJob.entries.forEach { work.cancelUniqueWork(it.workName) }
                Reminders.create(context).rearmAll()
            }
        }
    }
}
