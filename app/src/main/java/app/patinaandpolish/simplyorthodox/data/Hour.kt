package app.patinaandpolish.simplyorthodox.data

import androidx.annotation.StringRes
import app.patinaandpolish.simplyorthodox.R
import java.time.LocalDate

/**
 * The four canonical "little hours" of Orthodox daily prayer. Each carries a
 * sensible default time of day; the user can override these (see `Reminders`).
 * [verse] is a line from that Hour, for its reminder.
 */
enum class Hour(
    val defaultHour: Int,
    val defaultMinute: Int,
    @param:StringRes val label: Int,
    @param:StringRes val verse: Int,
) {
    FIRST(6, 0, R.string.hour_first, R.string.hour_verse_first),   // Prime — around dawn
    THIRD(9, 0, R.string.hour_third, R.string.hour_verse_third),   // Terce
    SIXTH(12, 0, R.string.hour_sixth, R.string.hour_verse_sixth),  // Sext — midday
    NINTH(15, 0, R.string.hour_ninth, R.string.hour_verse_ninth),  // None — mid-afternoon
}

/** [Hour.verse], or Pascha's own in Bright Week, when every Hour is the same. */
@StringRes
fun Hour.verseOn(date: LocalDate): Int = if (daysFromPascha(date) in 0..6) R.string.hour_verse_paschal else verse
