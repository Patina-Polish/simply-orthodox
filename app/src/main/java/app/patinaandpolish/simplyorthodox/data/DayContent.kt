package app.patinaandpolish.simplyorthodox.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.patinaandpolish.simplyorthodox.R
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

/** The kinds of content a day can have, in display order. */
enum class SectionKind(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    FASTING(R.string.section_fasting, R.drawable.ic_section_fasting),
    FEASTS(R.string.section_feasts, R.drawable.ic_section_feasts),
    SAINTS(R.string.section_saints, R.drawable.ic_section_saints),
    READINGS(R.string.section_readings, R.drawable.ic_section_readings),
}

/** One item of a section. The [reading] or [fast] it's about is there for more than [text] says. */
data class DayLine(val text: String, val reading: Reading? = null, val fast: Fast? = null)

/** One kind of content for a day: at least one line, one item each. Readings keep the day's order. */
data class DaySection(val kind: SectionKind, val lines: List<DayLine>) {

    /** One item per line, for the widget and Home. */
    val stacked: String
        get() = lines.joinToString("\n") { if (kind == SectionKind.SAINTS) "• ${it.text}" else it.text }

    /** Everything on a single line, for the notification. */
    val oneLine: String get() = lines.joinToString(" · ") { it.text }
}

/** Everything the day has to show; kinds with nothing are left out. */
fun OrthoDay.sections(): List<DaySection> =
    SectionKind.entries.map { DaySection(it, lines(it)) }.filter { it.lines.isNotEmpty() }

/**
 * [sections] for Home, led by what the day celebrates. Feasts go last when there is no
 * feast, only a level of service.
 */
fun OrthoDay.homeSections(): List<DaySection> = sections().sortedBy {
    when (it.kind) {
        SectionKind.FEASTS -> if (feasts.isEmpty()) 2 else 0
        SectionKind.SAINTS -> 0
        SectionKind.FASTING, SectionKind.READINGS -> 1
    }
}

/**
 * The day as plain text to send to someone, in Home's order: [heading] is the date,
 * [sectionTitle] a section's name, [fastText] the Fasting card's wording.
 */
fun OrthoDay.asText(
    heading: String,
    sectionTitle: (SectionKind) -> String,
    fastText: (DayLine) -> String,
): String {
    val top = listOfNotNull(heading, headline, celebration).filter { it.isNotBlank() }.joinToString("\n")
    val cards = homeSections().map {
        val body = if (it.kind == SectionKind.FASTING) fastText(it.lines.first()) else it.stacked
        sectionTitle(it.kind) + "\n" + body
    }
    return (listOf(top) + cards).joinToString("\n\n")
}

private fun OrthoDay.lines(kind: SectionKind): List<DayLine> = when (kind) {
    SectionKind.FASTING -> listOfNotNull(fastLevelDesc, fastExceptionDesc)
        .filter { it.isNotBlank() }
        .joinToString(" — ")
        .let { if (it.isEmpty()) emptyList() else listOf(DayLine(it, fast = fast)) }

    SectionKind.FEASTS -> {
        val level = feastLevelDescription.orEmpty()
        (listOf(SERVICES.getOrDefault(level.lowercase(), level)) + feasts)
            .filter { it.isNotBlank() }.distinct().map { DayLine(it) }
    }

    SectionKind.SAINTS -> saints.map { DayLine(it) }

    SectionKind.READINGS -> readings.map {
        DayLine(listOf(it.label, it.display).filter(String::isNotBlank).joinToString(": "), reading = it)
    }
}

/** Orthocal's names for the day's rank, in plain words; blank for an ordinary day. */
private val SERVICES = mapOf(
    "no memory" to "",
    "liturgy" to "",
    "presanctified" to "Presanctified Liturgy",
    "black squigg (6-stich typikon symbol)" to "Six-stichera service",
    "red squigg (doxology typikon symbol)" to "Great Doxology",
    "red cross (polyeleos typikon symbol)" to "Polyeleos",
    "red cross half-circle (vigil typikon symbol)" to "All-night vigil",
    "red cross circle (great feast typikon symbol)" to "Great feast",
    "major feast theotokos" to "Great feast of the Theotokos",
    "major feast lord" to "Great feast of the Lord",
)

/** The date in the given [style] and the day's label, or whichever of them there is. */
fun OrthoDay.title(style: DateStyle, locale: Locale = Locale.getDefault()): String {
    val label = summaryTitle?.takeIf { it.isNotBlank() } ?: titles.firstOrNull()
    return listOfNotNull(formattedDate(style, locale), label).joinToString(" — ")
}

/** "Monday of the " before a numbered week, but not before "2nd Sunday of Pascha". */
private val WEEKDAY_OF_WEEK = Regex("^\\w+day of the (?=\\w+ week )", RegexOption.IGNORE_CASE)

/** The day's name for Home, without the weekday when the date above already covers it. */
val OrthoDay.headline: String
    get() = titles.joinToString("\n") { it.replace(WEEKDAY_OF_WEEK, "") }

/**
 * What the day celebrates that neither its name nor its feasts and saints already say,
 * one per line. Usually nothing, so null.
 */
val OrthoDay.celebration: String?
    get() {
        val shown = titles + feasts + saints
        return summaryTitle?.takeIf { it !in shown }
            ?.split("; ")?.filter { it !in shown }
            ?.joinToString("\n")?.ifBlank { null }
    }

private fun OrthoDay.formattedDate(style: DateStyle, locale: Locale): String? {
    if (style == DateStyle.NONE) return null
    val calendar = Calendar.getInstance(locale)
    fun setDate() {
        calendar.clear()
        // Noon avoids any daylight-saving edge effects on the date.
        calendar.set(year, month - 1, day, 12, 0, 0)
    }
    setDate()
    // A Julian date falls on another weekday than the same date in Gregorian.
    if (calendar is GregorianCalendar && calendar[Calendar.DAY_OF_WEEK] - 1 != weekday) {
        calendar.gregorianChange = Date(Long.MAX_VALUE) // never: Julian throughout
        setDate()
    }
    // Day first everywhere: US English would otherwise put the month first.
    val format = if (style == DateStyle.SHORT) SimpleDateFormat("dd/MM/yy", locale)
    else DateFormat.getDateInstance(style.javaStyle, locale)
    format.calendar = calendar
    return format.format(calendar.time)
}
