package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthocalParser
import app.patinaandpolish.simplyorthodox.data.Reading
import app.patinaandpolish.simplyorthodox.data.Verse
import app.patinaandpolish.simplyorthodox.data.label
import app.patinaandpolish.simplyorthodox.data.paragraphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTest {

    private fun verse(book: String, chapter: Int, number: Int, start: Boolean = false) =
        Verse(book, chapter, number, "$chapter.$number", start)

    private fun Reading.numbers() = paragraphs().map { paragraph -> paragraph.map { it.number } }

    private fun reading(vararg passage: Verse, source: String = "Epistle", description: String = "") =
        Reading(source, "Hebrews 7.26-8.2", "Heb 7.26-8.2", description, passage.toList())

    @Test
    fun parsesThePassage() {
        val reading = OrthocalParser.parse(
            """{"readings":[{"source":"Epistle","description":"St Basil","display":"Hebrews 7.26-8.2","passage":[
                {"book":"HEB","chapter":7,"verse":26,"content":"For such","paragraph_start":false},
                {"book":"HEB","chapter":8,"verse":1,"content":"Now of","paragraph_start":true}]}]}""",
        ).readings.single()
        assertEquals("St Basil", reading.description)
        assertEquals(
            listOf(Verse("HEB", 7, 26, "For such", false), Verse("HEB", 8, 1, "Now of", true)), reading.passage,
        )
    }

    /** Some composites are a modern translation we may not show. They come with no book. */
    @Test
    fun leavesOutAPassageWithNoBook() {
        val reading = OrthocalParser.parse(
            """{"readings":[{"source":"Vespers","display":"Composite 1 - Genesis 17","passage":[
                {"book":"","chapter":1,"verse":1,"content":"Copyrighted","paragraph_start":true}]}]}""",
        ).readings.single()
        assertEquals("Composite 1 - Genesis 17", reading.display)
        assertEquals(emptyList<Verse>(), reading.passage)
        assertTrue(reading.copyrighted)
    }

    @Test
    fun aMonthsReadingsHaveNoPassage() {
        val day = OrthocalParser.parse("""{"readings":[{"source":"Gospel","display":"John 1.1-17","passage":null}]}""")
        assertEquals(emptyList<Verse>(), day.readings.single().passage)
        assertFalse(day.readings.single().copyrighted) // missing, not withheld
    }

    @Test
    fun numbersNameTheChapterWhenItChanges() {
        val reading = reading(
            verse("HEB", 7, 26), verse("HEB", 7, 27), verse("HEB", 8, 1, start = true), verse("HEB", 8, 2),
        )
        assertEquals(listOf(listOf("7.26", "27"), listOf("8.1", "2")), reading.numbers())
    }

    /** Holy Thursday's Gospel goes from Matthew to John and back, and stays in that order. */
    @Test
    fun aPassageFromSeveralBooksNamesEachInItsOwnParagraph() {
        val reading = reading(
            verse("MAT", 26, 20), verse("JHN", 13, 3), verse("JHN", 13, 4), verse("MAT", 26, 21),
        )
        assertEquals(
            listOf(listOf("Matthew 26.20"), listOf("John 13.3", "4"), listOf("Matthew 26.21")), reading.numbers(),
        )
    }

    @Test
    fun labelTellsRepeatedReadingsApart() {
        assertEquals("Epistle (St Basil)", reading(description = "St Basil").label)
        assertEquals("Epistle", reading().label)
        assertEquals("", reading(source = "").label)
    }
}
