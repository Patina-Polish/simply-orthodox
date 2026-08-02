package com.lilott8apps.simpleorthodoxy

import com.lilott8apps.simpleorthodoxy.data.WidgetConfig
import com.lilott8apps.simpleorthodoxy.data.WidgetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigTest {

    @Test
    fun themeFromNameRoundTrips() {
        for (theme in WidgetTheme.entries) {
            assertEquals(theme, WidgetTheme.fromName(theme.name))
        }
    }

    @Test
    fun themeFromNameFallsBackToSystem() {
        assertEquals(WidgetTheme.SYSTEM, WidgetTheme.fromName(null))
        assertEquals(WidgetTheme.SYSTEM, WidgetTheme.fromName("nonsense"))
    }

    @Test
    fun defaultsShowEverythingWithSystemTheme() {
        val config = WidgetConfig()
        assertEquals(WidgetTheme.SYSTEM, config.theme)
        assertTrue(config.showHeader)
        assertFalse(config.useJulian)
        assertFalse(config.showsNothing)
    }

    @Test
    fun showsNothingWhenAllSectionsOff() {
        val config = WidgetConfig(
            showFasting = false,
            showFeasts = false,
            showSaints = false,
            showReadings = false,
        )
        assertTrue(config.showsNothing)
    }
}
