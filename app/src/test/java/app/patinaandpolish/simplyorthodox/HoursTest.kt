package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.HOUR_SETS
import app.patinaandpolish.simplyorthodox.data.Hour
import app.patinaandpolish.simplyorthodox.data.HourForm
import app.patinaandpolish.simplyorthodox.data.HourPlan
import app.patinaandpolish.simplyorthodox.data.Opening
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.SET_NAMES
import app.patinaandpolish.simplyorthodox.data.Saint
import app.patinaandpolish.simplyorthodox.data.hourPlan
import app.patinaandpolish.simplyorthodox.data.pascha
import app.patinaandpolish.simplyorthodox.data.saintOf
import app.patinaandpolish.simplyorthodox.data.tone
import app.patinaandpolish.simplyorthodox.data.verseOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Which hymns each date gets. In 2027 Pascha is May 2. */
class HoursTest {

    private fun gregorian(date: String, hour: Hour = Hour.THIRD, day: OrthoDay? = null): HourPlan =
        hourPlan(hour, LocalDate.parse(date), useJulian = false, day)

    private fun julian(date: String, hour: Hour = Hour.THIRD): HourPlan =
        hourPlan(hour, LocalDate.parse(date), useJulian = true, day = null)

    private fun day(level: Int, feasts: List<String> = emptyList(), saints: List<String> = emptyList()) = OrthoDay(
        2027, 1, 1, 0, 0, emptyList(), null, null, feasts, null, null, saints, emptyList(), feastLevel = level,
    )

    @Test
    fun pascha_onKnownYears() {
        assertEquals(LocalDate.of(2026, 4, 12), pascha(2026))
        assertEquals(LocalDate.of(2027, 5, 2), pascha(2027))
    }

    @Test
    fun reminderVerse_isPaschalOnlyInBrightWeek() {
        val verses = listOf("2027-05-01", "2027-05-02", "2027-05-08", "2027-05-09")
            .map { Hour.THIRD.verseOn(LocalDate.parse(it)) }
        val paschal = R.string.hour_verse_paschal
        assertEquals(listOf(Hour.THIRD.verse, paschal, paschal, Hour.THIRD.verse), verses)
    }

    @Test
    fun royalHours_goByTheRealWeekdayOnJulian() {
        // Nativity on Sunday, then on Monday; Theophany on Saturday.
        val shown = listOf("2029-01-04", "2029-01-05", "2030-01-04", "2030-01-06", "2030-01-17", "2030-01-18")
            .filter { julian(it).royalHours }
        assertEquals(listOf("2029-01-05", "2030-01-04", "2030-01-18"), shown)
    }

    @Test
    fun title_namesWhatIsCelebrated() {
        assertEquals("The Nativity of Christ", gregorian("2027-12-25").title)
        assertEquals("The Nativity of Christ", julian("2027-01-07").title)
        assertEquals("Afterfeast of the Nativity of Christ", gregorian("2027-12-30").title)
        assertEquals("The Dormition of the Theotokos", gregorian("2027-08-15").title)
        assertEquals("St. Nicholas", gregorian("2027-12-06").title)
        assertEquals("Holy Friday", gregorian("2027-04-30").title)
        assertEquals("Leavetaking of Pascha", gregorian("2027-06-09").title)
        // Both halves of the day are the Fathers', whichever hymns come second.
        assertEquals("Sunday of the Holy Fathers", gregorian("2027-06-13", Hour.FIRST).title)
        assertEquals("Sunday of the Holy Fathers", gregorian("2027-06-13", Hour.THIRD).title)
        assertNull(gregorian("2027-07-06").title)
    }

    @Test
    fun title_isThereForEverySetOfItsOwn() {
        val unnamed = HOUR_SETS.filter { SET_NAMES[it] == null && !it.startsWith("common.") && !it.startsWith("tone") }
        assertEquals(
            setOf("mon", "tue", "wed", "thu-apostles", "thu-nicholas", "sat-saints", "sat-departed"), unnamed.toSet(),
        )
    }

