package app.patinaandpolish.simplyorthodox.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.patinaandpolish.simplyorthodox.MainActivity
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.DateStyle
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.HourText
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.sections
import app.patinaandpolish.simplyorthodox.data.title

/** Builds and posts the daily liturgical notification. */
object OrthoNotifications {

    const val CHANNEL_ID = "daily_calendar"
    const val HOURS_CHANNEL_ID = "prayer_hours"
    const val FOLLOW_CHANNEL_ID = "followed_days"
    private const val NOTIFICATION_ID = 1001
    private const val FOLLOW_NOTIFICATION_ID = 1002

    /** Distinct id per hour so the four reminders don't overwrite each other. */
    private const val HOUR_NOTIFICATION_ID_BASE = 2000

    /** Creates the notification channels; safe to call repeatedly. */
    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notif_channel_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                HOURS_CHANNEL_ID,
                context.getString(R.string.notif_hours_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notif_hours_channel_desc) }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                FOLLOW_CHANNEL_ID,
                context.getString(R.string.notif_follow_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notif_follow_channel_desc) }
        )
    }

    /** Posts the day's notification, unless the user has notifications disabled. */
    fun showDaily(context: Context, day: OrthoDay) {
        val notifier = NotificationManagerCompat.from(context)
        if (!notifier.areNotificationsEnabled()) return

        val title = day.title(DateStyle.MEDIUM).ifBlank { context.getString(R.string.app_name) }
        val sections = day.sections()
        // Fasting comes first whenever there is any.
        val collapsed = sections.firstOrNull()?.oneLine.orEmpty()
        val expanded = sections.joinToString("\n") { "${context.getString(it.kind.title)}: ${it.oneLine}" }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_section_fasting)
            .setContentTitle(title)
            .setContentText(collapsed)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setContentIntent(openAppPendingIntent(context, NOTIFICATION_ID))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            notifier.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted; nothing to show.
        }
    }

    /**
     * Posts a single alert listing the followed items ([names]) commemorated
     * today. No-op if the list is empty or notifications are off.
     */
    fun showFollowAlert(context: Context, names: List<String>) {
        if (names.isEmpty()) return
        val notifier = NotificationManagerCompat.from(context)
        if (!notifier.areNotificationsEnabled()) return

        val joined = names.joinToString(", ")
        val notification = NotificationCompat.Builder(context, FOLLOW_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_section_saints)
            .setContentTitle(context.getString(R.string.notif_follow_title))
            .setContentText(joined)
            .setStyle(NotificationCompat.BigTextStyle().bigText(joined))
            .setContentIntent(openAppPendingIntent(context, FOLLOW_NOTIFICATION_ID))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            notifier.notify(FOLLOW_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted; nothing to show.
        }
    }

    /** Posts the reminder for a single prayer [hour]. */
    fun showHour(context: Context, hour: Hour) {
        val notifier = NotificationManagerCompat.from(context)
        if (!notifier.areNotificationsEnabled()) return

        val notification = NotificationCompat.Builder(context, HOURS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_section_feasts)
            .setContentTitle(context.getString(hourLabelRes(hour)))
            .setContentText(HourText.provider.textFor(hour))
            .setContentIntent(openAppPendingIntent(context, HOUR_NOTIFICATION_ID_BASE + hour.ordinal))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            notifier.notify(HOUR_NOTIFICATION_ID_BASE + hour.ordinal, notification)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted; nothing to show.
        }
    }

    /**
     * A tap target that opens the app exactly like its launcher icon. Using the
     * package launch intent (ACTION_MAIN/CATEGORY_LAUNCHER) means a tap reliably
     * brings the existing task to the front, rather than no-op'ing when the app is
     * already running in the background. [requestCode] keeps each notification's
     * PendingIntent distinct.
     */
    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?: Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            requestCode,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun hourLabelRes(hour: Hour): Int = when (hour) {
        Hour.FIRST -> R.string.hour_first
        Hour.THIRD -> R.string.hour_third
        Hour.SIXTH -> R.string.hour_sixth
        Hour.NINTH -> R.string.hour_ninth
    }
}
