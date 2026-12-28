package com.lilott8apps.simplyorthodox.data

import android.content.Context

/** Saves each widget's [WidgetConfig] as one JSON value, keyed by its app-widget id. */
object WidgetPreferences {

    private const val PREFS_NAME = "com.lilott8apps.simplyorthodox.WidgetPreferences"

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        context.prefs().edit().putString(key(widgetId), config.toJson()).apply()
    }

    /** The widget's saved settings, or the defaults if it has none. */
    fun load(context: Context, widgetId: Int): WidgetConfig =
        context.prefs().getString(key(widgetId), null)?.let(WidgetConfig::fromJson) ?: WidgetConfig()

    /** True if this widget has been configured and saved before (i.e. it's an edit). */
    fun exists(context: Context, widgetId: Int): Boolean = context.prefs().contains(key(widgetId))

    fun delete(context: Context, widgetId: Int) {
        context.prefs().edit().remove(key(widgetId)).apply()
    }

    private fun key(widgetId: Int) = "widget_$widgetId"

    private fun Context.prefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
