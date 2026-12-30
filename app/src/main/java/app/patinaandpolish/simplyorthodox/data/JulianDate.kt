package app.patinaandpolish.simplyorthodox.data

import java.time.LocalDate
import java.time.MonthDay

// ponytail: right from 1900 to 2099. From March 2100 the calendars are 14 days apart.
internal const val DAYS_BEHIND = 13L

/** The next Gregorian date, [today] included, on which this Julian day falls. */
fun MonthDay.nextGregorianDate(today: LocalDate = LocalDate.now()): LocalDate =
    (-1..1).map { atYear(today.year + it).plusDays(DAYS_BEHIND) }.first { it >= today }
