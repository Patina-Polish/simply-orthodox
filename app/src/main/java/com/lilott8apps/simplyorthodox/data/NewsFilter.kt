package com.lilott8apps.simplyorthodox.data

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class NewsSort { NEWEST, OLDEST, SOURCE }

/** [TODAY] starts at local midnight; [WEEK] is the last seven days. */
enum class NewsPeriod { ANY, TODAY, WEEK }

/** What the News pane shows. [sources] holds outlet ids; none means all of them. */
data class NewsFilter(
    val sources: Set<String> = emptySet(),
    val period: NewsPeriod = NewsPeriod.ANY,
    val sort: NewsSort = NewsSort.NEWEST,
)

fun NewsFeed.matching(filter: NewsFilter, now: Instant, zone: ZoneId): List<NewsItem> {
    // A remembered outlet may have been dropped since. Alone, it would hide everything.
    val chosen = sources.map { it.id }.filter { it in filter.sources }
    val since = when (filter.period) {
        NewsPeriod.ANY -> Instant.MIN
        NewsPeriod.TODAY -> now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        NewsPeriod.WEEK -> now - Duration.ofDays(7)
    }
    val shown = items
        .filter { (chosen.isEmpty() || it.source.id in chosen) && it.published >= since }
        .sortedByDescending { it.published }
    return when (filter.sort) {
        NewsSort.NEWEST -> shown
        NewsSort.OLDEST -> shown.reversed()
        NewsSort.SOURCE -> shown.sortedBy { it.source.name } // stable, so still newest first
    }
}
