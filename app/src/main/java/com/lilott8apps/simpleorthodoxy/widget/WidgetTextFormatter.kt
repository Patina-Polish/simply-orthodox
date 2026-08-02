package com.lilott8apps.simpleorthodoxy.widget

import com.lilott8apps.simpleorthodoxy.data.DateStyle
import com.lilott8apps.simpleorthodoxy.data.OrthoDay
import com.lilott8apps.simpleorthodoxy.data.WidgetConfig
import java.text.DateFormat
import java.util.Calendar
import java.util.Locale

/** The kind of content a section holds; used to pick its icon and row. */
enum class SectionType { FASTING, FEASTS, SAINTS, READINGS }

/** A titled block of text rendered in the widget body. */
data class WidgetSection(val type: SectionType, val header: String, val body: String)

/** The fully rendered, display-ready content for a widget. */
data class WidgetContent(
    val title: String,
    val sections: List<WidgetSection>,
) {
    val isEmpty: Boolean get() = sections.isEmpty()

    /** Flattens the content into a single string (used for the collapsed text view). */
    fun toPlainText(): String {
        val builder = StringBuilder()
        for ((index, section) in sections.withIndex()) {
            if (index > 0) builder.append("\n\n")
            builder.append(section.header).append('\n').append(section.body)
        }
        return builder.toString()
    }
}

/**
 * Turns an [OrthoDay] plus a [WidgetConfig] into display-ready text. Pure logic,
 * with no Android dependencies, so the formatting rules are unit testable.
 */
object WidgetTextFormatter {

    fun format(
        day: OrthoDay,
        config: WidgetConfig,
        locale: Locale = Locale.getDefault(),
    ): WidgetContent {
        val sections = mutableListOf<WidgetSection>()

        if (config.showFasting) {
            fastingText(day)?.let { sections.add(WidgetSection(SectionType.FASTING, "Fasting", it)) }
        }
        if (config.showFeasts) {
            feastsText(day)?.let { sections.add(WidgetSection(SectionType.FEASTS, "Feasts", it)) }
        }
        if (config.showSaints) {
            saintsText(day)?.let {
                sections.add(WidgetSection(SectionType.SAINTS, "Commemorations", it))
            }
        }
        if (config.showReadings) {
            readingsText(day)?.let {
                sections.add(WidgetSection(SectionType.READINGS, "Readings", it))
            }
        }

        return WidgetContent(
            title = titleText(day, config.dateStyle, locale),
            sections = sections,
        )
    }

    /** Builds the header line: date (per [style]) and/or the day's label. */
    fun titleText(day: OrthoDay, style: DateStyle, locale: Locale = Locale.getDefault()): String {
        val date = formatDate(day, style, locale)
        val label = day.summaryTitle?.takeIf { it.isNotBlank() }
            ?: day.titles.firstOrNull()
        return when {
            date != null && label != null -> "$date — $label"
            date != null -> date
            label != null -> label
            else -> ""
        }
    }

    private fun formatDate(day: OrthoDay, style: DateStyle, locale: Locale): String? {
        if (style == DateStyle.NONE) return null
        val calendar = Calendar.getInstance(locale).apply {
            clear()
            // Noon avoids any daylight-saving edge effects on the date.
            set(day.year, day.month - 1, day.day, 12, 0, 0)
        }
        return DateFormat.getDateInstance(style.javaStyle, locale).format(calendar.time)
    }

    private fun fastingText(day: OrthoDay): String? {
        val level = day.fastLevelDesc?.takeIf { it.isNotBlank() }
        val exception = day.fastExceptionDesc?.takeIf { it.isNotBlank() }
        return when {
            level != null && exception != null -> "$level — $exception"
            level != null -> level
            exception != null -> exception
            else -> null
        }
    }

    private fun feastsText(day: OrthoDay): String? {
        val parts = mutableListOf<String>()
        day.feastLevelDescription
            ?.takeIf { it.isNotBlank() && !it.equals("no memory", ignoreCase = true) }
            ?.let { parts.add(it) }
        parts.addAll(day.feasts)
        return parts.distinct().takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun saintsText(day: OrthoDay): String? =
        day.saints.takeIf { it.isNotEmpty() }?.joinToString("\n") { "• $it" }

    private fun readingsText(day: OrthoDay): String? =
        day.readings.takeIf { it.isNotEmpty() }?.joinToString("\n") { reading ->
            val source = reading.source.takeIf { it.isNotBlank() }
            if (source != null) "$source: ${reading.display}" else reading.display
        }
}
