package app.patinaandpolish.simplyorthodox.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses the JSON returned by the orthocal.info day endpoints into an [OrthoDay].
 *
 * Kept free of any Android dependencies so it can be exercised by host-side
 * unit tests using the same `org.json` API that ships with Android.
 */
object OrthocalParser {

    fun parse(json: String): OrthoDay = parse(JSONObject(json))

    fun parse(obj: JSONObject): OrthoDay = OrthoDay(
        year = obj.optInt("year"),
        month = obj.optInt("month"),
        day = obj.optInt("day"),
        weekday = obj.optInt("weekday"),
        tone = obj.optInt("tone"),
        titles = stringList(obj.optJSONArray("titles")),
        summaryTitle = obj.optStringOrNull("summary_title"),
        feastLevelDescription = obj.optStringOrNull("feast_level_description"),
        feasts = stringList(obj.optJSONArray("feasts")),
        fastLevelDesc = obj.optStringOrNull("fast_level_desc"),
        fastExceptionDesc = obj.optStringOrNull("fast_exception_desc"),
        saints = stringList(obj.optJSONArray("saints")),
        readings = readingList(obj.optJSONArray("readings")),
        feastLevel = obj.optInt("feast_level"),
        fastAbstentions = obj.optJSONArray("fast_abstentions")?.let(::stringList),
    )

    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty() && value != "null") result.add(value)
        }
        return result
    }

    private fun readingList(array: JSONArray?): List<Reading> {
        if (array == null) return emptyList()
        val result = ArrayList<Reading>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val display = item.optStringOrNull("display") ?: continue
            val verses = verses(item.optJSONArray("passage"))
            // No book is how orthocal sends the composites translated by Archimandrite Ephrem
            // Lash, whose copyright doesn't let us show them.
            val copyrighted = verses.any { it.book.isBlank() }
            result.add(
                Reading(
                    source = item.optString("source", ""),
                    display = display,
                    shortDisplay = item.optStringOrNull("short_display") ?: display,
                    description = item.optString("description", ""),
                    passage = if (copyrighted) emptyList() else verses,
                    copyrighted = copyrighted,
                )
            )
        }
        return result
    }

    private fun verses(array: JSONArray?): List<Verse> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            Verse(
                book = item.optString("book", ""),
                chapter = item.optInt("chapter"),
                verse = item.optInt("verse"),
                text = item.optString("content", "").trim(),
                startsParagraph = item.optBoolean("paragraph_start"),
            )
        }
    }

    /** Like [JSONObject.optString] but returns null for missing or JSON-null values. */
    private fun JSONObject.optStringOrNull(name: String): String? {
        if (isNull(name)) return null
        val value = optString(name, "").trim()
        return value.ifEmpty { null }
    }
}
