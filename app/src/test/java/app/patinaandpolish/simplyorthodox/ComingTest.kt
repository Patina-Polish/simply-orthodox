package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.Coming
import app.patinaandpolish.simplyorthodox.data.coming
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** In 2027 Pascha is May 2, in 2024 May 5. */
class ComingTest {

    private fun gregorian(date: String) = coming(LocalDate.parse(date), useJulian = false)
    private fun julian(date: String) = coming(LocalDate.parse(date), useJulian = true)

    @Test
    fun fixedFeast_acrossTheNewYear_onEachCalendar() {
        assertEquals(Coming("Theophany", 7), gregorian("2026-12-30"))
        assertEquals(Coming("The Nativity of Christ", 8), julian("2026-12-30"))
    }

    @Test
    fun onTheDayItself_namesTheNextOne() {
        assertEquals(Coming("The Meeting of Christ in the Temple", 27), gregorian("2027-01-06"))
    }

    @Test
    fun everyFastAndPascha() {
        assertEquals(Coming("Great Lent begins", 1), gregorian("2027-03-14"))
        assertEquals(Coming("Pascha", 7), gregorian("2027-04-25"))
        assertEquals(Coming("The Apostles' Fast begins", 1), gregorian("2027-06-27"))
        assertEquals(Coming("The Dormition Fast begins", 1), gregorian("2027-07-31"))
        assertEquals(Coming("The Nativity Fast begins", 62), gregorian("2027-09-14"))
    }

    @Test
    fun apostlesFast_isSkippedWhenPaschaLeavesNoRoom() {
        // It would start on July 1, after Peter and Paul. On the Julian calendar there is room.
        assertEquals("The Dormition Fast begins", gregorian("2024-06-23").name)
        assertEquals(Coming("The Apostles' Fast begins", 8), julian("2024-06-23"))
    }
}
