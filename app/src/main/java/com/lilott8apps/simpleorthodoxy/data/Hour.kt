package com.lilott8apps.simpleorthodoxy.data

/**
 * The four canonical "little hours" of Orthodox daily prayer. Each carries a
 * sensible default time of day; the user can override these (see
 * [HoursPreferences]).
 */
enum class Hour(val defaultHour: Int, val defaultMinute: Int) {
    FIRST(6, 0),   // Prime — around dawn
    THIRD(9, 0),   // Terce
    SIXTH(12, 0),  // Sext — midday
    NINTH(15, 0),  // None — mid-afternoon
}
