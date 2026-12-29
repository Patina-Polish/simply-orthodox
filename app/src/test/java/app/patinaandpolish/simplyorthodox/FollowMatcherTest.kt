package app.patinaandpolish.simplyorthodox

import app.patinaandpolish.simplyorthodox.data.OrthoDay
import app.patinaandpolish.simplyorthodox.data.catalog.CatalogListItem
import app.patinaandpolish.simplyorthodox.notify.FollowMatcher
import org.junit.Assert.assertEquals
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
        val followed = listOf(item("icon-the-theophany", "The Theophany"))
        val today = day(titles = listOf("The Theophany of our Lord and Savior Jesus Christ"))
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
}
