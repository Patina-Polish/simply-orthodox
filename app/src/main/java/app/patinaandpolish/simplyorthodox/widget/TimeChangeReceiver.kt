package app.patinaandpolish.simplyorthodox.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.patinaandpolish.simplyorthodox.notify.Reminders

/**
 * Reacts to the system clock or time zone changing — most importantly when a
 * phone auto-updates its time zone after a flight. It recomputes the midnight
 * schedule for the new zone, re-arms the reminders and refreshes the widgets right away (as soon as
 * the network allows), so crossing time zones doesn't leave stale data.
 */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RefreshScheduler.scheduleDailyRefresh(context)
        RefreshScheduler.scheduleRetryOnConnectivity(context)
        Reminders.create(context).rearmAll()
    }
}
