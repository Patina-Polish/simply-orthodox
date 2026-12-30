package app.patinaandpolish.simplyorthodox.data.catalog

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.Normalizer

/**
 * The two browsable catalogs reachable from the hamburger menu. Stored as the
 * [CatalogEntryEntity.category] string so a single pre-seeded table can hold both.
 */
enum class CatalogCategory(val storageValue: String) {
    ICONS("icon"),
    SAINTS("saint"),
}

/**
 * One approved saint or icon. The rows ship in `assets/catalog.db`, written by
 * `tools/import_catalog.py`; the app never changes them. A change to these columns
 * needs a new database version and a matching change in that script.
 */
@Entity(tableName = "catalog_entries")
data class CatalogEntryEntity(
    /** `saint:<Wikidata id>` or `icon:<hash>`. Favorites are saved by it, so it's permanent. */
    @PrimaryKey
    val id: String,
    val category: String,
    val name: String,
    /** Other names, one per line, for search; empty when none. */
    @ColumnInfo(name = "alt_names")
    val altNames: String,
    /** Empty for most icons. */
    val body: String,
    /** Comma-separated `MM-DD`; empty when unknown. */
    @ColumnInfo(name = "feast_days")
    val feastDays: String,
    /** File name under [IMAGE_BASE_URL]. Icons only. */
    val image: String?,
    /** Whose work this is and its license; must be shown with the entry. */
    val credit: String,
)

/** An icon and a saint it shows. */
@Entity(tableName = "icon_saints", primaryKeys = ["icon_id", "saint_id"])
data class IconSaintEntity(
    @ColumnInfo(name = "icon_id")
    val iconId: String,
    @ColumnInfo(name = "saint_id")
    val saintId: String,
)

/** What a list row needs. */
data class CatalogListItem(
    val id: String,
    val name: String,
    val image: String? = null,
    /** Loaded only where names are matched: the browsable lists and follow alerts. */
    @ColumnInfo(name = "alt_names")
    val altNames: String? = null,
    /** Loaded wherever [altNames] is. */
    @ColumnInfo(name = "feast_days")
    val feastDays: String? = null,
)

/** Words people put around a name that the catalog mostly leaves out. */
private val TITLES = setOf("saint", "saints", "st", "holy", "apostle", "of", "the", "seventy")

/**
 * Items whose names have every word of [query], in any order, ignoring case, accents
 * and [TITLES]. A query of nothing but titles is searched as typed.
 */
fun List<CatalogListItem>.matching(query: String): List<CatalogListItem> {
    val words = query.folded().split(NOT_WORD).filter { it.isNotEmpty() }
        .let { all -> (all - TITLES).ifEmpty { all } }
    return if (words.isEmpty()) this
    else filter { item -> "${item.name}\n${item.altNames.orEmpty()}".folded().let { names -> words.all { it in names } } }
}

private val ACCENTS = Regex("\\p{Mn}+")
internal val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

internal fun String.folded() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()

/**
 * Where the scraper repo publishes the images.
 * ponytail: github.io address; move to a domain we own before a public release
 * (docs/ROADMAP.md), because installed apps keep using it.
 */
const val IMAGE_BASE_URL = "https://lilott8.github.io/ortho-crawler/icons/"
