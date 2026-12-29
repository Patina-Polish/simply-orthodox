package app.patinaandpolish.simplyorthodox.data

import androidx.annotation.ColorRes
import app.patinaandpolish.simplyorthodox.R
import java.util.Calendar

/**
 * Liturgical colors, each with exactly one meaning. Customs differ and overlap (green is
 * also used for Pentecost, red for some fasts), so each color keeps only one of its uses.
 */
enum class Vestment(@param:ColorRes val color: Int, @param:ColorRes val glyph: Int) {
    /** Feasts of the Lord. */
    WHITE(R.color.vestment_white, R.color.vestment_glyph_dark),

    /** The Theotokos. */
    BLUE(R.color.vestment_blue, R.color.vestment_glyph_light),

    /** Martyrs. */
    RED(R.color.vestment_red, R.color.vestment_glyph_light),

    /** Monastics. */
    GREEN(R.color.vestment_green, R.color.vestment_glyph_light),

    /** Sacred things: scripture, apostles, prophets, hierarchs, and any feast or saint without its own color. */
    GOLD(R.color.vestment_gold, R.color.vestment_glyph_dark),

    /** Fasts. */
    PURPLE(R.color.vestment_purple, R.color.vestment_glyph_light),

    /** Holy Week. */
    BLACK(R.color.vestment_black, R.color.vestment_glyph_light),
}

/** The color of this day's [kind] section, or null when it has none. */
fun OrthoDay.vestment(kind: SectionKind): Vestment? = when (kind) {
    SectionKind.FASTING -> when {
        fastLevelDesc.isNullOrBlank() || fastLevelDesc.equals("No Fast", ignoreCase = true) -> null
        fastExceptionDesc.equals("Fast Free", ignoreCase = true) -> null
        titles.any { it.startsWith("Great and Holy ", ignoreCase = true) } -> Vestment.BLACK
        else -> Vestment.PURPLE
    }

    SectionKind.FEASTS -> when {
        feastLevelDescription.equals("Major feast Lord", ignoreCase = true) -> Vestment.WHITE
        feastLevelDescription.equals("Major feast Theotokos", ignoreCase = true) -> Vestment.BLUE
        else -> feasts.firstOrNull()?.let { vestmentFor(it, month) }
    }

    SectionKind.SAINTS -> saints.firstOrNull()?.let { vestmentFor(it, month) }

    SectionKind.READINGS -> Vestment.GOLD
}

private val MARTYR = ignoringCase("""mart(yrs?|ys)\b|passion-?bearer|\bslain\b""")
private val RELATIVE_OF_THEOTOKOS = ignoringCase("""\b(mother|parents) of (the )?(most.holy )?theotokos""")
private val THEOTOKOS = ignoringCase("""\btheotokos\b|(feast|leavetaking) of (the )?(entry|dormition|annunciation)\b""")
private val FAST = ignoringCase("""\bfast\b""")
private val NATIVITY = ignoringCase("""\bnativity\b(?! of (the )?(holy )?(st|saint|john|forerunner|baptist)\b)""")
private val OF_THE_LORD = ignoringCase(
    """\b(pascha|theophany|transfiguration|ascension|pentecost|elevation|exaltation|trinity""" +
        """|holy spirit|precious cross|lifegiving cross|circumcision|meeting|of our lord|image of christ)\b""",
)
private val ANGEL_OR_PROPHET = ignoringCase("""\b(arch)?angel|\bprophet""")
private val MONASTIC = ignoringCase(
    """\bven(\.|erable\b)|\b(monks?|nuns?|abbot|abbess|cenobiarch|hermit|recluse|stylites?|monastics?)\b""" +
        """|\bkiev cave|\bathos\b|\bfool.for.christ""",
)

private fun ignoringCase(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

// ponytail: the API doesn't say what kind of saint or feast a name is, so this goes by
// wording; a martyr listed only as "St" is gold. The real catalog could settle those.
private fun vestmentFor(name: String, month: Int): Vestment = when {
    MARTYR in name -> Vestment.RED
    THEOTOKOS in name.replace(RELATIVE_OF_THEOTOKOS, "") -> Vestment.BLUE
    FAST in name -> Vestment.PURPLE
    // The fore- and afterfeasts just say "Nativity": the Theotokos' in September, else Christ's.
    NATIVITY in name ->
        if (month == Calendar.SEPTEMBER + 1) Vestment.BLUE else Vestment.WHITE
    OF_THE_LORD in name -> Vestment.WHITE
    ANGEL_OR_PROPHET in name -> Vestment.GOLD
    MONASTIC in name -> Vestment.GREEN
    else -> Vestment.GOLD
}
