package app.patinaandpolish.simplyorthodox.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import app.patinaandpolish.simplyorthodox.MainActivity
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.DateStyle
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.sections
import app.patinaandpolish.simplyorthodox.data.title
import app.patinaandpolish.simplyorthodox.data.verseOn
import app.patinaandpolish.simplyorthodox.ui.catalog.CatalogDetailActivity
import app.patinaandpolish.simplyorthodox.ui.hours.HoursActivity
import java.time.LocalDate

/** Builds and posts the daily liturgical notification. */
object OrthoNotifications {

    const val CHANNEL_ID = "daily_calendar"
    const val HOURS_CHANNEL_ID = "prayer_hours"
    const val FOLLOW_CHANNEL_ID = "followed_days"
    private const val NOTIFICATION_ID = 1001
    private const val FOLLOW_NOTIFICATION_ID = 1002
    private const val FOLLOW_SUMMARY_ID = 1003

    /** Distinct id per hour so the four reminders don't overwrite each other. */
    private const val HOUR_NOTIFICATION_ID_BASE = 2000
    private const val HOUR_SUMMARY_ID_BASE = 2100
    private const val FOLLOW_ITEM_REQUEST_BASE = 3000

    /** Android shows no more than three buttons. */
    private const val MAX_ACTIONS = 3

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
     * Posts a single alert listing the followed [items] commemorated today. Tapping it
     * opens the item, or the app when there are several, each with its own button.
     * No-op if the list is empty or notifications are off.
     */
    fun showFollowAlert(context: Context, items: List<CatalogListItem>) {
        if (items.isEmpty()) return
        val notifier = NotificationManagerCompat.from(context)
        if (!notifier.areNotificationsEnabled()) return

        val joined = items.joinToString(", ") { it.name }
        val builder = NotificationCompat.Builder(context, FOLLOW_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_section_saints)
            .setContentTitle(context.getString(R.string.notif_follow_title))
            .setContentText(joined)
            .setStyle(NotificationCompat.BigTextStyle().bigText(joined))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (items.size == 1) {
            builder.setContentIntent(openItemPendingIntent(context, items.first(), 0))
        } else {
            builder.setContentIntent(openAppPendingIntent(context, FOLLOW_NOTIFICATION_ID))
            items.take(MAX_ACTIONS).forEachIndexed { index, item ->
                builder.addAction(0, item.name, openItemPendingIntent(context, item, index))
            }
        }

        notifyUnbundled(notifier, builder, FOLLOW_CHANNEL_ID, FOLLOW_NOTIFICATION_ID, FOLLOW_SUMMARY_ID)
    }

    /**
     * Posts in a group of its own, never seen as one. Otherwise Android bundles this with the
     * app's other notifications, and tapping a bundle only opens the app.
     */
    private fun notifyUnbundled(
        notifier: NotificationManagerCompat, builder: NotificationCompat.Builder, group: String, id: Int, summaryId: Int,
    ) {
        builder.setGroup(group).setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
        try {
            notifier.notify(id, builder.build())
            notifier.notify(summaryId, builder.setGroupSummary(true).build())
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted; nothing to show.
        }
    }

    /** Posts the reminder for a single prayer [hour]. */
    fun showHour(context: Context, hour: Hour) {
        val notifier = NotificationManagerCompat.from(context)
        if (!notifier.areNotificationsEnabled()) return

        val id = HOUR_NOTIFICATION_ID_BASE + hour.ordinal
        val builder = NotificationCompat.Builder(context, HOURS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_section_feasts)
            .setContentTitle(context.getString(hour.label))
            .setContentText(context.getString(hour.verseOn(LocalDate.now())))
            .setContentIntent(openPage(context, HoursActivity.intent(context, hour), id))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        notifyUnbundled(notifier, builder, "$HOURS_CHANNEL_ID.${hour.name}", id, HOUR_SUMMARY_ID_BASE + hour.ordinal)
    }

    /** [index] keeps each item's intent distinct. */
    private fun openItemPendingIntent(context: Context, item: CatalogListItem, index: Int): PendingIntent? =
        openPage(context, CatalogDetailActivity.intent(context, item.id, item.name), FOLLOW_ITEM_REQUEST_BASE + index)

    /** Opens a page inside the app, with the app behind it for Back. */
    private fun openPage(context: Context, page: Intent, requestCode: Int): PendingIntent? =
        TaskStackBuilder.create(context)
            .addNextIntentWithParentStack(page)
            .getPendingIntent(requestCode, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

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
}
