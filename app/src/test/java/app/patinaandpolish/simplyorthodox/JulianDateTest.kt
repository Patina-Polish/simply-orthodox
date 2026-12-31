package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.julianDate
import app.patinaandpolish.simplyorthodox.data.nextGregorianDate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.MonthDay
import java.util.Locale

class JulianDateTest {

    private fun next(julian: String, today: String) =
        MonthDay.parse("--$julian").nextGregorianDate(LocalDate.parse(today)).toString()

    @Test
    fun aGregorianDateHasAJulianOne() {
        assertEquals("December 31, 2026", julianDate(LocalDate.of(2027, 1, 13), Locale.US))
    }

    @Test
    fun aJulianDayFallsThirteenDaysLater() {
        assertEquals("2027-01-07", next("12-25", today = "2026-12-30"))
        assertEquals("2026-07-12", next("06-29", today = "2026-06-01"))
    }

    @Test
    fun theDayItselfCountsAndTheDayAfterMovesOn() {
        assertEquals("2027-01-07", next("12-25", today = "2027-01-07"))
        assertEquals("2028-01-07", next("12-25", today = "2027-01-08"))
    }

    @Test
    fun aLeapYearShiftsLateFebruary() {
        assertEquals("2027-03-01", next("02-16", today = "2027-01-01"))
        assertEquals("2028-02-29", next("02-16", today = "2028-01-01"))
    }
}
