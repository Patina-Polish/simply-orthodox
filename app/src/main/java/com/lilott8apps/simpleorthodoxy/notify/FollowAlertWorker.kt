package com.lilott8apps.simpleorthodoxy.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lilott8apps.simpleorthodoxy.data.FollowPreferences
import com.lilott8apps.simpleorthodoxy.data.OrthoRepository
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Daily: loads today's commemorations and the user's follows, matches them by
 * name ([FollowMatcher]), and posts a single alert for any followed item being
 * commemorated. Reschedules tomorrow's check regardless, so the chain continues
 * even when offline or when there's nothing to report today.
 */
class FollowAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (FollowPreferences.alertsEnabled(context)) {
            try {
                val followedIds = FollowPreferences.all(context)
                if (followedIds.isNotEmpty()) {
                    val matched = withContext(Dispatchers.IO) {
                        val followed = CatalogDatabase.create(context).catalogDao()
                            .namesByIds(followedIds)
                        val day = OrthoRepository.create(context).loadToday(useJulian = false)
                        FollowMatcher.commemoratedToday(followed, day)
                    }
                    OrthoNotifications.showFollowAlert(context, matched.map { it.name })
                }
            } catch (e: Exception) {
                // Skip today's alert; tomorrow's is still scheduled below.
            }
            FollowAlertScheduler.reschedule(context)
        }
        return Result.success()
    }
}
