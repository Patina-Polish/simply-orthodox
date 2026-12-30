package app.patinaandpolish.simplyorthodox.notify

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.NOT_WORD
import app.patinaandpolish.simplyorthodox.data.catalog.folded
import kotlin.math.abs

/**
 * Matches followed catalog items against the day's commemorations, by name and other
 * names. How much of a name it takes depends on the catalog's feast days:
 *
 * - **On one of its feast days**, every word has to be there, in any order and give or
 *   take a letter ("Ohrid", "Ochrid"). One word is enough.
 * - **On any other day** (relics, synaxes, or no feast day known), the words must be
 *   spelled the same and in order, belong to the person commemorated rather than a
 *   relative, and include two that aren't ranks. So "Gideon" doesn't match every Gideon.
 *
 * A name that is the whole commemoration always matches.
 *
 * ponytail: names alone can't separate people who share one ("John of Constantinople" is
 * several patriarchs). That needs orthocal to say who it means.
 *
 * Pure and host-testable.
 */
object FollowMatcher {

    private val STOPWORDS = setOf(
        "of", "the", "in", "and", "a", "an", "on", "at", "to", "st", "saint", "holy",
    )

    /** Words that say what someone was, not who. */
    private val RANKS = setOf(
        "our", "ven", "venerable", "blessed", "righteous", "martyr", "martyrs", "hieromartyr",
        "greatmartyr", "apostle", "evangelist", "prophet", "archangel", "bishop", "archbishop",
        "patriarch", "metropolitan", "pope", "king", "emperor", "father", "mother", "lord",
        "lady", "new", "great",
    )

    /** What follows names someone else: "St Ammonas, disciple of St Anthony the Great". */
    private val RELATIVE = Regex(
        "\\b(disciple|daughter|son|brother|sister|\\w*mother|\\w*father|wife|parent|teacher)s? of\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Followed items commemorated on [day], in the order given. */
    fun commemoratedToday(followed: List<CatalogListItem>, day: OrthoDay): List<CatalogListItem> {
        val lines = (day.titles + day.feasts + day.saints).map(::Line)
        return followed.filter { it.bestLine(lines, day) != null }
    }

    /**
     * The [items] each of [day]'s feasts and saints is about, keyed by its text. An item
     * goes only with the line that fits it best: a loose match is close enough to say
     * it's someone's day, but not to say which of two Nicholases a line means.
     */
    fun byCommemoration(items: List<CatalogListItem>, day: OrthoDay): Map<String, List<CatalogListItem>> {
        val lines = (day.feasts + day.saints).map(::Line)
        return items.mapNotNull { item -> item.bestLine(lines, day)?.let { it.text to item } }
            .groupBy({ it.first }, { it.second })
    }

    private fun CatalogListItem.bestLine(lines: List<Line>, day: OrthoDay): Line? {
        val names = (listOf(name) + altNames.orEmpty().lines()).map { words(it) }.filter { it.isNotEmpty() }
        val date = "${day.month.twoDigits()}-${day.day.twoDigits()}"
        val isFeastDay = date in feastDays.orEmpty().split(',').map { it.trim() }
        return lines.filter { line -> names.any { line.matches(it, isFeastDay) } }
            .maxByOrNull { line -> names.maxOf { line.wordsShared(it) } }
    }

    private class Line(val text: String) {
        private val all = words(text)
        private val subject = words(text.split(RELATIVE, limit = 2).first())

        fun matches(name: List<String>, isFeastDay: Boolean): Boolean = when {
            name == all -> true
            isFeastDay -> name.all { word -> all.any { it.isNearly(word) } }
            else -> (name - RANKS).size > 1 && subject.containsInOrder(name)
        }

        fun wordsShared(name: List<String>): Int = name.count { it in all }
    }

    /** The words of [text] minus [STOPWORDS]; all of them if that leaves nothing. */
    private fun words(text: String): List<String> {
        val all = text.folded().split(NOT_WORD).filter { it.isNotEmpty() }
        return (all - STOPWORDS).ifEmpty { all }
    }

    private fun List<String>.containsInOrder(words: List<String>): Boolean {
        val rest = iterator()
        return words.all { word -> rest.asSequence().any { it == word } }
    }

    /** Equal, or for words of five letters or more, one letter added, dropped or changed. */
    private fun String.isNearly(other: String): Boolean {
        if (this == other) return true
        if (minOf(length, other.length) < 5 || abs(length - other.length) > 1) return false
        val same = commonPrefixWith(other).length
        val a = drop(same)
        val b = other.drop(same)
        return a.drop(1) == b.drop(1) || a == b.drop(1) || a.drop(1) == b
    }

    private fun Int.twoDigits() = toString().padStart(2, '0')
}
