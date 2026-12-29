package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.SectionKind
import app.patinaandpolish.simplyorthodox.data.Vestment
import app.patinaandpolish.simplyorthodox.data.Vestment.BLACK
import app.patinaandpolish.simplyorthodox.data.Vestment.BLUE
import app.patinaandpolish.simplyorthodox.data.Vestment.GOLD
import app.patinaandpolish.simplyorthodox.data.Vestment.GREEN
import app.patinaandpolish.simplyorthodox.data.Vestment.PURPLE
import app.patinaandpolish.simplyorthodox.data.Vestment.RED
import app.patinaandpolish.simplyorthodox.data.Vestment.WHITE
import app.patinaandpolish.simplyorthodox.data.vestment
import org.junit.Assert.assertEquals
import org.junit.Test

class VestmentTest {

    private fun day(
        month: Int = 6,
        titles: List<String> = emptyList(),
        level: String? = "Liturgy",
        feasts: List<String> = emptyList(),
        fast: String? = "No Fast",
        exception: String? = null,
        saints: List<String> = emptyList(),
    ) = OrthoDay(
        2026, month, 18, 4, 1, titles, null, level, feasts, fast, exception, saints, emptyList(),
    )

    private fun assertFeast(expected: Vestment?, name: String, month: Int = 6) =
        assertEquals(name, expected, day(month, feasts = listOf(name)).vestment(SectionKind.FEASTS))

    private fun assertSaint(expected: Vestment?, name: String) =
        assertEquals(name, expected, day(saints = listOf(name)).vestment(SectionKind.SAINTS))

    @Test
    fun fasts_arePurple_andBlackInHolyWeek() {
        fun fasting(day: OrthoDay) = day.vestment(SectionKind.FASTING)
        assertEquals(null, fasting(day()))
        assertEquals(null, fasting(day(fast = null)))
        assertEquals(null, fasting(day(fast = "Fast", exception = "Fast Free")))
        assertEquals(PURPLE, fasting(day(fast = "Fast")))
        assertEquals(PURPLE, fasting(day(fast = "Apostles Fast", exception = "Wine and Oil are Allowed")))
        assertEquals(
            BLACK, fasting(day(fast = "Lenten Fast", titles = listOf("Great and Holy Friday"))),
        )
    }

    @Test
    fun majorFeastLevel_decidesEvenWithoutAName() {
        assertEquals(WHITE, day(level = "Major feast Lord").vestment(SectionKind.FEASTS))
        assertEquals(BLUE, day(level = "Major feast Theotokos").vestment(SectionKind.FEASTS))
        assertEquals(null, day().vestment(SectionKind.FEASTS))
    }

    @Test
    fun feasts_byName() {
        assertFeast(WHITE, "Forefeast of Theophany")
        assertFeast(WHITE, "Leavetaking of Pentecost")
        assertFeast(WHITE, "Procession of the Lifegiving Cross")
        assertFeast(WHITE, "Forefeast of Nativity", month = 12)
        assertFeast(BLUE, "Forefeast of Nativity", month = 9)
        assertFeast(BLUE, "Leavetaking of the Entry")
        assertFeast(BLUE, "Forefeast of Annunciation")
        assertFeast(BLUE, "Protection (Pokrov) of the Most-Holy Theotokos")
        assertFeast(PURPLE, "Beginning of the Great Fast")
        assertFeast(GOLD, "Nativity of St John the Baptist", month = 9)
        assertFeast(GOLD, "Holy Apostle James, Brother of the Lord")
        assertFeast(RED, "Greatmartyr Demetrius")
    }

    @Test
    fun saints_byWording() {
        assertSaint(RED, "Hieromartyr Polycarp, Bishop of Smyrna")
        assertSaint(RED, "Monk Martyr and Confessor Stephen the New")
        assertSaint(GREEN, "Ven. Anthony of the Kiev Caves")
        assertSaint(GREEN, "Our Holy Father Theodosius the Cenobiarch (519)")
        assertSaint(GREEN, "Nicholas of Novgorod the fool-for-Christ")
        assertSaint(GOLD, "Prophet Amos")
        assertSaint(GOLD, "St Tycho, Bishop of Amathus")
        assertSaint(GOLD, "Dormition Righteous Anna, Mother of Theotokos")
        assertSaint(GOLD, "Commemoration of the appearance of the Archangel Gabriel to a monk on Mt Athos")
        assertSaint(PURPLE, "Begin Nativity Fast")
    }

    @Test
    fun firstSaintDecides_andReadingsAreGold() {
        val day = day(saints = listOf("Ven. Mary of Egypt", "Martyr Basil"))
        assertEquals(GREEN, day.vestment(SectionKind.SAINTS))
        assertEquals(null, day().vestment(SectionKind.SAINTS))
        assertEquals(GOLD, day.vestment(SectionKind.READINGS))
    }
}
