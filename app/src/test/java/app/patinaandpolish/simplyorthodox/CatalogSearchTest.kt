package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.data.catalog.matching
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogSearchTest {

    private val items = listOf("Abbán", "Mary of Egypt", "Moses the Black").map { CatalogListItem(it, it) } +
        CatalogListItem("jason", "Jason of Thessalonica", altNames = "Jason of Tarsus\nSaint Jason")

    private fun search(query: String) = items.matching(query).map { it.name }

    @Test
    fun `ignores case and accents`() = assertEquals(listOf("Abbán"), search("ABBAN"))

    @Test
    fun `needs every word, in any order`() {
        assertEquals(listOf("Mary of Egypt"), search("egy mary"))
        assertEquals(emptyList<String>(), search("mary black"))
    }

    @Test
    fun `finds other names and ignores titles`() {
        val jason = listOf("Jason of Thessalonica")
        for (query in listOf("jason tarsus", "saint jason", "St. Jason", "apostle jason", "Jason of the Seventy"))
            assertEquals(query, jason, search(query))
        assertEquals("only a title", jason, search("saint"))
    }

    @Test
    fun `a blank search shows everything`() = assertEquals(items.map { it.name }, search("  "))
}
