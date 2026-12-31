package app.patinaandpolish.simplyorthodox.ui

import android.content.Context
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.DayLine
import app.patinaandpolish.simplyorthodox.data.FastRule
import app.patinaandpolish.simplyorthodox.data.Food
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.sections

/** The [fastText] of the day's fast. */
fun Context.fastText(day: OrthoDay): String =
    day.sections().find { it.kind == SectionKind.FASTING }?.let { fastText(it.lines.first()) }.orEmpty()

/** A fast's name, and what to avoid. When the rule is unclear, orthocal's own wording. */
fun Context.fastText(line: DayLine): String =
    line.fast?.let { (listOf(it.name) + ruleLines(it.rule)).joinToString("\n") } ?: line.text

/** "Avoid: …" and "Allowed: …", or nothing when there is no fast. */
fun Context.ruleLines(rule: FastRule): List<String> {
    fun list(foods: Collection<Food>) = foods.joinToString(", ") { getString(it.label) }
    if (rule.avoid.isEmpty()) return emptyList()
    return listOfNotNull(
        getString(R.string.fast_avoid, list(rule.avoid)),
        if (rule.allowed.isEmpty()) null else getString(R.string.fast_allowed, list(rule.allowed)),
    )
}
