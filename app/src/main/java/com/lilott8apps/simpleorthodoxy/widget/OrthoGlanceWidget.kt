package com.lilott8apps.simpleorthodoxy.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.action.ActionParameters
import com.lilott8apps.simpleorthodoxy.data.OrthoRepository
import com.lilott8apps.simpleorthodoxy.data.WidgetPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Orthodox calendar widget, rendered with Jetpack Glance. Responsive across
 * three size buckets; data is loaded (cache-first) in [provideGlance].
 */
class OrthoGlanceWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(120.dp, 40.dp),   // compact: header + a line or two
            DpSize(180.dp, 110.dp),  // medium
            DpSize(250.dp, 200.dp),  // large: full content incl. readings
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)

        // Fetch the day's data (cache-first). The calendar choice is the only
        // config that affects the fetch.
        val useJulian = WidgetPreferences.load(context, appWidgetId).useJulian
        val day = withContext(Dispatchers.IO) {
            runCatching { OrthoRepository.create(context).loadToday(useJulian) }
        }
        if (day.isFailure) RefreshScheduler.scheduleRetryOnConnectivity(context)

        provideContent {
            // Read the config here so every (re)composition reflects the latest
            // saved settings — this is what makes setting changes take effect.
            val config = WidgetPreferences.load(context, appWidgetId)
            val state = day.fold(
                onSuccess = {
                    WidgetRenderState(config, WidgetTextFormatter.format(it, config), isError = false)
                },
                onFailure = {
                    WidgetRenderState(config, content = null, isError = true)
                },
            )
            OrthoWidgetContent(
                state = state,
                onClick = GlanceModifier.clickable(actionRunCallback<RefreshAction>()),
            )
        }
    }
}

/** Tapping the widget forces a re-render (and a refetch if it was in an error state). */
class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        OrthoGlanceWidget().update(context, glanceId)
    }
}
