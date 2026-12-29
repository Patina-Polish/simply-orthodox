package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.NewsFeed
import app.patinaandpolish.simplyorthodox.data.NewsFilter
import app.patinaandpolish.simplyorthodox.data.NewsItem
import app.patinaandpolish.simplyorthodox.data.NewsPeriod
import app.patinaandpolish.simplyorthodox.data.NewsSort
import app.patinaandpolish.simplyorthodox.data.NewsSource
import app.patinaandpolish.simplyorthodox.data.NewsTopic
import app.patinaandpolish.simplyorthodox.data.UNLABELED
import app.patinaandpolish.simplyorthodox.data.matching
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class NewsFilterTest {

    private val zone = ZoneId.of("America/New_York") // UTC-5 in December
    private val now = Instant.parse("2026-12-28T17:00:00Z")

    // Ids sort the other way round from names, so sorting by the wrong one shows.
    private val alpha = NewsSource("z", "Alpha", "A", null)
    private val beta = NewsSource("y", "Beta", "B", null)
    private val gamma = NewsSource("x", "Gamma", "G", null)

    private val life = NewsTopic("life", "Church life")
    private val theology = NewsTopic("theology", "Theology")

    private fun item(source: NewsSource, published: String, vararg topics: NewsTopic) = NewsItem(
        source, "${source.short} $published", "https://a.example/", Instant.parse(published), "", topics.toList(),
    )

    private fun feed(vararg items: NewsItem) =
        NewsFeed(now, listOf(gamma, beta, alpha), listOf(life, theology), items.toList())

    private val b27 = item(beta, "2026-12-27T12:00:00Z", life)
    private val a26 = item(alpha, "2026-12-26T12:00:00Z", life, theology)
    private val g25 = item(gamma, "2026-12-25T12:00:00Z", theology)
    private val a24 = item(alpha, "2026-12-24T12:00:00Z")
    private val mixed = feed(a24, b27, g25, a26)

    private fun NewsFeed.show(filter: NewsFilter) = matching(filter, now, zone)

    @Test
    fun noFilterIsNewestFirst() =
        assertEquals(listOf(b27, a26, g25, a24), mixed.show(NewsFilter()))

    @Test
    fun showsOnlyChosenSources() =
        assertEquals(listOf(b27, g25), mixed.show(NewsFilter(sources = setOf("y", "x"))))

    @Test
    fun sortsBySourceNameThenNewest() =
        assertEquals(listOf(a26, a24, b27, g25), mixed.show(NewsFilter(sort = NewsSort.SOURCE)))

    @Test
    fun sortsOldestFirst() =
        assertEquals(listOf(a24, g25, a26, b27), mixed.show(NewsFilter(sort = NewsSort.OLDEST)))

    @Test
    fun todayStartsAtLocalMidnight() {
        val midnight = item(alpha, "2026-12-28T05:00:00Z")
        val before = item(alpha, "2026-12-28T04:59:00Z")
        assertEquals(listOf(midnight), feed(midnight, before).show(NewsFilter(period = NewsPeriod.TODAY)))
    }

    @Test
    fun weekIsSevenDays() {
        val inside = item(alpha, "2026-12-21T17:00:00Z")
        val outside = item(alpha, "2026-12-21T16:59:59Z")
        assertEquals(listOf(inside), feed(inside, outside).show(NewsFilter(period = NewsPeriod.WEEK)))
    }

    @Test
    fun showsPostsWithAnyChosenTopic() {
        assertEquals(listOf(a26, g25), mixed.show(NewsFilter(topics = setOf("theology"))))
        assertEquals(listOf(b27, a26, g25), mixed.show(NewsFilter(topics = setOf("theology", "life"))))
    }

    @Test
    fun unlabeledShowsPostsWithNoTopic() {
        assertEquals(listOf(a24), mixed.show(NewsFilter(topics = setOf(UNLABELED))))
        assertEquals(listOf(a26, g25, a24), mixed.show(NewsFilter(topics = setOf(UNLABELED, "theology"))))
    }

    @Test
    fun sourceAndTopicCombine() =
        assertEquals(listOf(a26), mixed.show(NewsFilter(sources = setOf("z"), topics = setOf("life"))))

    @Test
    fun ignoresTopicsNoLongerListed() =
        assertEquals(4, mixed.show(NewsFilter(topics = setOf("gone"))).size)

    @Test
    fun ignoresTopicsInAFeedThatHasNone() {
        val old = NewsFeed(now, listOf(alpha), emptyList(), listOf(a24))
        assertEquals(listOf(a24), old.show(NewsFilter(topics = setOf("theology"))))
    }

    @Test
    fun ignoresSourcesNoLongerListed() {
        assertEquals(4, mixed.show(NewsFilter(sources = setOf("gone"))).size)
        assertEquals(listOf(b27), mixed.show(NewsFilter(sources = setOf("gone", "y"))))
    }
}
