package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.data.OrthoDay
import com.lilott8apps.simpleorthodoxy.data.Reading
import com.lilott8apps.simpleorthodoxy.data.WidgetConfig
import com.lilott8apps.simpleorthodoxy.data.DateStyle
import com.lilott8apps.simpleorthodoxy.widget.SectionType
import com.lilott8apps.simpleorthodoxy.widget.WidgetTextFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetTextFormatterTest {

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
    fun titleCombinesWeekdayDateAndSummary() {
        val content = WidgetTextFormatter.format(sampleDay(), WidgetConfig(), Locale.US)
        assertEquals(
            "Thursday, June 18, 2026 — Martyr Leontius and Companions",
            content.title,
        )
    }

    @Test
    fun dateStyleControlsTheDatePortion() {
        fun titleFor(style: DateStyle) =
            WidgetTextFormatter.format(sampleDay(), WidgetConfig(dateStyle = style), Locale.US).title

        assertEquals("June 18, 2026 — Martyr Leontius and Companions", titleFor(DateStyle.LONG))
        assertEquals("Jun 18, 2026 — Martyr Leontius and Companions", titleFor(DateStyle.MEDIUM))
        assertEquals("6/18/26 — Martyr Leontius and Companions", titleFor(DateStyle.SHORT))
    }

    @Test
    fun noneDateStyleKeepsOnlyTheLabel() {
        val content =
            WidgetTextFormatter.format(sampleDay(), WidgetConfig(dateStyle = DateStyle.NONE), Locale.US)
        assertEquals("Martyr Leontius and Companions", content.title)
    }

    @Test
    fun noneDateWithoutLabelIsBlank() {
        val bare = sampleDay().copy(summaryTitle = null, titles = emptyList())
        val content =
            WidgetTextFormatter.format(bare, WidgetConfig(dateStyle = DateStyle.NONE), Locale.US)
        assertEquals("", content.title)
    }

    @Test
    fun allSectionsShownByDefault() {
        val content = WidgetTextFormatter.format(sampleDay(), WidgetConfig())
        val headers = content.sections.map { it.header }
        assertEquals(listOf("Fasting", "Feasts", "Commemorations", "Readings"), headers)
    }

    @Test
    fun sectionsCarryTheirType() {
        val content = WidgetTextFormatter.format(sampleDay(), WidgetConfig())
        assertEquals(
            listOf(
                SectionType.FASTING,
                SectionType.FEASTS,
                SectionType.SAINTS,
                SectionType.READINGS,
            ),
            content.sections.map { it.type },
        )
    }

    @Test
    fun fastingCombinesLevelAndException() {
        val content = WidgetTextFormatter.format(sampleDay(), WidgetConfig())
        val fasting = content.sections.first { it.header == "Fasting" }
        assertEquals("Apostles Fast — Wine and Oil are Allowed", fasting.body)
    }

    @Test
    fun readingsIncludeSourceAndReference() {
        val content = WidgetTextFormatter.format(sampleDay(), WidgetConfig())
        val readings = content.sections.first { it.header == "Readings" }
        assertEquals("Epistle: Romans 8.22-27\nGospel: Matthew 10.23-31", readings.body)
    }

    @Test
    fun disabledSectionsAreOmitted() {
        val config = WidgetConfig(
            showFasting = true,
            showFeasts = false,
            showSaints = false,
            showReadings = false,
        )
        val content = WidgetTextFormatter.format(sampleDay(), config)
        assertEquals(listOf("Fasting"), content.sections.map { it.header })
        assertFalse(content.isEmpty)
    }

    @Test
    fun emptyWhenNothingSelectedOrAvailable() {
        val config = WidgetConfig(
            showFasting = false,
            showFeasts = false,
            showSaints = false,
            showReadings = false,
        )
        val content = WidgetTextFormatter.format(sampleDay(), config)
        assertTrue(content.isEmpty)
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
        val content = WidgetTextFormatter.format(bare, WidgetConfig())
        assertTrue(content.isEmpty)
    }
}
