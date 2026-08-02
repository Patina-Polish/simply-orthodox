package com.lilott8apps.simpleorthodoxy.data.catalog

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The two browsable catalogs reachable from the hamburger menu. Stored as the
 * [CatalogEntryEntity.category] string so a single pre-seeded table can hold both.
 */
enum class CatalogCategory(val storageValue: String) {
    ICONS("icon"),
    SAINTS("saint"),
}

/**
 * One row of the pre-seeded catalog database.
 *
 * ⚠️ ASSUMED SCHEMA — adjust the column names/types here to match the real
 * bundled `.db` once it's provided. Because the DB is loaded via
 * `createFromAsset`, Room validates these columns against the shipped table at
 * runtime; a mismatch throws. Keep all schema coupling confined to this class.
 *
 * Seeded fields (present in the shipped DB): [id], [category], [name], [apiPath].
 * Cache fields (written by the app after a fetch, nullable/zero when unseeded):
 * [content], [imageUrl], [cachedAt].
 */
@Entity(tableName = "catalog_entries")
data class CatalogEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "name")
    val name: String,
    /** The API request to follow for this item's detail content. */
    @ColumnInfo(name = "api_path")
    val apiPath: String,
    /** Cached detail body (text/HTML). Null until first fetched. */
    @ColumnInfo(name = "content")
    val content: String? = null,
    /** Cached image URL parsed from the detail response. Null when none. */
    @ColumnInfo(name = "image_url")
    val imageUrl: String? = null,
    /** Epoch millis of the last successful fetch; 0 means never fetched. */
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long = 0L,
)

/** Lightweight projection for the alphabet list (no heavy content column). */
data class CatalogListItem(
    val id: String,
    val name: String,
)
