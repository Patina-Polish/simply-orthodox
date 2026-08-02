package com.lilott8apps.simpleorthodoxy.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * Broadcast receiver that hosts [OrthoGlanceWidget] and starts/stops the
 * scheduled refresh work as widgets are added and removed.
 */
class OrthoGlanceWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = OrthoGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshScheduler.scheduleDailyRefresh(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        RefreshScheduler.cancelAll(context)
    }
}
