package com.lilott8apps.simpleorthodoxy.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-arms the notification schedules after a reboot (or an app update). Both
 * schedulers are pref-guarded and idempotent, so this just recomputes the next
 * occurrence from the user's saved settings — and cancels if a toggle is off.
 *
 * A user *force-stop* deliberately kills the app's scheduled work and is not
 * re-armed here; we only restore across reboots/updates, honoring that intent.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                NotificationScheduler.reschedule(context)
                HoursNotificationScheduler.reschedule(context)
                FollowAlertScheduler.reschedule(context)
            }
        }
    }
}
