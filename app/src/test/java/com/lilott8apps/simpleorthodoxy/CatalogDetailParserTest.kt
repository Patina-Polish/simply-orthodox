package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.data.catalog.CatalogDetailParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogDetailParserTest {

    @Test
    fun readsContentAndImageKeys() {
        val detail = CatalogDetailParser.parse(
            """{"content":"A life of the saint","image":"http://img/icon.png"}""",
        )
        assertEquals("A life of the saint", detail.content)
        assertEquals("http://img/icon.png", detail.imageUrl)
    }

    @Test
    fun blankContentIsTreatedAsAbsent() {
        val detail = CatalogDetailParser.parse("""{"content":"   "}""")
        assertEquals("""{"content":"   "}""", detail.content)
        assertNull(detail.imageUrl)
    }

    @Test
    fun missingContentFallsBackToRawJson() {
        val raw = """{"unexpected":"shape"}"""
        val detail = CatalogDetailParser.parse(raw)
        // No known content key, so the raw body is preserved rather than lost.
        assertEquals(raw, detail.content.replace(" ", ""))
    }
}
