package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Saves each widget's [WidgetConfig] as one JSON value, keyed by its app-widget id. */
object WidgetPreferences {

    private const val PREFS_NAME = "app.patinaandpolish.simplyorthodox.WidgetPreferences"

    /** Compose state, so a widget that is still composed redraws when settings are saved. */
    private var saves by mutableIntStateOf(0)

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        context.prefs().edit().putString(key(widgetId), config.toJson()).apply()
        saves++
    }

    /** The widget's saved settings. If it has none, the defaults on the app's calendar. */
    fun load(context: Context, widgetId: Int): WidgetConfig {
        saves // read so that compositions calling this follow it
        return context.prefs().getString(key(widgetId), null)?.let(WidgetConfig::fromJson) 
            ?: WidgetConfig(useJulian = OrthoRepository.create(context).useJulian)
    }

    /** Call after the app's calendar changes: widgets with nothing saved follow it. */
    fun onAppCalendarChanged() {
        saves++
    }

    /** True if this widget has been configured and saved before (i.e. it's an edit). */
    fun exists(context: Context, widgetId: Int): Boolean = context.prefs().contains(key(widgetId))

    fun delete(context: Context, widgetId: Int) {
        context.prefs().edit().remove(key(widgetId)).apply()
    }

    private fun key(widgetId: Int) = "widget_$widgetId"

    private fun Context.prefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
