package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.DateStyle
import app.patinaandpolish.simplyorthodox.data.FontScale
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.WidgetConfig
import app.patinaandpolish.simplyorthodox.data.WidgetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigTest {

    private val custom = WidgetConfig(
        useJulian = true,
        theme = WidgetTheme.TRANSPARENT,
        fontScale = FontScale.LARGE,
        showHeader = false,
        dateStyle = DateStyle.SHORT,
        showIcons = false,
        showFasting = false,
        showSaints = false,
        showFeasts = false,
        showReadings = false,
    )

    @Test
    fun savedSettingsReadBackTheSame() {
        assertEquals(custom, WidgetConfig.fromJson(custom.toJson()))
        assertEquals(WidgetConfig(), WidgetConfig.fromJson(WidgetConfig().toJson()))
    }

    /** Otherwise changing a default later would change widgets people already set up. */
    @Test
    fun settingsLeftAtTheirDefaultAreSavedToo() {
        assertTrue(""""theme":"SYSTEM"""" in WidgetConfig().toJson())
    }

    @Test
    fun aSettingMissingFromSavedDataGetsItsDefault() {
        assertEquals(WidgetConfig(theme = WidgetTheme.DARK), WidgetConfig.fromJson("""{"theme":"DARK"}"""))
    }

    @Test
    fun aSettingOrOptionThatNoLongerExistsIsIgnored() {
        assertEquals(
            WidgetConfig(useJulian = true),
            WidgetConfig.fromJson("""{"useJulian":true,"theme":"SEPIA","retired":1}"""),
        )
    }

    @Test
    fun unreadableSettingsFallBackToDefaults() {
        assertEquals(WidgetConfig(), WidgetConfig.fromJson("not json"))
    }

    @Test
    fun everySectionShowsByDefaultAndCanBeTurnedOff() {
        assertTrue(SectionKind.entries.all(WidgetConfig()::shows))

        assertFalse(WidgetConfig(showFasting = false).shows(SectionKind.FASTING))
        assertFalse(WidgetConfig(showFeasts = false).shows(SectionKind.FEASTS))
        assertFalse(WidgetConfig(showSaints = false).shows(SectionKind.SAINTS))
        assertFalse(WidgetConfig(showReadings = false).shows(SectionKind.READINGS))
    }
}