    @Test
    fun tone_onKnownSundays() {
        val tones = listOf("2027-01-17", "2027-03-21", "2027-06-20", "2027-11-14").map { tone(LocalDate.parse(it)) }
        assertEquals(listOf(8, 1, 7, 4), tones)
    }

    @Test
    fun brightWeek_isPaschal() {
        assertEquals(HourForm.PASCHAL, gregorian("2027-05-02").form)
        assertEquals(HourForm.PASCHAL, gregorian("2027-05-04").form)
        assertEquals(HourForm.ORDINARY, gregorian("2027-05-09").form)
    }

    @Test
    fun holyWednesday_hasItsOwnHymnsAndStEphraim() {
        val plan = gregorian("2027-04-28")
        assertEquals(HourForm.HOLY_WEEK, plan.form)
        assertEquals(listOf("holy-wednesday"), plan.troparia)
        assertTrue(plan.ephraim)
    }

    @Test
    fun holyThursday_hasNoStEphraim() {
        assertEquals(listOf("holy-thursday"), gregorian("2027-04-29").troparia)
        assertFalse(gregorian("2027-04-29").ephraim)
    }

    @Test
    fun lentenWeekday_usesTheFastingVerses() {
        for (plan in listOf(gregorian("2027-03-16"), julian("2027-03-16"))) {
            assertEquals(HourForm.LENTEN, plan.form)
            assertEquals(emptyList<String>(), plan.troparia)
            assertTrue(plan.ephraim)
        }
        assertEquals(HourForm.ORDINARY, gregorian("2027-03-20").form) // a Saturday
    }

    @Test
    fun annunciationInLent_isAFeast() {
        for (plan in listOf(gregorian("2027-03-25"), julian("2027-04-07"))) {
            assertEquals(HourForm.ORDINARY, plan.form)
            assertEquals(listOf("annunciation"), plan.troparia)
            assertFalse(plan.ephraim)
        }
    }

    @Test
    fun annunciationInHolyWeek_yields() {
        assertEquals(listOf("holy-tuesday"), julian("2026-04-07").troparia)
        assertEquals(HourForm.HOLY_WEEK, julian("2026-04-07").form)
    }

    @Test
    fun lordsFeastOnSunday_replacesTheTone() {
        assertEquals(listOf("theophany"), gregorian("2030-01-06").troparia)
        assertEquals(listOf("palms"), gregorian("2027-04-25").troparia)
    }

    @Test
    fun otherFeastOnSunday_followsTheTone() {
        assertEquals(listOf("tone7", "dormition"), gregorian("2027-08-15").troparia)
        assertEquals("tone7", gregorian("2027-08-15", Hour.FIRST).kontakion.first())
        assertEquals("dormition", gregorian("2027-08-15", Hour.NINTH).kontakion.first())
    }

    @Test
    fun afterfeast_keepsTheFeast() {
        assertEquals(listOf("transfiguration"), gregorian("2027-08-10").troparia)
        assertEquals(listOf("sat-saints", "sat-departed"), gregorian("2027-08-14").troparia) // it has ended
    }

    @Test
    fun sundayAfterAscension_sharesThreeTroparia() {
        val first = gregorian("2027-06-13", Hour.FIRST)
        assertEquals(listOf("tone6", "ascension"), first.troparia)
        assertEquals("ascension", first.kontakion.first())
        val third = gregorian("2027-06-13", Hour.THIRD)
        assertEquals(listOf("tone6", "fathers"), third.troparia)
        assertEquals("fathers", third.kontakion.first())
    }

    @Test
    fun thomasSunday_standsAlone() {
        assertEquals(listOf("thomas"), gregorian("2027-05-09").troparia)
    }

    @Test
    fun plainSunday_hasTheTone() {
        val plan = gregorian("2027-11-14")
        assertEquals(listOf("tone4"), plan.troparia)
        assertTrue(plan.saintMissing)
    }

