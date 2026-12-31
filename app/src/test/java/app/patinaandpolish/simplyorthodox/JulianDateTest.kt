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
        fun julian(date: String) = julianDate(LocalDate.parse(date), Locale.US)
        assertEquals("December 31, 2026", julian("2027-01-13"))
        // Not always 13 days apart. These are orthocal's dates.
        assertEquals("February 26, 1900", julian("1900-03-10"))
        assertEquals("February 29, 2100", julian("2100-03-14"))
        assertEquals("March 6, 2100", julian("2100-03-20"))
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
