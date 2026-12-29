package app.patinaandpolish.simplyorthodox

import android.app.Application
import com.google.android.material.color.DynamicColors
import app.patinaandpolish.simplyorthodox.notify.OrthoNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Applies Material You dynamic color to every activity on supported devices so
 * the app picks up the user's wallpaper-based palette.
 */
class OrthoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
        OrthoNotifications.createChannel(this)
    }

    companion object {
        /** Process-wide scope for fire-and-forget widget updates from UI code. */
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
