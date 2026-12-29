package app.patinaandpolish.simplyorthodox.data

/**
 * Supplies the text shown for each prayer [Hour].
 *
 * This is intentionally an interface: the source of the text isn't decided yet
 * (it may eventually come from a bundled SQLite database or a remote API). For
 * now the app uses [FixedHourTextProvider]. Swap the implementation in
 * [HourText] to change where the text comes from.
 */
fun interface HourTextProvider {
    fun textFor(hour: Hour): String
}

/**
 * Placeholder provider returning a fixed word per hour ("first", "third",
 * "sixth", "ninth"). Stands in until a real SQLite/API-backed provider exists.
 */
class FixedHourTextProvider : HourTextProvider {
    override fun textFor(hour: Hour): String = when (hour) {
        Hour.FIRST -> "first"
        Hour.THIRD -> "third"
        Hour.SIXTH -> "sixth"
        Hour.NINTH -> "ninth"
    }
}

/**
 * Process-wide access point for the active [HourTextProvider]. Keeping it here
 * means callers depend on the interface, and the concrete source can be changed
 * in one place when SQLite/API support lands.
 */
object HourText {
    var provider: HourTextProvider = FixedHourTextProvider()
}
