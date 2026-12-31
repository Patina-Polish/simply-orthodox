package app.patinaandpolish.simplyorthodox.widget

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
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
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthoRepository
import app.patinaandpolish.simplyorthodox.data.WidgetPreferences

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

        // Fetch the day's data (cache-first) before the first render. The calendar
        // choice is the only config that affects the fetch.
        val firstDay = loadDay(context, WidgetPreferences.load(context, appWidgetId).useJulian)

        provideContent {
            // Glance keeps this composition alive for a while after a render, and an
            // update in that time doesn't run provideGlance again. So settings have to be
            // read here, and the day has to follow the calendar choice and each refresh.
            val config = WidgetPreferences.load(context, appWidgetId)
            val day by produceState(firstDay, config.useJulian, refreshes) {
                value = loadDay(context, config.useJulian)
            }
            OrthoWidgetContent(
                config = config,
                day = day,
                onClick = GlanceModifier.clickable(actionRunCallback<RefreshAction>()),
            )
        }
    }

    private suspend fun loadDay(context: Context, useJulian: Boolean): OrthoDay? {
        val day = OrthoRepository.create(context).load(useJulian = useJulian)
        if (day == null) RefreshScheduler.scheduleRetryOnConnectivity(context)
        return day
    }

    companion object {
        /** Compose state, so a widget that is still composed loads its day again. */
        private var refreshes by mutableIntStateOf(0)

        /** Call before an update that may need another day: a new date, or a retry. */
        fun reloadDay() {
            refreshes++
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
        OrthoGlanceWidget.reloadDay()
        OrthoGlanceWidget().update(context, glanceId)
    }
}
