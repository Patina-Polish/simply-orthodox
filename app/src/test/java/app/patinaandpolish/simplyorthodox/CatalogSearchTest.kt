package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.matching
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogSearchTest {

    private val items = listOf("Abbán", "Mary of Egypt", "Moses the Black").map { CatalogListItem(it, it) }

    private fun search(query: String) = items.matching(query).map { it.name }

    @Test
    fun `ignores case and accents`() = assertEquals(listOf("Abbán"), search("ABBAN"))

    @Test
    fun `needs every word, in any order`() {
        assertEquals(listOf("Mary of Egypt"), search("egy mary"))
        assertEquals(emptyList<String>(), search("mary black"))
    }

    @Test
    fun `a blank search shows everything`() = assertEquals(items.map { it.name }, search("  "))
}
