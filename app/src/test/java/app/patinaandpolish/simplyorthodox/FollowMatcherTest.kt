package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.notify.FollowMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowMatcherTest {

    private fun day(
        saints: List<String> = emptyList(),
        feasts: List<String> = emptyList(),
        titles: List<String> = emptyList(),
    ) = OrthoDay(
        year = 2026, month = 6, day = 21, weekday = 0, tone = 1,
        titles = titles, summaryTitle = null, feastLevelDescription = null,
        feasts = feasts, fastLevelDesc = null, fastExceptionDesc = null,
        saints = saints, readings = emptyList(),
    )

    private fun item(id: String, name: String) = CatalogListItem(id, name)

    /** Whether following [name] alerts for [line] on June 21. */
    private fun alerts(name: String, line: String, altNames: String = "", feastDays: String = ""): Boolean {
        val item = CatalogListItem("saint:x", name, altNames = altNames, feastDays = feastDays)
        return FollowMatcher.commemoratedToday(listOf(item), day(saints = listOf(line))).isNotEmpty()
    }

    @Test
    fun matchesWhenAllSignificantTokensPresentDespiteExtraWords() {
        val followed = listOf(item("saint-nicholas-of-myra", "Nicholas of Myra"))
        val today = day(
            saints = listOf("St Nicholas the Wonderworker, Archbishop of Myra in Lycia"),
        )
        val matched = FollowMatcher.commemoratedToday(followed, today)
        assertEquals(listOf("Nicholas of Myra"), matched.map { it.name })
    }

    @Test
    fun matchesAgainstFeastsAndTitlesToo() {
        val followed = listOf(item("icon-nativity", "Nativity of the Theotokos"))
        val today = day(titles = listOf("The Nativity of Our Most Holy Lady the Theotokos"))
        assertEquals(1, FollowMatcher.commemoratedToday(followed, today).size)
    }

    @Test
    fun doesNotMatchUnrelatedCommemoration() {
        val followed = listOf(item("saint-basil-the-great", "Basil the Great"))
        val today = day(saints = listOf("St Athanasius the Great, Archbishop of Alexandria"))
        assertTrue(FollowMatcher.commemoratedToday(followed, today).isEmpty())
    }

    @Test
    fun requiresAllSignificantTokensNotJustOne() {
        // "Great" alone (a shared, stopword-ish token) must not trigger a match.
        val followed = listOf(item("saint-basil-the-great", "Basil the Great"))
        val today = day(saints = listOf("Gregory the Great, Pope of Rome"))
        assertTrue(FollowMatcher.commemoratedToday(followed, today).isEmpty())
    }

    @Test
    fun emptyFollowsOrEmptyDayYieldNothing() {
        assertTrue(FollowMatcher.commemoratedToday(emptyList(), day(saints = listOf("Anyone"))).isEmpty())
        assertTrue(FollowMatcher.commemoratedToday(listOf(item("x", "Someone")), day()).isEmpty())
    }

    @Test
    fun matchingIsCaseAndPunctuationInsensitive() {
        val followed = listOf(item("saint-mary-of-egypt", "Mary of Egypt"))
        val today = day(saints = listOf("OUR VENERABLE MOTHER MARY OF EGYPT."))
        assertEquals(1, FollowMatcher.commemoratedToday(followed, today).size)
    }

    @Test
    fun oneWordNameAlertsOnlyOnItsFeastDay() {
        val newMartyr = "Gideon the New Martyr of Mount Athos"
        assertFalse(alerts("Gideon", newMartyr, feastDays = "09-26"))
        assertFalse(alerts("Gideon", newMartyr))
        assertFalse(alerts("Saint Peter", "Peter the Wonderworker", feastDays = "06-29"))
        assertTrue(alerts("Gideon", "Holy Prophet Gideon", feastDays = "01-02,06-21"))
    }

    @Test
    fun ranksDoNotMakeAOneWordNameLonger() {
        assertFalse(alerts("John", "Our Venerable Father John the Dwarf", altNames = "Venerable John"))
    }

    @Test
    fun allowsOtherSpellingsOnTheFeastDay() {
        val line = "St Theophylact, Archbishop of Ochrid (ca. 1126)"
        assertTrue(alerts("Theophylact of Ohrid", line, feastDays = "06-21"))
        assertFalse(alerts("Theophylact of Ohrid", line, feastDays = "12-31"))
        assertTrue(alerts("Elisabeth", "Prophet Zachariah and Elizabeth", feastDays = "06-21"))
    }

    @Test
    fun shortWordsMustBeSpelledTheSame() {
        assertFalse(alerts("John", "St Joan", feastDays = "06-21"))
    }

    @Test
    fun matchesOtherNames() {
        val line = "Ven. Job of Pochaev"
        assertFalse(alerts("Job of Pochayev", line))
        assertTrue(alerts("Job of Pochayev", line, altNames = "Iov\nJob of Pochaev"))
    }

    @Test
    fun aNameThatIsTheWholeLineAlwaysMatches() {
        val line = "Macrina, sister of St Basil the Great"
        assertTrue(alerts("Macrina the Younger", line, altNames = line))
    }

    @Test
    fun ignoresPeopleOnlyMentionedAsRelatives() {
        assertFalse(alerts("Anthony the Great", "St Ammonas of Egypt, disciple of St Anthony the Great (350)"))
        assertFalse(alerts("Basil the Great", "St Macrina, grandmother of St Basil the Great (4th c.)"))
    }

    @Test
    fun wordsMustBeInOrderOutsideTheFeastDay() {
        val line = "Holy Great New Martyr Constantine of Hydra"
        assertFalse(alerts("Constantine the Great", line, feastDays = "05-21"))
    }

    @Test
    fun ignoresAccents() {
        assertTrue(alerts("Justin Popović", "St Justin (Popovic) of Chelije in Serbia (1979)"))
    }

    private fun links(day: OrthoDay, vararg items: CatalogListItem) =
        FollowMatcher.byCommemoration(items.toList(), day).mapValues { (_, found) -> found.map { it.name } }

    @Test
    fun linksEachCommemorationToItsSaints() {
        val both = "Apostles Jason and Sosipater of the Seventy"
        assertEquals(
            mapOf(both to listOf("Jason", "Sosipater")),
            links(
                day(saints = listOf(both, "Someone Else")),
                CatalogListItem("1", "Jason", feastDays = "06-21"),
                CatalogListItem("2", "Sosipater", feastDays = "06-21"),
                CatalogListItem("3", "Gideon", feastDays = "09-26"),
            ),
        )
    }

    @Test
    fun linksASaintOnlyToTheLineThatFitsBest() {
        val myra = "St Nicholas the Wonderworker, Archbishop of Myra"
        val nicholas = CatalogListItem("1", "Nicholas of Myra", altNames = "Nicolas", feastDays = "06-21")
        assertEquals(
            mapOf(myra to listOf("Nicholas of Myra")),
            links(day(saints = listOf("New Martyr Nicolas Karamos of Smyrna", myra)), nicholas),
        )
    }
}
