package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The words of the Hours, from `assets/hours.txt`. Each text follows a `[key]` line, or
 * `[key other]` when several share it, with a blank line between paragraphs. `{N}` stands for a saint's name, a paragraph in
 * (brackets) says how to pray the one before it, and a line starting "# " is a comment.
 */
class HourText private constructor(private val texts: Map<String, String>) {

    val keys: Set<String> get() = texts.keys

    operator fun get(key: String): String? = texts[key]

    companion object {
        private val KEY = Regex("""\[(.+)]""")

        @Volatile
        private var loaded: HourText? = null

        fun load(context: Context): HourText = loaded ?: parse(
            context.assets.open("hours.txt").bufferedReader().use { it.readText() }
        ).also { loaded = it }

        fun parse(source: String): HourText {
            val texts = LinkedHashMap<String, StringBuilder>()
            var current: StringBuilder? = null
            for (line in source.lineSequence()) {
                if (line.startsWith("# ")) continue
                val keys = KEY.matchEntire(line)?.groupValues?.get(1)?.split(" ")
                if (keys == null) {
                    current?.appendLine(line)
                } else {
                    current = StringBuilder()
                    for (key in keys) require(texts.put(key, current) == null) { "$key is there twice" }
                }
            }
            return HourText(texts.mapValues { (key, text) ->
                text.trim().toString().also { require(it.isNotEmpty()) { "$key is empty" } }
            })
        }
    }
}

enum class BlockKind { HEADING, PRAYER }

/** One paragraph of an Hour. */
data class HourBlock(
    val kind: BlockKind,
    val text: String,
    /** How often to say this prayer. Null for once. */
    val count: String? = null,
    /** What to do after it. */
    val action: String? = null,
)

private val PSALMS = mapOf(
    Hour.FIRST to listOf(5, 89, 100),
    Hour.THIRD to listOf(16, 24, 50),
    Hour.SIXTH to listOf(53, 54, 90),
    Hour.NINTH to listOf(83, 84, 85),
)

/** The whole of [hour] on [date], in order, as [plan] says to pray it. */
fun HourText.blocks(hour: Hour, plan: HourPlan, date: LocalDate): List<HourBlock> = buildList {
    val name = hour.name.lowercase()

    fun heading(text: String) = add(HourBlock(BlockKind.HEADING, text))
    fun say(key: String) {
        val text = requireNotNull(get(key)) { "No text for $key" }.replace("{N}", plan.saint?.name.orEmpty())
        for (paragraph in text.split("\n\n")) {
            if (paragraph.startsWith("(")) {
                val note = paragraph.removeSurrounding("(", ")")
                val prayer = removeAt(lastIndex)
                add(if (note.startsWith("Say")) prayer.copy(count = note) else prayer.copy(action = note))
            } else {
                add(HourBlock(BlockKind.PRAYER, paragraph))
            }
        }
    }
    fun section(title: String, key: String) {
        heading(title)
        say(key)
    }

    if (plan.form == HourForm.PASCHAL) {
        section("Opening prayers", "paschal.opening")
        section("Hymn of the Resurrection", "paschal.resurrection")
        section("Hypakoe", "paschal.hypakoe")
        section("Kontakion", "paschal.kontakion")
        section("Troparia", "paschal.troparia")
        section("Closing prayers", "paschal.closing")
        return@buildList
    }
    val lenten = plan.form == HourForm.LENTEN

    section("Opening prayers", "opening")
    when (plan.opening) {
        Opening.HEAVENLY_KING -> say("heavenly-king")
        Opening.CHRIST_IS_RISEN -> say("christ-is-risen")
        Opening.NEITHER -> Unit
    }
    say("trisagion")
    say("come-worship")
    for (psalm in PSALMS.getValue(hour)) section("Psalm $psalm", "psalm.$psalm")
    say("alleluia")

    val troparia = if (lenten) listOf("lent.verses.$name") else plan.troparia.map { "trop.$it" }.filter { it in keys }
    section("Troparion", troparia.first())
    // "Glory" leads into the second troparion, or the Theotokion when there isn't one.
    troparia.getOrNull(1)?.let {
        section("Second troparion", "glory")
        say(it)
    }
    heading("Hymn to the Theotokos")
    if (troparia.size == 1) say("glory")
    say("both-now")
    say("theotokion.$name")
    say("verses.$name")
    section("Trisagion prayers", "trisagion")

    heading("Kontakion")
    say(
        when {
            !lenten -> plan.kontakion.map { "kont.$it" }.first { it in keys }
            hour != Hour.FIRST -> "lent.kontakia.$name"
            date.dayOfWeek == DayOfWeek.WEDNESDAY || date.dayOfWeek == DayOfWeek.FRIDAY -> "lent.kontakia.first.wf"
            else -> "lent.kontakia.first.mtt"
        }
    )
    section("Prayer of the Hours", "prayer-of-hours")
    say("more-honorable")
    if (plan.ephraim) section("Prayer of St. Ephraim", "ephraim")
    section("Closing prayer", "closing.$name")
    say("ending")
}
