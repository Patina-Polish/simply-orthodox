package app.patinaandpolish.simplyorthodox.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Keeps raw API responses on disk per calendar and date. Holds the [MAX_DATES]
 * dates nearest to today, so browsing far away never evicts the day the widget needs.
 */
class DayCache(private val store: KeyValueStore) {

    fun get(calendar: String, date: LocalDate): String? = store.getString(jsonField(calendar, date))

    @Synchronized // reads then rewrites the list of dates
    fun put(calendar: String, date: LocalDate, json: String, today: LocalDate) {
        val nearestFirst = (dates(calendar) + date).distinct()
            .sortedBy { abs(ChronoUnit.DAYS.between(today, it)) }
        val kept = nearestFirst.take(MAX_DATES)

        if (date in kept) store.putString(jsonField(calendar, date), json)
        nearestFirst.drop(MAX_DATES).forEach { store.remove(jsonField(calendar, it)) }
        store.putString(datesField(calendar), kept.joinToString(","))
    }

    private fun dates(calendar: String): List<LocalDate> =
        store.getString(datesField(calendar))?.split(",")?.map(LocalDate::parse).orEmpty()

    private fun datesField(calendar: String) = "${calendar}_dates"
    private fun jsonField(calendar: String, date: LocalDate) = "${calendar}_$date"

    private companion object {
        const val MAX_DATES = 7
    }
}
