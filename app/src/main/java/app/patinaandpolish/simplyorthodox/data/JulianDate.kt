package app.patinaandpolish.simplyorthodox.data

import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// ponytail: right from 1900 to 2099. From March 2100 the calendars are 14 days apart.
internal const val DAYS_BEHIND = 13L

/** What the Julian calendar calls this Gregorian [date], such as "December 17, 2026". */
fun julianDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.minusDays(DAYS_BEHIND).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))

/** The next Gregorian date, [today] included, on which this Julian day falls. */
fun MonthDay.nextGregorianDate(today: LocalDate = LocalDate.now()): LocalDate =
    (-1..1).map { atYear(today.year + it).plusDays(DAYS_BEHIND) }.first { it >= today }
