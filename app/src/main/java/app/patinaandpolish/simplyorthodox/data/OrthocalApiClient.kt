package app.patinaandpolish.simplyorthodox.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Blocking HTTP GET shared by the API clients; throws [IOException] on non-2xx. */
internal fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15_000
        readTimeout = 15_000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "SimplyOrthodox-Android")
    }
    try {
        if (connection.responseCode !in 200..299) {
            throw IOException("HTTP ${connection.responseCode} while fetching $url")
        }
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

/** Supplies the raw JSON for a calendar day; implemented by the network client. */
interface DaySource {
    fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String
}

/**
 * Fetches a day's liturgical information from the orthocal.info REST API.
 *
 * The API exposes two calendars:
 *  - `gregorian` — the New (Revised Julian) calendar
 *  - `julian`    — the Old (Julian) calendar
 */
class OrthocalApiClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
) : DaySource {

    override fun fetchJson(useJulian: Boolean, year: Int, month: Int, day: Int): String {
        val calendar = if (useJulian) "julian" else "gregorian"
        return httpGet("$baseUrl/$calendar/$year/$month/$day/")
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://orthocal.info/api"
    }
}
