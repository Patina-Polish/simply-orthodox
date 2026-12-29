package app.patinaandpolish.simplyorthodox.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Schedules widget refreshes via WorkManager. Two jobs cover the cases the
 * 3-hour system update can't:
 *
 *  - **Daily refresh**: fires shortly after local midnight so the new day's
 *    data appears promptly. Because it carries a network constraint, if the
 *    device is offline at midnight (e.g. airplane mode) the job is held and
 *    runs the instant connectivity returns — even days later.
 *  - **Retry**: enqueued whenever a fetch fails; runs as soon as the network
 *    is back so a transient outage recovers without waiting for the next tick.
 */
object RefreshScheduler {

    private const val DAILY_WORK = "ortho_daily_refresh"
    private const val RETRY_WORK = "ortho_retry_refresh"
    private const val NOW_WORK = "ortho_refresh_now"

    /** A minute past midnight, so the local date has definitely rolled over. */
    private const val MIDNIGHT_BUFFER_MS = 60_000L

    fun scheduleDailyRefresh(context: Context, now: Calendar = Calendar.getInstance()) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInitialDelay(nextMidnightDelayMillis(now), TimeUnit.MILLISECONDS)
            .setConstraints(networkConstraints())
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_DAILY to true))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DAILY_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Refreshes the widgets right now (no constraints). Used after a config
     * change: WorkManager guarantees it runs even though the settings activity
     * is finishing and the app is heading to the background.
     */
    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_DAILY to false))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun scheduleRetryOnConnectivity(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setConstraints(networkConstraints())
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_DAILY to false))
            .build()
        // KEEP: don't pile up duplicate retries if several widgets fail at once.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(RETRY_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).apply {
            cancelUniqueWork(DAILY_WORK)
            cancelUniqueWork(RETRY_WORK)
        }
    }

    private fun networkConstraints() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Milliseconds from [now] until just after the next local midnight. */
    fun nextMidnightDelayMillis(now: Calendar): Long {
        val nextMidnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return nextMidnight.timeInMillis - now.timeInMillis + MIDNIGHT_BUFFER_MS
    }
}
