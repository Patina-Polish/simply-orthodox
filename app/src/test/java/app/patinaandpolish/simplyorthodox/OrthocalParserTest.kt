package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthocalParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies that [OrthocalParser] correctly maps the orthocal.info JSON shape
 * (including its `null` collections) onto the domain model.
 */
class OrthocalParserTest {

    private val sampleJson = """
        {
            "pascha_distance": 67,
            "year": 2026,
            "month": 6,
            "day": 18,
            "weekday": 4,
            "tone": 1,
            "titles": ["Thursday of the 3rd week after Pentecost"],
            "summary_title": "Martyr Leontius and Companions",
            "feast_level": 0,
            "feast_level_description": "Liturgy",
            "feasts": null,
            "fast_level": 3,
            "fast_level_desc": "Apostles Fast",
            "fast_exception": 1,
            "fast_exception_desc": "Wine and Oil are Allowed",
            "saints": ["Martyr Leontius and Companions"],
            "service_notes": null,
            "readings": [
                {
                    "source": "Epistle",
                    "display": "Romans 8.22-27",
                    "short_display": "Rom 8.22-27",
                    "passage": []
                },
                {
                    "source": "Gospel",
                    "display": "Matthew 10.23-31",
                    "short_display": "Matt 10.23-31",
                    "passage": []
                }
            ]
        }
    """.trimIndent()

    @Test
    fun parsesScalarFields() {
        val day = OrthocalParser.parse(sampleJson)
        assertEquals(2026, day.year)
        assertEquals(6, day.month)
        assertEquals(18, day.day)
        assertEquals(4, day.weekday)
        assertEquals(1, day.tone)
        assertEquals("Martyr Leontius and Companions", day.summaryTitle)
        assertEquals("Liturgy", day.feastLevelDescription)
        assertEquals(3, OrthocalParser.parse("""{"feast_level": 3}""").feastLevel)
        assertEquals("Apostles Fast", day.fastLevelDesc)
        assertEquals("Wine and Oil are Allowed", day.fastExceptionDesc)
    }

    @Test
    fun nullCollectionsBecomeEmptyLists() {
        val day = OrthocalParser.parse(sampleJson)
        assertTrue(day.feasts.isEmpty())
    }

    @Test
    fun parsesListsAndReadings() {
        val day = OrthocalParser.parse(sampleJson)
        assertEquals(listOf("Thursday of the 3rd week after Pentecost"), day.titles)
        assertEquals(listOf("Martyr Leontius and Companions"), day.saints)

        assertEquals(2, day.readings.size)
        val epistle = day.readings[0]
        assertEquals("Epistle", epistle.source)
        assertEquals("Romans 8.22-27", epistle.display)
        assertEquals("Rom 8.22-27", epistle.shortDisplay)
    }

    @Test
    fun shortDisplayFallsBackToDisplay() {
        val json = """
            {"year":2026,"month":1,"day":1,"weekday":0,"tone":0,
             "titles":[],"saints":[],"feasts":[],
             "readings":[{"source":"Gospel","display":"John 1.1-17"}]}
        """.trimIndent()
        val day = OrthocalParser.parse(json)
        assertEquals("John 1.1-17", day.readings[0].shortDisplay)
    }
}
