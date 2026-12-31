package app.patinaandpolish.simplyorthodox.data

import java.text.DateFormat
import java.time.LocalDate
import java.time.MonthDay
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

// ponytail: right from 1900 to 2099. From March 2100 the calendars are 14 days apart.
internal const val DAYS_BEHIND = 13L

/**
 * What the Julian calendar calls this Gregorian [date], such as "December 17, 2026". Right in
 * any year, as Home can show any date.
 */
fun julianDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val utc = TimeZone.getTimeZone("UTC")
    val format = DateFormat.getDateInstance(DateFormat.LONG, locale)
    // One that never changes to Gregorian is Julian throughout.
    format.calendar = GregorianCalendar(utc, locale).apply { gregorianChange = Date(Long.MAX_VALUE) }
    return format.format(Date(date.toEpochDay() * 86_400_000))
}

/** The next Gregorian date, [today] included, on which this Julian day falls. */
fun MonthDay.nextGregorianDate(today: LocalDate = LocalDate.now()): LocalDate =
    (-1..1).map { atYear(today.year + it).plusDays(DAYS_BEHIND) }.first { it >= today }
