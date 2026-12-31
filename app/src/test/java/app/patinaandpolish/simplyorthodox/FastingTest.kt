package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.FastKind
import app.patinaandpolish.simplyorthodox.data.FastRule
import app.patinaandpolish.simplyorthodox.data.Food.CAVIAR
import app.patinaandpolish.simplyorthodox.data.Food.DAIRY
import app.patinaandpolish.simplyorthodox.data.Food.EGGS
import app.patinaandpolish.simplyorthodox.data.Food.FISH
import app.patinaandpolish.simplyorthodox.data.Food.MEAT
import app.patinaandpolish.simplyorthodox.data.Food.OIL
import app.patinaandpolish.simplyorthodox.data.Food.WINE
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.OrthocalParser
import app.patinaandpolish.simplyorthodox.data.fastKind
import app.patinaandpolish.simplyorthodox.data.fastName
import app.patinaandpolish.simplyorthodox.data.fastRule
import app.patinaandpolish.simplyorthodox.data.greatFeast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FastingTest {

    private val everything = "meat fish dairy eggs wine oil"

    /** A day as orthocal sends it; [abstentions] null leaves the field out. */
    private fun day(level: String, exception: String, abstentions: String?): OrthoDay {
        val list = abstentions?.split(" ")?.filter { it.isNotEmpty() }?.joinToString(",") { "\"$it\"" }
        val field = if (list == null) "" else ""","fast_abstentions":[$list]"""
        return OrthocalParser.parse("""{"fast_level_desc":"$level","fast_exception_desc":"$exception"$field}""")
    }

    /** Every pairing orthocal gave in 913 days, on both calendars. */
    @Test
    fun readsEveryRuleOrthocalUses() {
        fun check(kind: FastKind, avoid: List<Any>, day: OrthoDay) {
            assertEquals(day.toString(), avoid, day.fastRule()?.avoid)
            assertEquals(day.toString(), kind, day.fastKind)
        }
        val all = listOf(MEAT, FISH, DAIRY, EGGS, WINE, OIL)
        check(FastKind.STRICT, all, day("Fast", "", everything))
        check(FastKind.STRICT, all, day("Lenten Fast", "No overrides", everything))
        check(FastKind.STRICT, all, day("Nativity Fast", "Strict Fast", everything))
        val oil = listOf(MEAT, FISH, DAIRY, EGGS)
        check(FastKind.OIL, oil, day("Apostles Fast", "Wine and Oil are Allowed", "meat fish dairy eggs"))
        check(FastKind.OIL, oil, day("Fast", "Strict Fast (Wine and Oil)", "meat fish dairy eggs"))
        check(FastKind.FISH, listOf(MEAT, DAIRY, EGGS),
            day("Dormition Fast", "Fish, Wine and Oil are Allowed", "meat dairy eggs"))
        check(FastKind.MEAT_ONLY, listOf(MEAT), day("Fast", "Meat Fast", "meat"))
        // Holy Saturday and Lazarus Saturday are like no other day, so neither borrows a common mark.
        check(FastKind.OTHER, listOf(MEAT, FISH, DAIRY, EGGS, OIL),
            day("Lenten Fast", "Wine is Allowed", "meat fish dairy eggs oil"))
        check(FastKind.OTHER, oil,
            day("Lenten Fast", "Wine, Oil and Caviar are Allowed", "meat fish dairy eggs"))
        for (exception in listOf("", "Fast Free", "Wine and Oil are Allowed", "Fish, Wine and Oil are Allowed")) {
            check(FastKind.NONE, emptyList(), day("No Fast", exception, ""))
        }
    }

    @Test
    fun saysWhatIsAllowed() {
        assertEquals(FastRule(setOf(FISH, WINE, OIL)),
            day("Fast", "Fish, Wine and Oil are Allowed", "meat dairy eggs").fastRule())
        assertEquals(FastRule(setOf(WINE, OIL, CAVIAR)),
            day("Lenten Fast", "Wine, Oil and Caviar are Allowed", "meat fish dairy eggs").fastRule())
    }

    @Test
    fun givesNoRuleWhenOrthocalIsUnclear() {
        val unclear = listOf(
            day("Fast", "", null), // no list
            day("Fast", "", ""), // a fast from nothing
            day("Fast", "Fish, Wine and Oil are Allowed", "meat fish dairy eggs"), // disagrees
            day("Fast", "Fish, Wine and Oil are Allowed", "meat"),
            day("Fast", "Shellfish is Allowed", "meat fish dairy eggs wine oil"), // new wording
            day("Fast", "", "$everything honey"), // new food
            day("Fast", "Fast Free", everything),
            day("No Fast", "", "meat"),
            day("No Fast", "Strict Fast", ""),
            day("No Fast", "", null),
            day("", "", ""),
        )
        for (day in unclear) {
            assertNull(day.toString(), day.fastRule())
            assertEquals(day.toString(), FastKind.OTHER, day.fastKind)
        }
    }

    @Test
    fun namesTheFastWithoutRepeatingTheRule() {
        assertEquals("Apostles Fast", day("Apostles Fast", "Wine and Oil are Allowed", "").fastName)
        assertEquals("Lenten Fast", day("Lenten Fast", "No overrides", "").fastName)
        assertEquals("Lenten Fast — Strict Fast", day("Lenten Fast", "Strict Fast", "").fastName)
        assertEquals("No Fast — Fast Free", day("No Fast", "Fast Free", "").fastName)
        assertEquals("No Fast", day("No Fast", "", "").fastName)
    }

    @Test
    fun marksGreatFeasts() {
        fun feast(json: String) = OrthocalParser.parse(json).greatFeast
        assertNull(feast("""{"feast_level":5,"feasts":["St Nicholas"]}"""))
        assertEquals("Circumcision", feast("""{"feast_level":6,"feasts":["Circumcision"]}"""))
        // The greater feast isn't always first, so all are named.
        assertEquals("Sunday of the Last Judgment; Meeting of Christ in the Temple", feast(
            """{"feast_level":8,"titles":["Sunday of Meatfare"],"summary_title":"Sunday of Meatfare",
                "feasts":["Sunday of the Last Judgment","Meeting of Christ in the Temple"]}"""))
        // Orthocal never lists Palm Sunday as a feast, only as the day's title.
        val palm = "Palm Sunday: Entrance of Our Lord into Jerusalem"
        assertEquals(palm, feast("""{"feast_level":8,"titles":["$palm"],"feasts":null}"""))
        assertEquals("$palm; Holy Apostle and Evangelist Mark", feast(
            """{"feast_level":8,"titles":["$palm"],"feasts":["Holy Apostle and Evangelist Mark"]}"""))
    }
}
