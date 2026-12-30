package app.patinaandpolish.simplyorthodox.data.catalog

import androidx.room.Dao
import androidx.room.Query

@Dao
interface CatalogDao {

    /** Alphabetical list for a catalog; used to build the AlphabetScrollView. */
    @Query(
        "SELECT id, name, image, alt_names, feast_days FROM catalog_entries WHERE category = :category " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    suspend fun listByCategory(category: String): List<CatalogListItem>

    /** Full row for a single item, or null if the id is unknown. */
    @Query("SELECT * FROM catalog_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): CatalogEntryEntity?

    /** The icons of a saint, or the saints on an icon. */
    @Query(
        "SELECT id, name, image FROM catalog_entries WHERE id IN (" +
            "SELECT icon_id FROM icon_saints WHERE saint_id = :id " +
            "UNION SELECT saint_id FROM icon_saints WHERE icon_id = :id) " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    suspend fun linkedTo(id: String): List<CatalogListItem>

    /** The items with these ids and what's needed to match them to a day, alphabetical. */
    @Query(
        "SELECT id, name, image, alt_names, feast_days FROM catalog_entries WHERE id IN (:ids) " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    suspend fun namesByIds(ids: Collection<String>): List<CatalogListItem>
}
