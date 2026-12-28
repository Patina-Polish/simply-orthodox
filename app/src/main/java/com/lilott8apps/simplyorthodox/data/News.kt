package com.lilott8apps.simplyorthodox.data

import android.content.Context
import java.time.Instant
import java.time.format.DateTimeParseException
import org.json.JSONObject

/** One headline. [source] is the outlet's display name; [excerpt] may be blank. */
data class NewsItem(
    val source: String,
    val title: String,
    val url: String,
    val published: Instant,
    val excerpt: String,
)

/** [updated] is when the publishing job last ran, not when the app fetched it. */
data class NewsFeed(val updated: Instant, val items: List<NewsItem>)

/** Parses the `news.json` built by `news/build.py`, skipping unusable items. */
object NewsParser {

    fun parse(json: String): NewsFeed {
        val root = JSONObject(json)
        val sources = root.getJSONArray("sources")
        val names = (0 until sources.length()).map(sources::getJSONObject)
            .associate { it.getString("id") to it.getString("name") }
        val items = root.getJSONArray("items")
        return NewsFeed(
            updated = Instant.parse(root.getString("updated")),
            items = (0 until items.length()).mapNotNull { parseItem(items.getJSONObject(it), names) },
        )
    }

    private fun parseItem(json: JSONObject, names: Map<String, String>): NewsItem? {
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
        return NewsItem(names[source] ?: source, title, url, published, json.optString("excerpt"))
    }
}

/**
 * Loads the news file, checking for a new one at most every two hours. The app
 * reads only this file and never the outlets themselves; see CLAUDE.md.
 */
// ponytail: no in-memory layer, the file is ~40 KB and only parsed when the pane opens.
class NewsRepository(
    private val store: KeyValueStore,
    private val fetch: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** The saved copy, however old, or null. Lets the UI show something before [load]. */
    fun saved(): NewsFeed? =
        store.getString(KEY_JSON)?.let { runCatching { NewsParser.parse(it) }.getOrNull() }

    /** Blocking. Falls back to the saved copy; throws only if there is nothing to show. */
    fun load(): NewsFeed {
        val saved = saved()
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
        private const val NEWS_URL = "https://lilott8.github.io/simply-orthodox/news.json"
        private const val MAX_AGE_MILLIS = 2 * 60 * 60 * 1000L
        private const val KEY_JSON = "news_json"
        private const val KEY_CHECKED_AT = "news_checked_at"

        fun create(context: Context) =
            NewsRepository(PrefsKeyValueStore(context), fetch = { httpGet(NEWS_URL) })
    }
}