    @Test
    fun ownDay_hasItsOwnHymns() {
        assertEquals(listOf("nicholas"), gregorian("2027-12-06").troparia)
        assertFalse(gregorian("2027-12-06").saintMissing)
        assertEquals("nicholas", julian("2027-12-19").troparia.last()) // a Sunday
        assertEquals(2, julian("2027-12-19").troparia.size)
    }

    @Test
    fun weekday_hasItsOwn() {
        assertEquals(listOf("tue"), gregorian("2027-07-06").troparia)
        assertTrue(gregorian("2027-07-06").saintMissing)
        assertEquals(listOf("wed"), gregorian("2027-07-09").troparia) // Friday
    }

    @Test
    fun thursday_splitsKontakia() {
        assertEquals("thu-apostles", gregorian("2027-07-08", Hour.FIRST).kontakion.first())
        assertEquals("thu-nicholas", gregorian("2027-07-08", Hour.THIRD).kontakion.first())
    }

    @Test
    fun lowRankSaint_leavesTheWeekday() {
        val plan = gregorian("2027-07-06", day = day(0, saints = listOf("Greatmartyr Artemius at Antioch")))
        assertEquals(listOf("tue"), plan.troparia)
        assertFalse(plan.saintMissing)
    }

    @Test
    fun forefeast_hidesTheSaint() {
        val plan = gregorian("2028-08-14", day = day(2, listOf("Forefeast of Dormition"), listOf("Prophet Micah")))
        assertEquals(listOf("mon"), plan.troparia)
    }

    @Test
    fun royalHours_areMentioned() {
        for (date in listOf("2027-04-30", "2027-12-24", "2028-12-22", "2027-01-05")) {
            assertTrue(date, gregorian(date).royalHours)
        }
        for (date in listOf("2028-12-24", "2027-12-23", "2027-04-29")) assertFalse(date, gregorian(date).royalHours)
        assertTrue(julian("2027-01-06").royalHours)
    }

    @Test
    fun opening_changesAfterPascha() {
        assertEquals(Opening.CHRIST_IS_RISEN, gregorian("2027-05-10").opening)
        assertEquals(Opening.CHRIST_IS_RISEN, gregorian("2027-06-09").opening)
        assertEquals(Opening.NEITHER, gregorian("2027-06-10").opening)
        assertEquals(Opening.HEAVENLY_KING, gregorian("2027-06-20").opening)
    }

