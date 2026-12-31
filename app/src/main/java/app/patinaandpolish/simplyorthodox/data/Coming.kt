package app.patinaandpolish.simplyorthodox.data

import java.time.LocalDate
import java.time.MonthDay

/** The next great feast or fast after today: "Theophany", or "Great Lent begins". */
data class Coming(val name: String, val days: Int)

/** Feasts in the Hours' table that aren't among the twelve. */
private val LESSER = setOf("protection", "circumcision", "nativity-forerunner", "peter-paul", "beheading")

/** The nearest one after [today], on the app's calendar. Worked out from the date alone. */
fun coming(today: LocalDate, useJulian: Boolean): Coming =
    generateSequence(1) { it + 1 }.firstNotNullOf { days ->
        startingOn(today.plusDays(days.toLong()), useJulian)?.let { Coming(it, days) }
    }

private fun startingOn(date: LocalDate, useJulian: Boolean): String? {
    val fromPascha = daysFromPascha(date)
    val monthDay = MonthDay.from(if (useJulian) date.minusDays(DAYS_BEHIND) else date)
    val feast = MOVABLE_FEASTS.find { it.from == fromPascha }
        ?: FIXED_FEASTS.find { it.from == monthDay && it.set !in LESSER }
    return when {
        fromPascha == 0 -> "Pascha"
        feast != null -> SET_NAMES.getValue(feast.set)
        fromPascha == -48 -> "Great Lent begins"
        // It ends at Peter and Paul, which a late Pascha can put before its first day.
        fromPascha == 57 && monthDay < MonthDay.of(6, 29) -> "The Apostles' Fast begins"
        monthDay == MonthDay.of(8, 1) -> "The Dormition Fast begins"
        monthDay == MonthDay.of(11, 15) -> "The Nativity Fast begins"
        else -> null
    }
}
