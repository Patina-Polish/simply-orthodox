package com.lilott8apps.simpleorthodoxy.data.catalog

import org.json.JSONObject

/** Parsed detail payload ready to render. */
data class CatalogDetail(
    val content: String,
    val imageUrl: String?,
)

/**
 * Parses a catalog item's detail JSON into [CatalogDetail]. Pure and
 * host-testable (uses `org.json`), mirroring
 * [com.lilott8apps.simpleorthodoxy.data.OrthocalParser].
 *
 * ⚠️ ASSUMED RESPONSE SHAPE — the real detail endpoint is not yet known. This
 * reads the first present of a few likely keys so it survives common shapes;
 * tighten it once a sample response is in hand. Keep all response coupling here.
 */
object CatalogDetailParser {

    fun parse(json: String): CatalogDetail {
        // ponytail: single key each; the detail API is undefined. Add alternates
        // when a real response uses different names.
        val root = JSONObject(json)
        return CatalogDetail(
            content = root.optStringOrNull("content") ?: root.toString(),
            imageUrl = root.optStringOrNull("image"),
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }
}
