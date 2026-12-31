package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.KeyValueStore
import app.patinaandpolish.simplyorthodox.data.NewsParser
import app.patinaandpolish.simplyorthodox.data.NewsRepository
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class NewsRepositoryTest {

    private class FakeStore : KeyValueStore {
        val map = HashMap<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }

    private val store = FakeStore()
    private val choices = FakeStore()
    private var clock = 1_000_000_000_000L
    private var fetches = 0
    private var response: () -> String = { feed("First") }
    private val repository = NewsRepository(
        store = store,
        choices = choices,
        fetch = { fetches++; response() },
        now = { clock },
    )

    private fun feed(title: String) = """
        {"updated":"2026-12-27T18:17:00Z",
         "sources":[{"id":"oca","name":"Orthodox Church in America"}],
         "items":[{"source":"oca","title":"$title","url":"https://www.oca.org/1",
                   "published":"2026-12-23T01:33:01Z","excerpt":"Text"}]}
    """.trimIndent()

    private fun load() = runBlocking { repository.load() }

    private fun loadedTitle() = load().items.single().title

    @Test
    fun parsesFeedAndSourceNames() {
        val feed = NewsParser.parse(feed("Headline"))
        assertEquals(Instant.parse("2026-12-27T18:17:00Z"), feed.updated)
        val item = feed.items.single()
        assertEquals("Orthodox Church in America", item.source.name)
        assertEquals("Headline", item.title)
        assertEquals("https://www.oca.org/1", item.url)
        assertEquals(Instant.parse("2026-12-23T01:33:01Z"), item.published)
        assertEquals("Text", item.excerpt)
    }

    private fun parseSource(fields: String) = NewsParser.parse(
        """{"updated":"2026-12-27T18:17:00Z","items":[],
            "sources":[{"id":"oca","name":"Orthodox Church in America"$fields}]}"""
    ).sources.single()

    @Test
    fun parsesShortNameAndColor() {
        val source = parseSource(""","short":"OCA","color":"#2E7D32"""")
        assertEquals("OCA", source.short)
        assertEquals(0xFF2E7D32.toInt(), source.color)
    }

    @Test
    fun oldFeedWithoutColors() {
        val source = parseSource("")
        assertEquals("Orthodox Church in America", source.short)
        assertNull(source.color)
    }

    @Test
    fun badColorIsIgnored() = assertNull(parseSource(""","color":"red"""").color)

    @Test
    fun parsesTopics() {
        val feed = NewsParser.parse(
            """{"updated":"2026-12-27T18:17:00Z","sources":[],
                "topics":[{"id":"theology","name":"Theology"}],
                "items":[{"source":"oca","title":"T","url":"https://a.example/","topics":["theology","gone"],
                          "published":"2026-12-23T01:33:01Z"}]}"""
        )
        assertEquals(listOf("Theology"), feed.topics.map { it.name })
        assertEquals(feed.topics, feed.items.single().topics)
    }

    @Test
    fun oldFeedWithoutTopics() {
        val feed = NewsParser.parse(feed("Headline"))
        assertEquals(0, feed.topics.size)
        assertEquals(0, feed.items.single().topics.size)
    }

    @Test
    fun remembersSelectedTopicsApartFromSources() {
        repository.selectedTopics = setOf("theology")
        assertEquals(setOf("theology"), NewsRepository(store, choices, fetch = { "" }).selectedTopics)
        assertEquals(emptySet<String>(), repository.selectedSources)
    }

    /** They're read as the app opens, so they can't share the big file the news is in. */
    @Test
    fun keepsChoicesApartFromTheNews() {
        load()
        repository.selectedSources = setOf("oca")
        repository.selectedTopics = setOf("theology")
        assertEquals(setOf("news_json", "news_checked_at"), store.map.keys)
        assertEquals(setOf("news_sources", "news_topics"), choices.map.keys)
    }

    @Test
    fun remembersSelectedSources() {
        assertEquals(emptySet<String>(), repository.selectedSources)
        repository.selectedSources = setOf("oca", "iocc")
        val reopened = NewsRepository(store, choices, fetch = { "" })
        assertEquals(setOf("oca", "iocc"), reopened.selectedSources)
        reopened.selectedSources = emptySet()
        assertEquals(emptySet<String>(), repository.selectedSources)
    }

    @Test
    fun skipsUnsafeOrBrokenItems() {
        fun item(title: String, url: String, published: String) =
            """{"source":"new","title":"$title","url":"$url","published":"$published"}"""
        val date = "2026-12-23T01:33:01Z"
        val feed = NewsParser.parse(
            """{"updated":"$date","sources":[],"items":[
                ${item("script", "javascript:alert(1)", date)},
                ${item(" ", "https://a.example/", date)},
                ${item("bad date", "https://a.example/", "soon")},
                ${item("good", "https://a.example/", date)}]}"""
        )
        val good = feed.items.single()
        assertEquals("good", good.title)
        assertEquals("new", good.source.name) // no name listed: falls back to the id
        assertEquals("", good.excerpt)
    }

    @Test
    fun servesCacheWithinTwoHours() {
        load()
        clock += TWO_HOURS - 60_000
        assertEquals("First", loadedTitle())
        assertEquals(1, fetches)
    }

    @Test
    fun refetchesAfterTwoHours() {
        load()
        clock += TWO_HOURS
        response = { feed("Second") }
        assertEquals("Second", loadedTitle())
        assertEquals(2, fetches)
    }

    @Test
    fun refetchesWhenClockMovedBack() {
        load()
        clock -= 60_000
        load()
        assertEquals(2, fetches)
    }

    @Test
    fun fallsBackToCacheOffline() {
        load()
        clock += TWO_HOURS
        response = { throw IOException("offline") }
        assertEquals("First", loadedTitle())
        assertEquals("First", loadedTitle())
        assertEquals(3, fetches) // a failure isn't remembered, so each load tries again
    }

    @Test
    fun badResponseDoesNotReplaceCache() {
        load()
        clock += TWO_HOURS
        response = { "<html>" }
        assertEquals("First", loadedTitle())
        assertEquals(feed("First"), store.map["news_json"])
    }

    @Test
    fun throwsWhenOfflineWithNoCache() {
        response = { throw IOException("offline") }
        assertThrows(IOException::class.java) { load() }
    }

    @Test
    fun recoversFromCorruptCache() {
        store.map["news_json"] = "{"
        store.map["news_checked_at"] = clock.toString()
        assertEquals("First", loadedTitle())
        assertEquals(1, fetches)
    }

    @Test
    fun savedCopyIsReadableWithoutFetching() {
        assertNull(runBlocking { repository.saved() })
        load()
        clock += TWO_HOURS // expired, but still worth showing while a refresh runs
        assertEquals("First", runBlocking { repository.saved() }?.items?.single()?.title)
        assertEquals(1, fetches)
    }

    private companion object {
        const val TWO_HOURS = 2 * 60 * 60 * 1000L
    }
}
