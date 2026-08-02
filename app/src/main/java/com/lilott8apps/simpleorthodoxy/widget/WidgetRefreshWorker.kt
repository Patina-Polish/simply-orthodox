package com.lilott8apps.simpleorthodoxy.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lilott8apps.simpleorthodoxy.data.OrthoRepository
import com.lilott8apps.simpleorthodoxy.data.WidgetPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

        var allSucceeded = true
        withContext(Dispatchers.IO) {
            for (useJulian in calendars) {
                try {
                    repository.loadToday(useJulian)
                } catch (e: Exception) {
                    allSucceeded = false
                }
            }
        }

        // Re-render every widget from the (now warm) cache.
        OrthoGlanceWidget().updateAll(context)
        return allSucceeded
    }

    companion object {
        const val KEY_DAILY = "is_daily"
    }
}
