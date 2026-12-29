package app.patinaandpolish.simplyorthodox.notify

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem

/**
 * Matches followed catalog items (by name) against the day's commemorations.
 *
 * The catalog rows carry no dates, so "is it their day?" is answered by comparing
 * a followed item's name to the saints/feasts/titles orthocal lists for the date.
 * Matching is token-based to bridge phrasing differences: a followed item matches
 * a commemoration when **all** of its significant name tokens appear in that
 * commemoration's tokens (e.g. "Nicholas of Myra" ⊆ "St Nicholas the
 * Wonderworker, Archbishop of Myra in Lycia"). This favors precision; very
 * differently-worded entries (some icons) may not match — a known tradeoff.
 *
 * Pure and host-testable.
 */
object FollowMatcher {

    private val STOPWORDS = setOf(
        "of", "the", "in", "and", "a", "an", "on", "at", "to", "st", "saint", "holy",
    )

    /** Followed items commemorated on [day], in the order given. */
    fun commemoratedToday(
        followed: List<CatalogListItem>,
        day: OrthoDay,
    ): List<CatalogListItem> {
        if (followed.isEmpty()) return emptyList()
        val haystacks = (day.titles + day.feasts + day.saints)
            .map { tokens(it) }
            .filter { it.isNotEmpty() }
        if (haystacks.isEmpty()) return emptyList()

        return followed.filter { item ->
            val needle = significantTokens(item.name)
            needle.isNotEmpty() && haystacks.any { it.containsAll(needle) }
        }
    }

    private fun tokens(text: String): Set<String> =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotBlank() }
            .toSet()

    /** Tokens minus stopwords; falls back to all tokens if that leaves nothing. */
    private fun significantTokens(text: String): Set<String> {
        val all = tokens(text)
        val significant = all - STOPWORDS
        return significant.ifEmpty { all }
    }
}
