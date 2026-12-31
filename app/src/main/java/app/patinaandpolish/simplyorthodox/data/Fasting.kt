package app.patinaandpolish.simplyorthodox.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.patinaandpolish.simplyorthodox.R

/** What a fast can restrict, in display order. */
enum class Food(@param:StringRes val label: Int) {
    MEAT(R.string.food_meat),
    FISH(R.string.food_fish),
    DAIRY(R.string.food_dairy),
    EGGS(R.string.food_eggs),
    WINE(R.string.food_wine),
    OIL(R.string.food_oil),

    /** Orthocal's list never has it; only its wording does. */
    CAVIAR(R.string.food_caviar),
}

private val LISTED = Food.entries - Food.CAVIAR

/** What a day's fast allows. With no fast, that is everything. */
data class FastRule(val allowed: Set<Food>) {
    val avoid: List<Food> get() = LISTED - allowed
}

/** A fast whose rule is clear, and its name. */
data class Fast(val name: String, val rule: FastRule)

/** A fast as the month view marks it: each has its own shape, so color is never the only sign. */
enum class FastKind(@param:DrawableRes val icon: Int?, val rule: FastRule?) {
    NONE(null, FastRule(LISTED.toSet())),
    MEAT_ONLY(R.drawable.ic_fast_cheese, FastRule((LISTED - Food.MEAT).toSet())),
    FISH(R.drawable.ic_fast_fish, FastRule(setOf(Food.FISH, Food.WINE, Food.OIL))),
    OIL(R.drawable.ic_fast_oil, FastRule(setOf(Food.WINE, Food.OIL))),
    STRICT(R.drawable.ic_fast_strict, FastRule(emptySet())),

    /** A rule kept once a year, or one orthocal leaves unclear. */
    OTHER(R.drawable.ic_fast_other, null),
}

/**
 * What each of orthocal's wordings allows during a fast, in lower case; "" is no wording.
 * These are all there were in 913 days (see the spec of 2026-12-30).
 */
private val ALLOWED = mapOf(
    "" to FastKind.STRICT.rule,
    "no overrides" to FastKind.STRICT.rule,
    "strict fast" to FastKind.STRICT.rule,
    "wine is allowed" to FastRule(setOf(Food.WINE)),
    "wine and oil are allowed" to FastKind.OIL.rule,
    "strict fast (wine and oil)" to FastKind.OIL.rule,
    "wine, oil and caviar are allowed" to FastRule(setOf(Food.WINE, Food.OIL, Food.CAVIAR)),
    "fish, wine and oil are allowed" to FastKind.FISH.rule,
    "meat fast" to FastKind.MEAT_ONLY.rule,
)

/**
 * The day's fasting rule, or null unless orthocal's list, level and wording all agree on
 * it. Never guess: a wrong rule is worse than none, so show orthocal's wording instead.
 */
fun OrthoDay.fastRule(): FastRule? {
    val level = fastLevelDesc ?: return null
    val wording = fastExceptionDesc.orEmpty().lowercase()
    val rule = when {
        !level.equals("No Fast", ignoreCase = true) -> ALLOWED[wording]
        // A feast's allowance can fall on a day with no fast to relax.
        wording == "" || wording == "fast free" || wording in ALLOWED && isAllowance(wording) ->
            FastKind.NONE.rule
        else -> null
    }
    val listed = fastAbstentions?.map { it.uppercase() }?.toSet()
    return rule?.takeIf { listed == it.avoid.map(Food::name).toSet() }
}

private fun isAllowance(wording: String) = wording.endsWith(" allowed", ignoreCase = true)

/** The fast's name, without the wording that [fastRule] already covers. */
val OrthoDay.fastName: String
    get() = listOfNotNull(
        fastLevelDesc,
        fastExceptionDesc?.takeUnless { isAllowance(it) || it.equals("No overrides", ignoreCase = true) },
    ).joinToString(" — ")

/** The day's fast, or null when [fastRule] can't tell the rule. */
val OrthoDay.fast: Fast? get() = fastRule()?.let { Fast(fastName, it) }

val OrthoDay.fastKind: FastKind
    get() = fastRule().let { rule -> FastKind.entries.find { it.rule == rule } } ?: FastKind.OTHER

/** From here up, orthocal's level is what the app calls a great feast. */
private const val GREAT_FEAST = 6

/**
 * What a great feast's day celebrates, or null on any other day. Orthocal doesn't say which
 * is the great one, so this names them all. Palm Sunday is only ever in the day's titles.
 */
val OrthoDay.greatFeast: String?
    get() = if (feastLevel < GREAT_FEAST) null
    else (titles.filter { it.startsWith("Palm Sunday", ignoreCase = true) } + feasts)
        .ifEmpty { titles }.joinToString("; ")
