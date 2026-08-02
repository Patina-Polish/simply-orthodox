package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogApiException
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogCategory
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogDao
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogDetailSource
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogEntryEntity
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogListItem
import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** In-memory [CatalogDao] backed by a mutable row map. */
private class FakeDao(rows: List<CatalogEntryEntity>) : CatalogDao {
    val rows = rows.associateBy { it.id }.toMutableMap()

    override suspend fun listByCategory(category: String): List<CatalogListItem> =
        rows.values.filter { it.category == category }
            .sortedBy { it.name.lowercase() }
            .map { CatalogListItem(it.id, it.name) }

    override suspend fun findById(id: String): CatalogEntryEntity? = rows[id]

    override suspend fun namesByIds(ids: Collection<String>): List<CatalogListItem> =
        rows.values.filter { it.id in ids }
            .sortedBy { it.name.lowercase() }
            .map { CatalogListItem(it.id, it.name) }

    override suspend fun updateCache(id: String, content: String, imageUrl: String?, cachedAt: Long) {
        rows[id]?.let { rows[id] = it.copy(content = content, imageUrl = imageUrl, cachedAt = cachedAt) }
    }
}

/** Counts fetches and returns a fixed body (or throws). */
private class FakeSource(
    private val body: String = """{"content":"fresh body","image":"http://img/x.png"}""",
    private val failTimes: Int = 0,
) : CatalogDetailSource {
    var calls = 0
        private set

    override fun fetch(apiPath: String): String {
        calls++
        if (calls <= failTimes) throw CatalogApiException("network down")
        return body
    }
}

class CatalogRepositoryTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000_000_000_000L

    private fun row(
        id: String = "athanasius",
        name: String = "Athanasius",
        content: String? = null,
        cachedAt: Long = 0L,
    ) = CatalogEntryEntity(
        id = id,
        category = CatalogCategory.SAINTS.storageValue,
        name = name,
        apiPath = "saints/$id",
        content = content,
        imageUrl = if (content != null) "http://img/cached.png" else null,
        cachedAt = cachedAt,
    )

    private fun repo(dao: CatalogDao, source: CatalogDetailSource) =
        CatalogRepository(dao, source, now = { now })

    @Test
    fun freshCacheIsServedWithoutFetching() = runBlocking {
        val source = FakeSource()
        val repo = repo(FakeDao(listOf(row(content = "cached body", cachedAt = now - day))), source)

        val detail = repo.detail("athanasius")

        assertEquals(0, source.calls)
        assertEquals("cached body", detail.content)
    }

    @Test
    fun neverCachedTriggersFetchAndStores() = runBlocking {
        val source = FakeSource()
        val dao = FakeDao(listOf(row(content = null, cachedAt = 0L)))
        val repo = repo(dao, source)

        val detail = repo.detail("athanasius")

        assertEquals(1, source.calls)
        assertEquals("fresh body", detail.content)
        // Row was updated with the fetched content + stamp.
        assertEquals("fresh body", dao.rows["athanasius"]?.content)
        assertEquals(now, dao.rows["athanasius"]?.cachedAt)
    }

    @Test
    fun expiredCacheIsRefetched() = runBlocking {
        val source = FakeSource()
        // Cached 15 days ago; TTL is 14 days.
        val repo = repo(FakeDao(listOf(row(content = "stale", cachedAt = now - 15 * day))), source)

        val detail = repo.detail("athanasius")

        assertEquals(1, source.calls)
        assertEquals("fresh body", detail.content)
    }

    @Test
    fun fetchFailureFallsBackToStaleContent() = runBlocking {
        val source = FakeSource(failTimes = 1)
        val repo = repo(FakeDao(listOf(row(content = "stale", cachedAt = now - 30 * day))), source)

        val detail = repo.detail("athanasius")

        assertEquals(1, source.calls)
        assertEquals("stale", detail.content) // served despite the failed refresh
    }

    @Test
    fun fetchFailureWithNoCacheThrows() {
        val source = FakeSource(failTimes = 1)
        val repo = repo(FakeDao(listOf(row(content = null, cachedAt = 0L))), source)

        assertThrows(CatalogApiException::class.java) {
            runBlocking { repo.detail("athanasius") }
        }
    }

    @Test
    fun unknownIdThrows() {
        val repo = repo(FakeDao(emptyList()), FakeSource())
        assertThrows(CatalogApiException::class.java) {
            runBlocking { repo.detail("nobody") }
        }
    }

    @Test
    fun listIsAlphabeticalForCategory() = runBlocking {
        val dao = FakeDao(
            listOf(
                row(id = "basil", name = "Basil"),
                row(id = "anna", name = "Anna"),
                row(id = "zoe", name = "Zoe"),
            ),
        )
        val names = repo(dao, FakeSource()).list(CatalogCategory.SAINTS).map { it.name }
        assertEquals(listOf("Anna", "Basil", "Zoe"), names)
    }
}
