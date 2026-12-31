package app.patinaandpolish.simplyorthodox.data

/** One of the day's scripture readings, such as an Epistle or Gospel. */
data class Reading(
    val source: String,
    val display: String,
    val shortDisplay: String,
    /** What it's for, such as "St Basil", when a day has several of the same kind. */
    val description: String = "",
    /** In the order it's read, which can go back and forth between books. Empty if we can't show it. */
    val passage: List<Verse> = emptyList(),
    /** The text is a translation we have no permission to show, so [passage] is empty. */
    val copyrighted: Boolean = false,
)

/** A verse of a [Reading]. [book] is a code, such as "MAT". */
data class Verse(
    val book: String,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val startsParagraph: Boolean,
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
    /** What the fast leaves out, in orthocal's words. Null if it didn't say. */
    val fastAbstentions: List<String>? = null,
)
