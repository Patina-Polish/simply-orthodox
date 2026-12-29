package app.patinaandpolish.simplyorthodox.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.DateFormat

/**
 * How the date is rendered in the header. Values mirror [DateFormat] styles
 * (locale-aware), plus an option to omit the date entirely.
 *
 * Example output (en-US, June 18 2026):
 *  - FULL:   "Thursday, June 18, 2026"
 *  - LONG:   "June 18, 2026"
 *  - MEDIUM: "Jun 18, 2026"
 *  - SHORT:  "18/06/26" (always day first, whatever the locale)
 *  - NONE:   (no date)
 */
enum class DateStyle(val javaStyle: Int) {
    FULL(DateFormat.FULL),
    LONG(DateFormat.LONG),
    MEDIUM(DateFormat.MEDIUM),
    SHORT(DateFormat.SHORT),
    NONE(-1)
}

/** Relative text size for the widget. */
enum class FontScale(val multiplier: Float) {
    SMALL(0.85f),
    MEDIUM(1.0f),
    LARGE(1.25f)
}

/** Appearance of the widget background/text. */
enum class WidgetTheme {
    /** Follow the system day/night setting (uses Material You dynamic colors). */
    SYSTEM,
    LIGHT,
    DARK,

    /** No background at all; text uses the system day/night palette. */
    TRANSPARENT
}

/**
 * One widget's settings: its calendar, appearance, and which sections it shows.
 *
 * Saved as JSON using these property and enum names, so renaming one resets that
 * setting on people's widgets. A new setting only needs a property with a default.
 */
@Serializable
data class WidgetConfig(
    val useJulian: Boolean = false,
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    val fontScale: FontScale = FontScale.MEDIUM,
    val showHeader: Boolean = true,
    val dateStyle: DateStyle = DateStyle.FULL,
    val showIcons: Boolean = true,
    /** Color the icons by [Vestment] instead of the theme. */
    val liturgicalColors: Boolean = false,
    val showFasting: Boolean = true,
    val showSaints: Boolean = true,
    val showFeasts: Boolean = true,
    val showReadings: Boolean = true,
) {
    fun shows(kind: SectionKind): Boolean = when (kind) {
        SectionKind.FASTING -> showFasting
        SectionKind.FEASTS -> showFeasts
        SectionKind.SAINTS -> showSaints
        SectionKind.READINGS -> showReadings
    }

    fun toJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        private val JSON = Json {
            encodeDefaults = true // so changing a default never changes a saved widget
            ignoreUnknownKeys = true // a setting that was removed
            coerceInputValues = true // an enum option that was removed
        }

        /** Anything missing or unreadable in [json] gets its default. */
        fun fromJson(json: String): WidgetConfig = try {
            JSON.decodeFromString(serializer(), json)
        } catch (_: SerializationException) {
            WidgetConfig()
        }
    }
}
