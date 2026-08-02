package com.lilott8apps.simpleorthodoxy.data

import java.text.DateFormat

/**
 * How the date is rendered in the header. Values mirror [DateFormat] styles
 * (locale-aware), plus an option to omit the date entirely.
 *
 * Example output (en-US, June 18 2026):
 *  - FULL:   "Thursday, June 18, 2026"
 *  - LONG:   "June 18, 2026"
 *  - MEDIUM: "Jun 18, 2026"
 *  - SHORT:  "6/18/26"
 *  - NONE:   (no date)
 */
enum class DateStyle(val javaStyle: Int) {
    FULL(DateFormat.FULL),
    LONG(DateFormat.LONG),
    MEDIUM(DateFormat.MEDIUM),
    SHORT(DateFormat.SHORT),
    NONE(-1);

    companion object {
        fun fromName(name: String?): DateStyle =
            entries.firstOrNull { it.name == name } ?: FULL
    }
}

/** Relative text size for the widget. */
enum class FontScale(val multiplier: Float) {
    SMALL(0.85f),
    MEDIUM(1.0f),
    LARGE(1.25f);

    companion object {
        fun fromName(name: String?): FontScale =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

/** Appearance of the widget background/text. */
enum class WidgetTheme {
    /** Follow the system day/night setting (uses Material You dynamic colors). */
    SYSTEM,
    LIGHT,
    DARK,

    /** No background at all; text uses the system day/night palette. */
    TRANSPARENT;

    companion object {
        fun fromName(name: String?): WidgetTheme =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

/**
 * Per-widget configuration controlling the calendar, appearance, and which
 * sections are rendered. Plain data class so it is trivial to unit test.
 */
data class WidgetConfig(
    val useJulian: Boolean = false,
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    val fontScale: FontScale = FontScale.MEDIUM,
    val showHeader: Boolean = true,
    val dateStyle: DateStyle = DateStyle.FULL,
    val showIcons: Boolean = true,
    val showFasting: Boolean = true,
    val showSaints: Boolean = true,
    val showFeasts: Boolean = true,
    val showReadings: Boolean = true,
) {
    /** True when no body sections would be shown; the UI uses this to warn the user. */
    val showsNothing: Boolean
        get() = !showFasting && !showSaints && !showFeasts && !showReadings
}
