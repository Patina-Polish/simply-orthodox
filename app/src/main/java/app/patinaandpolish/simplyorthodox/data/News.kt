package app.patinaandpolish.simplyorthodox.data

import android.content.Context
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * An outlet. [short] is its badge text. [color] is opaque ARGB that white text reads
 * on, or null if the feed gave none.
 */
data class NewsSource(val id: String, val name: String, val short: String, val color: Int?)

/** What a post is about, from the feed's own list, so it can change without an app update. */
data class NewsTopic(val id: String, val name: String)

/** One headline. [excerpt] may be blank and [topics] empty. */
data class NewsItem(
    val source: NewsSource,
    val title: String,
    val url: String,
    val published: Instant,
    val excerpt: String,
    val topics: List<NewsTopic>,
)

/** [updated] is when the publishing job last ran, not when the app fetched it. */
data class NewsFeed(
    val updated: Instant,
    val sources: List<NewsSource>,
    val topics: List<NewsTopic>,
    val items: List<NewsItem>,
)

/** Parses the `news.json` built by `news/build.py`, skipping unusable items. */
object NewsParser {

    private val HEX_COLOR = Regex("#[0-9A-Fa-f]{6}")

    fun parse(json: String): NewsFeed {
        val root = JSONObject(json)
        val sourceList = root.getJSONArray("sources")
        val sources = (0 until sourceList.length()).map { parseSource(sourceList.getJSONObject(it)) }
        val byId = sources.associateBy { it.id }
        val topicList = root.optJSONArray("topics") ?: JSONArray() // absent in older saved copies
        val topics = (0 until topicList.length()).map(topicList::getJSONObject)
            .map { NewsTopic(it.getString("id"), it.getString("name")) }
        val items = root.getJSONArray("items")
        return NewsFeed(
            updated = Instant.parse(root.getString("updated")),
            sources = sources,
            topics = topics,
            items = (0 until items.length()).mapNotNull { parseItem(items.getJSONObject(it), byId, topics) },
        )
    }

    private fun parseSource(json: JSONObject): NewsSource {
        val name = json.getString("name")
        val color = json.optString("color").takeIf(HEX_COLOR::matches)
        return NewsSource(
            id = json.getString("id"),
            name = name,
            short = json.optString("short").ifBlank { name },
            color = color?.let { 0xFF000000.toInt() or it.drop(1).toInt(16) },
        )
    }

    private fun parseItem(
        json: JSONObject,
        sources: Map<String, NewsSource>,
        topics: List<NewsTopic>,
    ): NewsItem? {
        val title = json.optString("title")
        val url = json.optString("url")
        // Links get handed to other apps, so only let web addresses through.
        if (title.isBlank() || !(url.startsWith("https://") || url.startsWith("http://"))) return null
        val published = try {
            Instant.parse(json.optString("published"))
        } catch (_: DateTimeParseException) {
            return null
        }
        val source = json.optString("source")
        val topicIds = json.optJSONArray("topics") ?: JSONArray()
        return NewsItem(
            source = sources[source] ?: NewsSource(source, source, source, null),
            title = title,
            url = url,
            published = published,
            excerpt = json.optString("excerpt"),
            topics = (0 until topicIds.length()).mapNotNull { i ->
                topics.find { it.id == topicIds.optString(i) }
            },
        )
    }
}

/**
 * Loads the news file, checking for a new one at most every two hours. The app
 * reads only this file and never the outlets themselves; see CLAUDE.md. Safe to call
 * from any thread.
 */
// ponytail: no in-memory layer, the file is well under 1 MB and only parsed when the pane opens.
class NewsRepository(
    private val store: KeyValueStore,
    private val choices: KeyValueStore,
    private val fetch: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** Ids of the outlets the user picked in the News pane; none means all of them. */
    var selectedSources: Set<String>
        get() = ids(KEY_SOURCES)
        set(value) = choices.putString(KEY_SOURCES, value.joinToString(","))

    /** The same for topics; may include [UNLABELED]. */
    var selectedTopics: Set<String>
        get() = ids(KEY_TOPICS)
        set(value) = choices.putString(KEY_TOPICS, value.joinToString(","))

    private fun ids(key: String) =
        choices.getString(key).orEmpty().split(",").filter { it.isNotEmpty() }.toSet()

    /** The saved copy, however old, or null. Lets the UI show something before [load]. */
    suspend fun saved(): NewsFeed? = withContext(Dispatchers.IO) { readSaved() }

    private fun readSaved(): NewsFeed? =
        store.getString(KEY_JSON)?.let { runCatching { NewsParser.parse(it) }.getOrNull() }

    /** Falls back to the saved copy; throws only if there is nothing to show. */
    suspend fun load(): NewsFeed = withContext(Dispatchers.IO) { loadBlocking() }

    private fun loadBlocking(): NewsFeed {
        val saved = readSaved()
        val age = now() - (store.getString(KEY_CHECKED_AT)?.toLongOrNull() ?: 0L)
        // A negative age means the clock moved back, so the saved time means nothing.
        if (saved != null && age in 0 until MAX_AGE_MILLIS) return saved
        return try {
            val json = fetch()
            NewsParser.parse(json).also { // throws before saving if malformed
                store.putString(KEY_JSON, json)
                store.putString(KEY_CHECKED_AT, now().toString())
            }
        } catch (e: Exception) {
            saved ?: throw e
        }
    }

    companion object {
        // Move this to a domain we own before a public release; see docs/ROADMAP.md.
        private const val NEWS_URL = "https://patina-polish.github.io/simply-orthodox/news.json"
        private const val MAX_AGE_MILLIS = 2 * 60 * 60 * 1000L
        private const val CHOICES_FILE = "app.patinaandpolish.simplyorthodox.NewsChoices"
        private const val KEY_JSON = "news_json"
        private const val KEY_CHECKED_AT = "news_checked_at"
        private const val KEY_SOURCES = "news_sources"
        private const val KEY_TOPICS = "news_topics"

        fun create(context: Context) =
            NewsRepository(
                store = PrefsKeyValueStore(context),
                choices = PrefsKeyValueStore(context, CHOICES_FILE),
                fetch = { httpGet(NEWS_URL) },
            )
    }
}
