package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.catalog.CatalogDao
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogEntryEntity
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class FakeDao(
    private val rows: List<CatalogEntryEntity>,
    private val linked: List<CatalogListItem> = emptyList(),
) : CatalogDao {
    override suspend fun listByCategory(category: String) =
        rows.filter { it.category == category }.map { CatalogListItem(it.id, it.name, it.image) }

    override suspend fun findById(id: String) = rows.find { it.id == id }
    override suspend fun linkedTo(id: String) = linked
    override suspend fun namesByIds(ids: Collection<String>) = error("unused")
}

/** The queries themselves are covered by `tools/test_import_catalog.py`. */
class CatalogRepositoryTest {

    private fun entry(id: String, category: String, image: String? = null) =
        CatalogEntryEntity(id, category, "Name", "", "Body", "", image, "Credit $id")

    private val saint = entry("saint:Q1", "saint")
    private val icon = entry("icon:a", "icon", "own.webp")

    @Test
    fun `a saint shows its first icon and credits it too`() = runBlocking {
        val icons = listOf(CatalogListItem("icon:a", "A", "own.webp"), CatalogListItem("icon:c", "C", "c.webp"))
        val detail = CatalogRepository(FakeDao(listOf(saint, icon), icons)).detail("saint:Q1")!!
        assertEquals("own.webp", detail.image)
        assertEquals("Credit saint:Q1\n\nCredit icon:a", detail.credit)
    }

    @Test
    fun `a saint without icons has no image`() = runBlocking {
        assertNull(CatalogRepository(FakeDao(listOf(saint))).detail("saint:Q1")!!.image)
    }

    @Test
    fun `an icon shows its own image`() = runBlocking {
        val saints = listOf(CatalogListItem("saint:Q1", "Name"))
        val detail = CatalogRepository(FakeDao(listOf(icon), saints)).detail("icon:a")!!
        assertEquals("own.webp", detail.image)
        assertEquals("Credit icon:a", detail.credit)
        assertEquals(saints, detail.linked)
    }

    @Test
    fun `an entry no longer in the catalog is null`() = runBlocking {
        assertNull(CatalogRepository(FakeDao(listOf(saint))).detail("saint-nicholas-of-myra"))
    }
}