    @Test
    fun saintOf_goesByTheWording() {
        val expected = mapOf(
            "Greatmartyr Artemius at Antioch" to Saint("common.martyr", "Artemius"),
            "Greatmartyr Theodore Stratelates" to Saint("common.martyr", "Theodore Stratelates"),
            "Greatmartyr and Healer Panteleimon" to Saint("common.martyr", "Panteleimon"),
            "Holy Martyr Agatha of Palermo in Sicily (251)" to Saint("common.woman-martyr", "Agatha"),
            "Virgin Martyr Theodosia of Tyre" to Saint("common.woman-martyr", "Theodosia"),
            "Martyr Zzyzxa" to null,
            "Martyr Leontius and Companions" to Saint("common.martyrs", ""),
            "Holy Forty Martyrs of Sebaste" to Saint("common.martyrs", ""),
            "New Martyrs and Confessors of Russia" to Saint("common.martyrs", ""),
            "Martyrs Adrian and Natalia" to Saint("common.martyrs", ""),
            "Greatmartyr Eustathius and Martyr Theopistes" to Saint("common.martyrs", ""),
            "Virgin Martyrs Agape, Irene and Chionia" to Saint("common.women-martyrs", ""),
            "Hieromartyr Blaise of Sebaste" to Saint("common.priest-martyr", "Blaise"),
            "Hieromartyr Eleutherius of Illyria and his mother, Martyr Evanthia" to
                Saint("common.priest-martyr", "Eleutherius"),
            "Hieromartyr Cyprian, Martyrs Justina and Theoctistus" to Saint("common.priest-martyr", "Cyprian"),
            "Monk Martyr and Confessor Stephen the New" to Saint("common.venerable-martyr", "Stephen the New"),
            "Ven. Euthymius the Great" to Saint("common.venerable", "Euthymius the Great"),
            "Ven. Godbearing Anthony the Great" to Saint("common.venerable", "Anthony the Great"),
            "Ven. Chariton the Confessor" to Saint("common.venerable", "Chariton the Confessor"),
            "Ven. Alexius the Man of God" to Saint("common.venerable", "Alexius the Man of God"),
            "Ven. Gerasimus of the Jordan" to Saint("common.venerable", "Gerasimus"),
            "Repose of Ven. Sergius of Radonezh" to Saint("common.venerable", "Sergius"),
            "Ven. Paul of Thebes and John Calabytes" to Saint("common.venerables", ""),
            "Ven. Isaac, Dalmatius, Faustus" to Saint("common.venerables", ""),
            "Ven. Mary of Egypt" to Saint("common.venerable-woman", "Mary"),
            "St Cyril, Archbishop of Jerusalem" to Saint("common.hierarch", "Cyril"),
            "St Raphael Bishop of Brooklyn" to Saint("common.hierarch", "Raphael"),
            "Repose St. Tikhon, Patriarch of Moscow, Enlightener N. America" to Saint("common.hierarch", "Tikhon"),
            "St Michael the Confessor" to Saint("common.confessor", "Michael"),
            "Prophet Joel" to Saint("common.prophet", "Joel"),
            "Prophet Zachariah and Elizabeth" to null,
            "Holy Prophet Daniel and Three Holy Youths" to null,
            "Holy Apostle and Evangelist Mark" to Saint("common.apostle", "Mark"),
            "Holy Apostle Jude, Brother of the Lord" to Saint("common.apostle", "Jude"),
            "Ven. Zosima of Solovetsk" to Saint("common.venerable", "Zosima"),
            "Holy Apostle James, Brother of St John" to Saint("common.apostle", "James"),
            "Apostle Thaddeus of the Seventy" to Saint("common.apostle", "Thaddeus"),
            "Holy Apostles Bartholomew and Barnabas" to Saint("common.apostles", ""),
            "Apostle Aquila of the Seventy and St Priscilla" to null,
            "Unmercenaries Cyrus and John" to Saint("common.unmercenary", ""),
            "Unmercenary Wonderworkers Cosmas and Damian" to Saint("common.unmercenary", ""),
            "St Nino of Georgia" to null,
            "SS Cyril and Methodius, Apostles to the Slavs" to null,
            "Trans. Rel. Protomartyr Stephen" to null,
            "Relics of Apostle Bartholomew" to null,
        )
        assertEquals(expected, expected.mapValues { (name, _) -> saintOf(day(2, saints = listOf(name))) })
    }

    @Test
    fun saintOf_neverGivesAFeastsRankToAMinorSaint() {
        val minor = listOf("Holy Martyrs Cyricus and His Mother Julitta (304)")
        assertNull(saintOf(day(5, listOf("Great Prince Vladimir, Equal-to-the-Apostles"), minor)))
        assertEquals("common.martyrs", saintOf(day(3, listOf("Sunday after Elevation"), minor))?.set)
        assertNull(saintOf(day(2, saints = listOf("St Nino of Georgia") + minor)))
    }

    @Test
    fun rankedSaint_replacesTheWeekday() {
        val plan = gregorian("2027-10-20", day = day(2, saints = listOf("Greatmartyr Artemius at Antioch")))
        assertEquals(listOf("common.martyr"), plan.troparia)
        assertEquals("Artemius", plan.saint?.name)
        assertFalse(plan.saintMissing)
    }

    @Test
    fun rankedSaint_followsTheTone() {
        val plan = gregorian("2027-11-14", day = day(4, listOf("Holy Apostle Philip")))
        assertEquals(listOf("tone4", "common.apostle"), plan.troparia)
    }
}
