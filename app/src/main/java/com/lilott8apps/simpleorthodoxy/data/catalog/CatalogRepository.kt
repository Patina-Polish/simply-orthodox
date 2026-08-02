package com.lilott8apps.simpleorthodoxy.data.catalog

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Render-ready detail plus its display name. */
data class CatalogItemDetail(
    val id: String,
    val name: String,
    val content: String,
    val imageUrl: String?,
)

/**
 * Cache orchestrator for the browsable catalogs, modelled on
 * [com.lilott8apps.simpleorthodoxy.data.OrthoRepository]:
 *
 *  1. The list comes straight from the pre-seeded DB.
 *  2. A detail read is **DB-first**. If the row's cached content is present and
 *     younger than [CACHE_TTL_MILLIS], it's returned as-is. Otherwise (never
 *     fetched, or expired) the [source] is hit, the row is updated, and the
 *     fresh content returned. On a network failure with stale content present,
 *     the stale copy is served rather than failing.
 *
 * All DB and network work runs on [Dispatchers.IO]; callers stay non-blocking.
 */
class CatalogRepository(
    private val dao: CatalogDao,
    private val source: CatalogDetailSource,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun list(category: CatalogCategory): List<CatalogListItem> =
        withContext(Dispatchers.IO) { dao.listByCategory(category.storageValue) }

    /**
     * Returns the detail for [id], fetching/refreshing as needed. Throws if the
     * id is unknown, or if it has never been cached and the fetch fails.
     */
    suspend fun detail(id: String): CatalogItemDetail = withContext(Dispatchers.IO) {
        val row = dao.findById(id)
            ?: throw CatalogApiException("No catalog entry for id=$id")

        if (row.isFresh(now())) {
            return@withContext row.toDetail(row.content!!, row.imageUrl)
        }

        try {
            val parsed = CatalogDetailParser.parse(source.fetch(row.apiPath))
            dao.updateCache(row.id, parsed.content, parsed.imageUrl, now())
            row.toDetail(parsed.content, parsed.imageUrl)
        } catch (e: Exception) {
            // Fall back to stale content when a refresh fails; only surface the
            // error when there is nothing cached to show.
            row.content?.let { return@withContext row.toDetail(it, row.imageUrl) }
            throw e
        }
    }

    private fun CatalogEntryEntity.isFresh(nowMillis: Long): Boolean =
        content != null && cachedAt > 0L && (nowMillis - cachedAt) < CACHE_TTL_MILLIS

    private fun CatalogEntryEntity.toDetail(body: String, image: String?): CatalogItemDetail =
        CatalogItemDetail(id = id, name = name, content = body, imageUrl = image)

    companion object {
        /** Cached detail is considered fresh for two weeks. */
        const val CACHE_TTL_MILLIS = 14L * 24 * 60 * 60 * 1000

        fun create(context: Context): CatalogRepository =
            CatalogRepository(
                dao = CatalogDatabase.create(context).catalogDao(),
                source = CatalogApiClient(),
            )
    }
}
