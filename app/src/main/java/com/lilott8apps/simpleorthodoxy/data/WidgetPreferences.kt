package com.lilott8apps.simpleorthodoxy.data

import android.content.Context

/**
 * Persists a [WidgetConfig] per app-widget id using SharedPreferences.
 */
object WidgetPreferences {

    private const val PREFS_NAME = "com.lilott8apps.simpleorthodoxy.WidgetPreferences"
    private const val KEY_JULIAN = "julian_"
    private const val KEY_THEME = "theme_"
    private const val KEY_FONT_SCALE = "font_scale_"
    private const val KEY_HEADER = "header_"
    private const val KEY_DATE_STYLE = "date_style_"
    private const val KEY_ICONS = "icons_"
    private const val KEY_FASTING = "fasting_"
    private const val KEY_SAINTS = "saints_"
    private const val KEY_FEASTS = "feasts_"
    private const val KEY_READINGS = "readings_"

    fun save(context: Context, widgetId: Int, config: WidgetConfig) {
        context.prefs().edit()
            .putBoolean(KEY_JULIAN + widgetId, config.useJulian)
            .putString(KEY_THEME + widgetId, config.theme.name)
            .putString(KEY_FONT_SCALE + widgetId, config.fontScale.name)
            .putBoolean(KEY_HEADER + widgetId, config.showHeader)
            .putString(KEY_DATE_STYLE + widgetId, config.dateStyle.name)
            .putBoolean(KEY_ICONS + widgetId, config.showIcons)
            .putBoolean(KEY_FASTING + widgetId, config.showFasting)
            .putBoolean(KEY_SAINTS + widgetId, config.showSaints)
            .putBoolean(KEY_FEASTS + widgetId, config.showFeasts)
            .putBoolean(KEY_READINGS + widgetId, config.showReadings)
            .apply()
    }

    fun load(context: Context, widgetId: Int): WidgetConfig {
        val prefs = context.prefs()
        val defaults = WidgetConfig()
        return WidgetConfig(
            useJulian = prefs.getBoolean(KEY_JULIAN + widgetId, defaults.useJulian),
            theme = WidgetTheme.fromName(prefs.getString(KEY_THEME + widgetId, null)),
            fontScale = FontScale.fromName(prefs.getString(KEY_FONT_SCALE + widgetId, null)),
            showHeader = prefs.getBoolean(KEY_HEADER + widgetId, defaults.showHeader),
            dateStyle = DateStyle.fromName(prefs.getString(KEY_DATE_STYLE + widgetId, null)),
            showIcons = prefs.getBoolean(KEY_ICONS + widgetId, defaults.showIcons),
            showFasting = prefs.getBoolean(KEY_FASTING + widgetId, defaults.showFasting),
            showSaints = prefs.getBoolean(KEY_SAINTS + widgetId, defaults.showSaints),
            showFeasts = prefs.getBoolean(KEY_FEASTS + widgetId, defaults.showFeasts),
            showReadings = prefs.getBoolean(KEY_READINGS + widgetId, defaults.showReadings),
        )
    }

    /** True if this widget has been configured and saved before (i.e. it's an edit). */
    fun exists(context: Context, widgetId: Int): Boolean =
        context.prefs().contains(KEY_THEME + widgetId)

    fun delete(context: Context, widgetId: Int) {
        context.prefs().edit()
            .remove(KEY_JULIAN + widgetId)
            .remove(KEY_THEME + widgetId)
            .remove(KEY_FONT_SCALE + widgetId)
            .remove(KEY_HEADER + widgetId)
            .remove(KEY_DATE_STYLE + widgetId)
            .remove(KEY_ICONS + widgetId)
            .remove(KEY_FASTING + widgetId)
            .remove(KEY_SAINTS + widgetId)
            .remove(KEY_FEASTS + widgetId)
            .remove(KEY_READINGS + widgetId)
            .apply()
    }

    private fun Context.prefs() =
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
