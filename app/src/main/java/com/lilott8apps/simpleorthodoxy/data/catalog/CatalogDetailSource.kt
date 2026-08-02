package com.lilott8apps.simpleorthodoxy.data.catalog

import com.lilott8apps.simpleorthodoxy.data.httpGet

/** Supplies the raw detail JSON for a catalog item; implemented by the network client. */
interface CatalogDetailSource {
    /**
     * Fetches the raw response for [apiPath] (the value seeded on the row). An
     * absolute URL is used as-is; otherwise it is resolved against the base URL.
     */
    fun fetch(apiPath: String): String
}

/**
 * Fetches a catalog item's detail payload. Mirrors [com.lilott8apps.simpleorthodoxy.data.OrthocalApiClient]:
 * blocking `HttpURLConnection`, intended to be called from an IO dispatcher.
 *
 * ⚠️ The detail endpoint/host is not yet pinned down. [DEFAULT_BASE_URL] is a
 * placeholder; if the seeded `api_path` values are absolute URLs the base is
 * unused, so this stays correct either way until the real endpoint is known.
 */
class CatalogApiClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CatalogDetailSource {

    override fun fetch(apiPath: String): String {
        val url = if (apiPath.startsWith("http://") || apiPath.startsWith("https://")) {
            apiPath
        } else {
            "$baseUrl/${apiPath.trimStart('/')}"
        }
        return httpGet(url)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://orthocal.info/api"
    }
}

class CatalogApiException(message: String, cause: Throwable? = null) : Exception(message, cause)
