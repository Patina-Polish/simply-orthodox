package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.BlockKind
import app.patinaandpolish.simplyorthodox.data.HOUR_SETS
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.HourBlock
import app.patinaandpolish.simplyorthodox.data.HourForm
import app.patinaandpolish.simplyorthodox.data.HourText
import app.patinaandpolish.simplyorthodox.data.Saint
import app.patinaandpolish.simplyorthodox.data.blocks
import app.patinaandpolish.simplyorthodox.data.hourPlan
import app.patinaandpolish.simplyorthodox.data.tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class HourTextTest {

    private val file = HourText.parse(File("src/main/assets/hours.txt").readText())

    @Test
    fun parse_readsKeysAndParagraphs() {
        val texts = HourText.parse("# A comment\n[a]\nOne\n\nTwo\n\n[b]\nThree\n")
        assertEquals("One\n\nTwo", texts["a"])
        assertEquals("Three", texts["b"])
        assertNull(texts["c"])
    }

    @Test
    fun parse_letsKeysShareAText() {
        val texts = HourText.parse("[a b]\nOne")
        assertEquals("One", texts["a"])
        assertEquals("One", texts["b"])
    }

    @Test
    fun parse_refusesARepeatedKeyAndAnEmptyText() {
        assertThrows(IllegalArgumentException::class.java) { HourText.parse("[a]\nOne\n[a]\nTwo") }
        assertThrows(IllegalArgumentException::class.java) { HourText.parse("[a]\n\n[b]\nTwo") }
    }

    @Test
    fun file_hasEveryFixedText() {
        val hours = listOf("first", "third", "sixth", "ninth")
        val fixed = listOf(
            "opening", "heavenly-king", "christ-is-risen", "trisagion", "come-worship", "glory", "both-now",
            "alleluia", "prayer-of-hours", "more-honorable", "ephraim", "ending",
            "paschal.opening", "paschal.resurrection", "paschal.hypakoe", "paschal.kontakion", "paschal.troparia", "paschal.closing",
            "lent.kontakia.first.mtt", "lent.kontakia.first.wf",
            "lent.kontakia.third", "lent.kontakia.sixth", "lent.kontakia.ninth",
        ) + listOf(5, 16, 24, 50, 53, 54, 83, 84, 85, 89, 90, 100).map { "psalm.$it" } +
            listOf("theotokion", "verses", "closing", "lent.verses").flatMap { kind -> hours.map { "$kind.$it" } }
        assertEquals(emptyList<String>(), fixed.filter { file[it] == null })
    }

    @Test
    fun everySet_hasAText() {
        assertEquals(emptyList<String>(), HOUR_SETS.filter { file["trop.$it"] == null && file["kont.$it"] == null })
        val sets = file.keys.filter { it.startsWith("trop.") || it.startsWith("kont.") }.map { it.substringAfter(".") }
        assertEquals(emptySet<String>(), sets.toSet() - HOUR_SETS)
    }

    @Test
    fun everyDay_isComplete() {
        val left = Regex("""\{N}|\bN\.|Vide""")
        val seen = mutableSetOf<Any>()
        var date = LocalDate.of(2026, 1, 1)
        while (date.year <= 2046) {
            for (julian in listOf(false, true)) for (hour in Hour.entries) {
                val plan = hourPlan(hour, date, julian, null)
                // Only the plan and the weekday matter, so equal ones needn't be checked again.
                if (!seen.add(Triple(hour, plan, date.dayOfWeek))) continue
                val blocks = file.blocks(hour, plan, date)
                val at = "$date $hour julian=$julian"
                assertTrue(at, blocks.none { it.text.isBlank() || left.containsMatchIn(it.text) })
                if (plan.form == HourForm.ORDINARY || plan.form == HourForm.HOLY_WEEK) {
                    val headings = blocks.headings()
                    assertTrue(at, headings.count { it == "Troparion" } >= 1)
                    assertEquals(at, 1, headings.count { it == "Kontakion" })
                }
            }
            date = date.plusDays(1)
        }
    }

    @Test
    fun sharedHymns_takeTheName() {
        val date = LocalDate.of(2027, 7, 6)
        val plain = hourPlan(Hour.THIRD, date, false, null)
        for (set in HOUR_SETS.filter { it.startsWith("common.") }) {
            val plan = plain.copy(troparia = listOf(set), kontakion = listOf(set), saint = Saint(set, "Artemius"))
            val text = file.blocks(Hour.THIRD, plan, date).joinToString("\n") { it.text }
            assertNull(set, Regex("""\{N}|\bN\.""").find(text))
            if (set == "common.martyr") assertTrue("Thy Martyr Artemius, O Lord" in text)
        }
    }

    @Test
    fun order_ofAnOrdinaryHour() {
        assertEquals(
            listOf(
                "Opening prayers", "Psalm 16", "Psalm 24", "Psalm 50", "Troparion", "Hymn to the Theotokos",
                "Trisagion prayers", "Kontakion", "Prayer of the Hours", "Closing prayer",
            ),
            blocks(Hour.THIRD, 2027, 7, 6).headings(),
        )
    }

    @Test
    fun oneTroparion_leavesGloryToTheTheotokion() {
        val texts = blocks(Hour.THIRD, 2027, 7, 6).map { it.text }
        val first = texts.indexOf(file["trop.tue"])
        assertEquals(listOf("Hymn to the Theotokos", file["glory"], file["both-now"]), texts.subList(first + 1, first + 4))
    }

    @Test
    fun countsAndActions_belongToTheirPrayer() {
        val blocks = blocks(Hour.THIRD, 2027, 3, 16)
        assertTrue(HourBlock(BlockKind.PRAYER, "Lord, have mercy.", count = "Say 40 times") in blocks)
        assertTrue(HourBlock(BlockKind.PRAYER, "Lord, have mercy.", count = "Say 3 times") in blocks)
        assertEquals("Then bow to the ground", blocks.first { it.text.startsWith("Lord and Master of my life") }.action)
        assertTrue(blocks.none { it.text.startsWith("(") })
    }

    @Test
    fun paschalHours_haveSections() {
        assertEquals(
            listOf("Opening prayers", "Hymn of the Resurrection", "Hypakoe", "Kontakion", "Troparia", "Closing prayers"),
            blocks(Hour.SIXTH, 2027, 5, 4).headings(),
        )
    }

    @Test
    fun twoTroparia_haveGloryBetween() {
        val texts = blocks(Hour.THIRD, 2027, 7, 8).map { it.text }
        val first = texts.indexOf(file["trop.thu-apostles"])
        assertEquals(
            listOf(
                file["trop.thu-apostles"], "Second troparion", file["glory"], file["trop.thu-nicholas"],
                "Hymn to the Theotokos", file["both-now"], file["theotokion.third"],
            ),
            texts.subList(first, first + 7),
        )
        assertTrue(file["kont.thu-nicholas"] in texts)
        assertTrue(file["kont.thu-apostles"] !in texts)
    }

    @Test
    fun kontakion_isTheNextOneWhenASetHasNone() {
        // St. Mary of Egypt has only a troparion.
        val texts = blocks(Hour.THIRD, 2027, 4, 18).map { it.text }
        assertTrue(file["trop.mary-egypt"] in texts)
        assertTrue(file["kont.tone${tone(LocalDate.of(2027, 4, 18))}"] in texts)
    }

    @Test
    fun ephraim_onlyWhenPlanned() {
        fun has(month: Int, day: Int) = blocks(Hour.THIRD, 2027, month, day).any { it.text.startsWith("Lord and Master of my life") }
        assertTrue(has(3, 16))
        assertFalse(has(7, 6))
    }

    @Test
    fun lent_firstHourKontakionGoesByWeekday() {
        fun texts(day: Int) = blocks(Hour.FIRST, 2027, 3, day).map { it.text }
        assertTrue(file["lent.kontakia.first.mtt"] in texts(16))
        assertTrue(file["lent.kontakia.first.wf"] in texts(17))
    }

    private fun blocks(hour: Hour, year: Int, month: Int, day: Int) = LocalDate.of(year, month, day).let {
        file.blocks(hour, hourPlan(hour, it, false, null), it)
    }

    private fun List<HourBlock>.headings() = filter { it.kind == BlockKind.HEADING }.map { it.text }

    @Test
    fun file_hasNoScanLeftovers() {
        val leftover = Regex("""Vide|\.\s?\.\s?\.|style=|&|Ä|\?¶|[|<>]|(?m)^[A-Z]$|- |\s,|  """)
        for (key in file.keys) {
            val text = file[key]!!
            assertNull("$key: ${leftover.find(text)?.value}", leftover.find(text))
            val prayers = text.split("\n\n").filterNot { it.startsWith("(") }
            assertTrue("$key has a digit", prayers.none { it.any(Char::isDigit) })
        }
    }
}
