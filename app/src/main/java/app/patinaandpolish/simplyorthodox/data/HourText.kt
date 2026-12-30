package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The words of the Hours, from `assets/hours.txt`. Each text follows a `[key]` line, or
 * `[key other]` when several share it, with a blank line between paragraphs. `{N}` stands for a saint's name, a paragraph in
 * (brackets) is an instruction, and a line starting "# " is a comment.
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

enum class BlockKind { HEADING, PRAYER, INSTRUCTION }

/** One paragraph of an Hour. */
data class HourBlock(val kind: BlockKind, val text: String)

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
                add(HourBlock(BlockKind.INSTRUCTION, paragraph.removeSurrounding("(", ")")))
            } else {
                add(HourBlock(BlockKind.PRAYER, paragraph))
            }
        }
    }

    if (plan.form == HourForm.PASCHAL) {
        say("paschal")
        return@buildList
    }
    val lenten = plan.form == HourForm.LENTEN

    say("opening")
    when (plan.opening) {
        Opening.HEAVENLY_KING -> say("heavenly-king")
        Opening.CHRIST_IS_RISEN -> say("christ-is-risen")
        Opening.NEITHER -> Unit
    }
    say("trisagion")
    say("come-worship")
    for (psalm in PSALMS.getValue(hour)) {
        heading("Psalm $psalm")
        say("psalm.$psalm")
    }
    say("alleluia")

    val troparia = if (lenten) listOf("lent.verses.$name") else plan.troparia.map { "trop.$it" }.filter { it in keys }
    heading("Troparion")
    say(troparia.first())
    say("glory")
    troparia.getOrNull(1)?.let {
        heading("Troparion")
        say(it)
    }
    say("both-now")
    say("theotokion.$name")
    say("verses.$name")
    say("trisagion")

    heading("Kontakion")
    say(
        when {
            !lenten -> plan.kontakion.map { "kont.$it" }.first { it in keys }
            hour != Hour.FIRST -> "lent.kontakia.$name"
            date.dayOfWeek == DayOfWeek.WEDNESDAY || date.dayOfWeek == DayOfWeek.FRIDAY -> "lent.kontakia.first.wf"
            else -> "lent.kontakia.first.mtt"
        }
    )
    say("prayer-of-hours")
    say("more-honorable")
    if (plan.ephraim) {
        heading("Prayer of St. Ephraim")
        say("ephraim")
    }
    heading("Closing prayer")
    say("closing.$name")
    say("ending")
}
