package app.patinaandpolish.simplyorthodox.ui

import android.content.Context
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.julianDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The Gregorian [date], with the Julian one under it when on the Julian calendar. */
fun Context.dateHeading(date: LocalDate, useJulian: Boolean): String = listOfNotNull(
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
    if (useJulian) getString(R.string.home_julian_date, julianDate(date)) else null,
).joinToString("\n")
