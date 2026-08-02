package com.lilott8apps.simpleorthodoxy.data.catalog

import androidx.room.Dao
import androidx.room.Query

@Dao
interface CatalogDao {

    /** Alphabetical list for a catalog; used to build the AlphabetScrollView. */
    @Query(
        "SELECT id, name FROM catalog_entries WHERE category = :category " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    suspend fun listByCategory(category: String): List<CatalogListItem>

    /** Full row for a single item, or null if the id is unknown. */
    @Query("SELECT * FROM catalog_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): CatalogEntryEntity?

    /** Id + name for a set of ids (e.g. the followed items), alphabetical. */
    @Query(
        "SELECT id, name FROM catalog_entries WHERE id IN (:ids) " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    suspend fun namesByIds(ids: Collection<String>): List<CatalogListItem>

    /** Writes the fetched content back onto the row, stamping the cache time. */
    @Query(
        "UPDATE catalog_entries SET content = :content, image_url = :imageUrl, " +
            "cached_at = :cachedAt WHERE id = :id"
    )
    suspend fun updateCache(id: String, content: String, imageUrl: String?, cachedAt: Long)
}
