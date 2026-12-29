package app.patinaandpolish.simplyorthodox.data.catalog

import android.content.Context

/** One entry and what it's linked to: a saint's icons, or the saints on an icon. */
data class CatalogItemDetail(
    val entry: CatalogEntryEntity,
    val linked: List<CatalogListItem>,
    /** An icon's own image, or a saint's first icon. */
    val image: String?,
    /** Credits for everything shown: the entry, and a borrowed image. */
    val credit: String,
)

/** Reads the shipped catalog. Works offline; only images need a connection. */
class CatalogRepository(private val dao: CatalogDao) {

    suspend fun list(category: CatalogCategory): List<CatalogListItem> =
        dao.listByCategory(category.storageValue)

    /** Null when the catalog has no such entry, e.g. one removed by an update. */
    suspend fun detail(id: String): CatalogItemDetail? {
        val entry = dao.findById(id) ?: return null
        val linked = dao.linkedTo(id)
        if (entry.image != null) return CatalogItemDetail(entry, linked, entry.image, entry.credit)
        val icon = linked.firstOrNull { it.image != null }?.let { dao.findById(it.id) }
        return CatalogItemDetail(
            entry, linked, icon?.image, listOfNotNull(entry.credit, icon?.credit).joinToString("\n\n"),
        )
    }

    companion object {
        fun create(context: Context): CatalogRepository =
            CatalogRepository(CatalogDatabase.create(context).catalogDao())
    }
}
