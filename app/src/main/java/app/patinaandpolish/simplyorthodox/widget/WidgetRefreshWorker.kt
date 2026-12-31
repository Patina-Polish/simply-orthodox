package app.patinaandpolish.simplyorthodox.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences

/**
 * Background job that refreshes all widgets. Runs only when connected (enforced
 * by the scheduling constraints), so reaching here means a network is available.
 *
 * It pre-warms the cache for each calendar in use (so it knows whether the fetch
 * succeeded) and then asks Glance to re-render from that cache.
 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val allSucceeded = refreshAll(applicationContext)
        val isDaily = inputData.getBoolean(KEY_DAILY, false)

        return if (allSucceeded) {
            if (isDaily) RefreshScheduler.scheduleDailyRefresh(applicationContext)
            Result.success()
        } else {
            Result.retry()
        }
    }

    private suspend fun refreshAll(context: Context): Boolean {
        val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(
            ComponentName(context, OrthoGlanceWidgetReceiver::class.java)
        )
        val calendars = ids.map { WidgetPreferences.load(context, it).useJulian }.toSet()
        val repository = OrthoRepository.create(context)

        // Load them all, even if one fails.
        val days = calendars.map { useJulian -> repository.load(useJulian = useJulian) }

        // Re-render every widget from the (now warm) cache.
        OrthoGlanceWidget.reloadDay()
        OrthoGlanceWidget().updateAll(context)
        return days.none { it == null }
    }

    companion object {
        const val KEY_DAILY = "is_daily"
    }
}
