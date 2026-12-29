package app.patinaandpolish.simplyorthodox.data

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class NewsSort { NEWEST, OLDEST, SOURCE }

/** [TODAY] starts at local midnight; [WEEK] is the last seven days. */
enum class NewsPeriod { ANY, TODAY, WEEK }

/** Stands in for a topic id, to pick the posts that have none. Saved on phones. */
const val UNLABELED = "unlabeled"

/** What the News pane shows. [sources] and [topics] hold ids; none means all of them. */
data class NewsFilter(
    val sources: Set<String> = emptySet(),
    val topics: Set<String> = emptySet(),
    val period: NewsPeriod = NewsPeriod.ANY,
    val sort: NewsSort = NewsSort.NEWEST,
)

/** A post's topic ids, or just [UNLABELED]. */
fun NewsItem.topicIds(): List<String> = topics.map { it.id }.ifEmpty { listOf(UNLABELED) }

fun NewsFeed.matching(filter: NewsFilter, now: Instant, zone: ZoneId): List<NewsItem> {
    // A remembered outlet may have been dropped since. Alone, it would hide everything.
    val chosen = sources.map { it.id }.filter { it in filter.sources }
    val listed = if (topics.isEmpty()) emptyList() else topics.map { it.id } + UNLABELED
    val chosenTopics = listed.filter { it in filter.topics }
    val since = when (filter.period) {
        NewsPeriod.ANY -> Instant.MIN
        NewsPeriod.TODAY -> now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        NewsPeriod.WEEK -> now - Duration.ofDays(7)
    }
    val shown = items
        .filter { chosen.isEmpty() || it.source.id in chosen }
        .filter { chosenTopics.isEmpty() || it.topicIds().any(chosenTopics::contains) }
        .filter { it.published >= since }
        .sortedByDescending { it.published }
    return when (filter.sort) {
        NewsSort.NEWEST -> shown
        NewsSort.OLDEST -> shown.reversed()
        NewsSort.SOURCE -> shown.sortedBy { it.source.name } // stable, so still newest first
    }
}
