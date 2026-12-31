package app.patinaandpolish.simplyorthodox.ui

import android.content.Context
import app.patinaandpolish.simplyorthodox.R
import app.patinaandpolish.simplyorthodox.data.FastRule
import app.patinaandpolish.simplyorthodox.data.Food
import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.fastName
import app.patinaandpolish.simplyorthodox.data.fastRule
import app.patinaandpolish.simplyorthodox.data.sections

/** The day's fast, and what to avoid. When the rule is unclear, orthocal's own wording. */
fun Context.fastText(day: OrthoDay): String {
    val rule = day.fastRule()
        ?: return day.sections().find { it.kind == SectionKind.FASTING }?.stacked.orEmpty()
    return (listOf(day.fastName) + ruleLines(rule)).joinToString("\n")
}

/** "Avoid: …" and "Allowed: …", or nothing when there is no fast. */
fun Context.ruleLines(rule: FastRule): List<String> {
    fun list(foods: Collection<Food>) = foods.joinToString(", ") { getString(it.label) }
    if (rule.avoid.isEmpty()) return emptyList()
    return listOfNotNull(
        getString(R.string.fast_avoid, list(rule.avoid)),
        if (rule.allowed.isEmpty()) null else getString(R.string.fast_allowed, list(rule.allowed)),
    )
}
