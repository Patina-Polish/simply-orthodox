package app.patinaandpolish.simplyorthodox.data

/**
 * A single scripture reading reference for the day (e.g. an Epistle or Gospel).
 */
data class Reading(
    val source: String,
    val display: String,
    val shortDisplay: String,
)

/**
 * The liturgical information for a single calendar day, as returned by the
 * orthocal.info API. Only the fields the widget needs are modeled.
 */
data class OrthoDay(
    val year: Int,
    val month: Int,
    val day: Int,
    val weekday: Int,
    val tone: Int,
    val titles: List<String>,
    val summaryTitle: String?,
    val feastLevelDescription: String?,
    val feasts: List<String>,
    val fastLevelDesc: String?,
    val fastExceptionDesc: String?,
    val saints: List<String>,
    val readings: List<Reading>,
    /** From 0, an ordinary day, to 8. From 2 a saint has their own hymns. */
    val feastLevel: Int = 0,
)
