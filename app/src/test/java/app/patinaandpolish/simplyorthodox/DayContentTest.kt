package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.DateStyle
import app.patinaandpolish.simplyorthodox.data.DaySection
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.Reading
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.celebration
import app.patinaandpolish.simplyorthodox.data.headline
import app.patinaandpolish.simplyorthodox.data.homeSections
import app.patinaandpolish.simplyorthodox.data.julianDate
import app.patinaandpolish.simplyorthodox.data.sections
import app.patinaandpolish.simplyorthodox.data.title
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DayContentTest {

    private fun sampleDay() = OrthoDay(
        year = 2026,
        month = 6,
        day = 18,
        weekday = 4, // Thursday
        tone = 1,
        titles = listOf("Thursday of the 3rd week after Pentecost"),
        summaryTitle = "Martyr Leontius and Companions",
        feastLevelDescription = "Liturgy",
        feasts = emptyList(),
        fastLevelDesc = "Apostles Fast",
        fastExceptionDesc = "Wine and Oil are Allowed",
        saints = listOf("Martyr Leontius", "Venerable Leonty of Optina"),
        readings = listOf(
            Reading("Epistle", "Romans 8.22-27", "Rom 8.22-27"),
            Reading("Gospel", "Matthew 10.23-31", "Matt 10.23-31"),
        ),
    )

    @Test
    fun titleCombinesDateAndLabelInTheChosenStyle() {
        fun titleFor(style: DateStyle) = sampleDay().title(style, Locale.US)

        assertEquals("Thursday, June 18, 2026 — Martyr Leontius and Companions", titleFor(DateStyle.FULL))
        assertEquals("June 18, 2026 — Martyr Leontius and Companions", titleFor(DateStyle.LONG))
        assertEquals("Jun 18, 2026 — Martyr Leontius and Companions", titleFor(DateStyle.MEDIUM))
        assertEquals("18/06/26 — Martyr Leontius and Companions", titleFor(DateStyle.SHORT))
        assertEquals("Martyr Leontius and Companions", titleFor(DateStyle.NONE))
    }

    @Test
    fun aJulianDateKeepsItsOwnWeekday() {
        // December 31 Julian is Wednesday, January 13 Gregorian.
        val day = sampleDay().copy(year = 2026, month = 12, day = 31, weekday = 3)
        assertEquals(
            "Wednesday, December 31, 2026 — Martyr Leontius and Companions",
            day.title(DateStyle.FULL, Locale.US),
        )
    }

    @Test
    fun onlyAJulianDayHasAJulianDate() {
        val day = sampleDay().copy(year = 2026, month = 12, day = 31, weekday = 3)
        assertEquals("December 31, 2026", day.julianDate(LocalDate.of(2027, 1, 13), Locale.US))
        assertEquals(null, sampleDay().julianDate(LocalDate.of(2026, 6, 18), Locale.US))
    }

    @Test
    fun titleIsBlankWithoutDateOrLabel() {
        val bare = sampleDay().copy(summaryTitle = null, titles = emptyList())
        assertEquals("", bare.title(DateStyle.NONE, Locale.US))
    }

    @Test
    fun celebrationIsOnlyWhatNothingElseOnHomeShows() {
        val day = sampleDay().copy(feasts = listOf("Feast A"), saints = listOf("St B"))
        assertEquals("Martyr C\nSt D", day.copy(summaryTitle = "Feast A; Martyr C; St B; St D").celebration)
        assertEquals(null, day.copy(summaryTitle = "Feast A; St B").celebration)
        assertEquals(null, day.copy(summaryTitle = day.titles.first()).celebration)
        assertEquals(null, day.copy(summaryTitle = null).celebration)
    }

    @Test
    fun headlineDropsTheWeekdayOnlyBeforeANumberedWeek() {
        fun headline(title: String) = sampleDay().copy(titles = listOf(title)).headline

        assertEquals("31st week after Pentecost", headline("Monday of the 31st week after Pentecost"))
        assertEquals("First Week of Lent", headline("Tuesday of the First Week of Lent"))
        // Without its weekday, this Monday would claim to be a Sunday.
        for (name in listOf(
            "Monday of the 2nd Sunday of Pascha", "Sunday of the Prodigal Son",
            "Monday of Meatfare", "30th Sunday after Pentecost", "Bright Monday",
        )) assertEquals(name, headline(name))
    }

    @Test
    fun homeLeadsWithWhatIsCelebrated() {
        fun order(day: OrthoDay) = day.homeSections().map { it.kind }

        assertEquals(
            listOf(SectionKind.FEASTS, SectionKind.SAINTS, SectionKind.FASTING, SectionKind.READINGS),
            order(sampleDay().copy(feasts = listOf("Nativity of Christ"))),
        )
        // Only a service level, no feast: last.
        assertEquals(
            listOf(SectionKind.SAINTS, SectionKind.FASTING, SectionKind.READINGS, SectionKind.FEASTS),
            order(sampleDay().copy(feastLevelDescription = "Red cross (polyeleos typikon symbol)")),
        )
    }

    @Test
    fun sectionsKeepTheirItemsAsSeparateLines() {
        assertEquals(
            listOf(
                DaySection(SectionKind.FASTING, listOf("Apostles Fast — Wine and Oil are Allowed")),
                DaySection(SectionKind.SAINTS, listOf("Martyr Leontius", "Venerable Leonty of Optina")),
                DaySection(SectionKind.READINGS, listOf("Epistle: Romans 8.22-27", "Gospel: Matthew 10.23-31")),
            ),
            sampleDay().sections(),
        )
    }

    @Test
    fun onlySaintsAreBulletedWhenStacked() {
        val stacked = sampleDay().sections().associate { it.kind to it.stacked }
        assertEquals("• Martyr Leontius\n• Venerable Leonty of Optina", stacked[SectionKind.SAINTS])
        assertEquals("Epistle: Romans 8.22-27\nGospel: Matthew 10.23-31", stacked[SectionKind.READINGS])
    }

    @Test
    fun oneLineHasNoBullets() {
        val saints = sampleDay().sections().first { it.kind == SectionKind.SAINTS }
        assertEquals("Martyr Leontius · Venerable Leonty of Optina", saints.oneLine)
    }

    @Test
    fun feastsNameTheServiceInPlainWords() {
        fun feasts(level: String, vararg names: String) = sampleDay()
            .copy(feastLevelDescription = level, feasts = names.toList())
            .sections().firstOrNull { it.kind == SectionKind.FEASTS }?.lines

        assertEquals(null, feasts("No Memory"))
        assertEquals(null, feasts("Liturgy")) // an ordinary day
        assertEquals(listOf("Polyeleos"), feasts("Red cross (polyeleos typikon symbol)"))
        assertEquals(listOf("Great feast of the Lord", "Theophany"), feasts("Major feast Lord", "Theophany"))
        // Orthocal adding a level shouldn't hide it.
        assertEquals(listOf("Something new"), feasts("Something new"))
        assertEquals(listOf("Theophany"), feasts("Theophany", "Theophany"))
    }

    @Test
    fun sectionsWithoutDataAreSkipped() {
        val bare = sampleDay().copy(
            fastLevelDesc = null,
            fastExceptionDesc = null,
            saints = emptyList(),
            feasts = emptyList(),
            feastLevelDescription = null,
            readings = emptyList(),
        )
        assertEquals(emptyList<DaySection>(), bare.sections())
    }
}
