package app.patinaandpolish.simplyorthodox.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

enum class HourForm { ORDINARY, LENTEN, HOLY_WEEK, PASCHAL }

/** What the opening prayers say where "O heavenly King" usually goes. */
enum class Opening { HEAVENLY_KING, CHRIST_IS_RISEN, NEITHER }

/** A saint whose own hymns we don't have: [set] is the shared one for that kind of saint. */
data class Saint(val set: String, val name: String)

/** Which texts an Hour uses, by name. A set "x" is the texts "trop.x" and "kont.x" in hours.txt. */
data class HourPlan(
    val hour: Hour,
    val weekday: DayOfWeek,
    val form: HourForm,
    /** One or two sets; none in the Lenten and Paschal forms, whose hymns are fixed. */
    val troparia: List<String>,
    /** In order of preference: an Hour has one kontakion, and some sets have none. */
    val kontakion: List<String>,
    val ephraim: Boolean,
    val opening: Opening,
    val saint: Saint? = null,
    /** The day's saint could have changed this, but the day isn't loaded. */
    val saintMissing: Boolean = false,
    val royalHours: Boolean = false,
    /** The feast, or other day with hymns of its own. */
    val title: String? = null,
)

private fun julianPascha(year: Int): LocalDate {
    val d = (19 * (year % 19) + 15) % 30
    val e = (2 * (year % 4) + 4 * (year % 7) - d + 34) % 7
    val n = d + e + 114
    return LocalDate.of(year, n / 31, n % 31 + 1)
}

/** The Gregorian date of Orthodox Pascha, which both calendars share. */
fun pascha(year: Int): LocalDate = julianPascha(year).plusDays(DAYS_BEHIND)

/** Days from this year's Pascha; negative before it. */
fun daysFromPascha(date: LocalDate): Int = ChronoUnit.DAYS.between(pascha(date.year), date).toInt()

/** The tone of [date]'s week, 1 to 8, counted from the most recent Pascha. */
fun tone(date: LocalDate): Int {
    val days = daysFromPascha(date).takeIf { it >= 0 }
        ?: ChronoUnit.DAYS.between(pascha(date.year - 1), date).toInt()
    return (days / 7 - 1).mod(8) + 1
}

/** A great feast, from [from] to [to], its last day. Feasts of the Lord replace a Sunday's hymns. */
internal data class Feast<T>(val set: String, val from: T, val to: T = from, val ofLord: Boolean = false)

internal val MOVABLE_FEASTS = listOf(
    Feast("palms", -7, ofLord = true),
    Feast("ascension", 39, 47, ofLord = true),
    Feast("pentecost", 49, 55, ofLord = true),
)

internal val FIXED_FEASTS = listOf(
    Feast("nativity-theotokos", MonthDay.of(9, 8), MonthDay.of(9, 12)),
    Feast("cross", MonthDay.of(9, 14), MonthDay.of(9, 21), ofLord = true),
    Feast("protection", MonthDay.of(10, 1)),
    Feast("entry", MonthDay.of(11, 21), MonthDay.of(11, 25)),
    Feast("nativity", MonthDay.of(12, 25), MonthDay.of(12, 31), ofLord = true),
    Feast("circumcision", MonthDay.of(1, 1)),
    Feast("theophany", MonthDay.of(1, 6), MonthDay.of(1, 14), ofLord = true),
    Feast("meeting", MonthDay.of(2, 2), MonthDay.of(2, 9)),
    Feast("annunciation", MonthDay.of(3, 25), MonthDay.of(3, 26)),
    Feast("nativity-forerunner", MonthDay.of(6, 24)),
    Feast("peter-paul", MonthDay.of(6, 29)),
    Feast("transfiguration", MonthDay.of(8, 6), MonthDay.of(8, 13), ofLord = true),
    Feast("dormition", MonthDay.of(8, 15), MonthDay.of(8, 23)),
    Feast("beheading", MonthDay.of(8, 29)),
)

private val OWN_DATES = mapOf(
    MonthDay.of(9, 26) to "john-divine",
    MonthDay.of(11, 8) to "angels",
    MonthDay.of(11, 13) to "chrysostom",
    MonthDay.of(11, 24) to "katharine",
    MonthDay.of(11, 30) to "andrew",
    MonthDay.of(12, 6) to "nicholas",
    MonthDay.of(1, 30) to "three-hierarchs",
    MonthDay.of(4, 23) to "george",
    MonthDay.of(5, 8) to "john-divine",
    MonthDay.of(7, 20) to "elijah",
)

private val HOLY_WEEK = mapOf(
    -6 to "holy-monday", -5 to "holy-tuesday", -4 to "holy-wednesday",
    -3 to "holy-thursday", -2 to "holy-friday", -1 to "holy-saturday",
)

private const val THOMAS = 7
private const val LEAVETAKING_OF_PASCHA = 38
private const val SUNDAY_AFTER_ASCENSION = 42

private val OWN_SUNDAYS = mapOf(
    -70 to "publican", -63 to "prodigal", -56 to "judgment", -49 to "forgiveness",
    -42 to "orthodoxy", -35 to "palamas", -28 to "veneration", -21 to "climacus", -14 to "mary-egypt",
    14 to "myrrhbearers", 21 to "paralytic", 28 to "samaritan", 35 to "blind-man",
    SUNDAY_AFTER_ASCENSION to "fathers", 56 to "all-saints",
)

private val OWN_DAYS = mapOf(
    -57 to listOf("departed"), 48 to listOf("departed"), -50 to listOf("ascetics"),
    -43 to listOf("theodore"), -15 to listOf("akathist"), -8 to listOf("lazarus"),
    24 to listOf("mid-pentecost"), LEAVETAKING_OF_PASCHA to listOf("tone5", "blind-man"),
)

private val WEEKDAYS = mapOf(
    DayOfWeek.MONDAY to listOf("mon"),
    DayOfWeek.TUESDAY to listOf("tue"),
    DayOfWeek.WEDNESDAY to listOf("wed"),
    DayOfWeek.THURSDAY to listOf("thu-apostles", "thu-nicholas"),
    DayOfWeek.FRIDAY to listOf("wed"),
    DayOfWeek.SATURDAY to listOf("sat-saints", "sat-departed"),
)

/** What a set celebrates, for the top of the page. Shared and weekday sets have no name. */
internal val SET_NAMES = mapOf(
    "palms" to "Palm Sunday",
    "ascension" to "The Ascension of Christ",
    "pentecost" to "Pentecost",
    "nativity-theotokos" to "The Nativity of the Theotokos",
    "cross" to "The Exaltation of the Cross",
    "protection" to "The Protection of the Theotokos",
    "entry" to "The Entry of the Theotokos into the Temple",
    "nativity" to "The Nativity of Christ",
    "circumcision" to "The Circumcision of Christ",
    "theophany" to "Theophany",
    "meeting" to "The Meeting of Christ in the Temple",
    "annunciation" to "The Annunciation",
    "nativity-forerunner" to "The Nativity of John the Forerunner",
    "peter-paul" to "The Apostles Peter and Paul",
    "transfiguration" to "The Transfiguration",
    "dormition" to "The Dormition of the Theotokos",
    "beheading" to "The Beheading of John the Forerunner",
    "john-divine" to "The Apostle John the Theologian",
    "angels" to "The Archangel Michael and the Heavenly Hosts",
    "chrysostom" to "St. John Chrysostom",
    "katharine" to "The Great Martyr Katherine",
    "andrew" to "The Apostle Andrew",
    "nicholas" to "St. Nicholas",
    "three-hierarchs" to "The Three Hierarchs",
    "george" to "The Great Martyr George",
    "elijah" to "The Prophet Elijah",
    "publican" to "Sunday of the Publican and Pharisee",
    "prodigal" to "Sunday of the Prodigal Son",
    "departed" to "Saturday of the Departed",
    "judgment" to "Sunday of the Last Judgment",
    "ascetics" to "Saturday of the Ascetics",
    "forgiveness" to "Forgiveness Sunday",
    "theodore" to "The Great Martyr Theodore",
    "orthodoxy" to "Sunday of Orthodoxy",
    "palamas" to "St. Gregory Palamas",
    "veneration" to "Veneration of the Cross",
    "climacus" to "St. John Climacus",
    "akathist" to "Saturday of the Akathist",
    "mary-egypt" to "St. Mary of Egypt",
    "lazarus" to "Lazarus Saturday",
    "holy-monday" to "Holy Monday",
    "holy-tuesday" to "Holy Tuesday",
    "holy-wednesday" to "Holy Wednesday",
    "holy-thursday" to "Holy Thursday",
    "holy-friday" to "Holy Friday",
    "holy-saturday" to "Holy Saturday",
    "thomas" to "Thomas Sunday",
    "myrrhbearers" to "Sunday of the Myrrh-bearing Women",
    "paralytic" to "Sunday of the Paralytic",
    "mid-pentecost" to "Mid-Pentecost",
    "samaritan" to "Sunday of the Samaritan Woman",
    "blind-man" to "Sunday of the Blind Man",
    "fathers" to "Sunday of the Holy Fathers",
    "all-saints" to "Sunday of All Saints",
)

private val FOREFEAST = ignoringCase("""\bforefeast\b""")

/** Orthocal's rank from which a saint has their own part in the services. */
private const val RANKED = 2

/**
 * What to pray at [hour] on [date], on the app's calendar. The first matching rule wins; the
 * table is in docs/superpowers/specs/2026-12-30-prayer-hours-design.md. Everything but the
 * saint works without [day].
 */
fun hourPlan(hour: Hour, date: LocalDate, useJulian: Boolean, day: OrthoDay?): HourPlan {
    val n = daysFromPascha(date)
    val churchDate = if (useJulian) date.minusDays(DAYS_BEHIND) else date
    val monthDay = MonthDay.from(churchDate)
    val sunday = date.dayOfWeek == DayOfWeek.SUNDAY
    val tone = "tone${tone(date)}"
    val early = hour == Hour.FIRST || hour == Hour.SIXTH

    fun plan(
        sets: List<String>,
        form: HourForm = HourForm.ORDINARY,
        ephraim: Boolean = false,
        saint: Saint? = null,
        saintMissing: Boolean = false,
    ) = HourPlan(
        hour = hour,
        weekday = date.dayOfWeek,
        form = form,
        troparia = sets,
        kontakion = if (early) sets else sets.reversed(),
        ephraim = ephraim,
        opening = when (n) {
            in THOMAS..LEAVETAKING_OF_PASCHA -> Opening.CHRIST_IS_RISEN
            in 39..48 -> Opening.NEITHER
            else -> Opening.HEAVENLY_KING
        },
        saint = saint,
        saintMissing = saintMissing,
        royalHours = n == -2 || isRoyalHoursEve(date, churchDate),
        title = if (n == LEAVETAKING_OF_PASCHA) "Leavetaking of Pascha" else sets.lastOrNull()?.let(SET_NAMES::get),
    )

    fun feast(feast: Feast<*>) =
        plan(if (sunday && !feast.ofLord) listOf(tone, feast.set) else listOf(feast.set))

    val holyWeek = HOLY_WEEK[n]
    val feast = MOVABLE_FEASTS.find { it.from == n } ?: FIXED_FEASTS.find { it.from == monthDay }
    val afterfeast = MOVABLE_FEASTS.find { n in it.from..it.to } ?: FIXED_FEASTS.find { monthDay in it.from..it.to }

    return when {
        n in 0..6 -> plan(emptyList(), HourForm.PASCHAL)
        holyWeek != null -> plan(listOf(holyWeek), HourForm.HOLY_WEEK, ephraim = n <= -4)
        feast != null -> feast(feast)
        n in -48..-9 && date.dayOfWeek < DayOfWeek.SATURDAY -> plan(emptyList(), HourForm.LENTEN, ephraim = true)
        n == SUNDAY_AFTER_ASCENSION -> {
            val second = if (early) "ascension" else "fathers"
            plan(listOf(tone, second)).copy(kontakion = listOf(second, tone), title = SET_NAMES["fathers"])
        }
        afterfeast != null -> plan(if (sunday) listOf(tone, afterfeast.set) else listOf(afterfeast.set)).let {
            it.copy(title = "Afterfeast of ${it.title?.replaceFirst("The ", "the ")}")
        }
        n == THOMAS -> plan(listOf("thomas"))
        else -> {
            val before = if (sunday) listOf(tone) else emptyList()
            val own = (if (sunday) OWN_SUNDAYS[n]?.let(::listOf) else OWN_DAYS[n]) ?: OWN_DATES[monthDay]?.let(::listOf)
            val saint = day?.takeIf { it.feastLevel >= RANKED && it.feasts.none(FOREFEAST::containsMatchIn) }?.let(::saintOf)
            when {
                own != null -> plan(before + own)
                saint != null -> plan(before + saint.set, saint = saint)
                else -> plan(before.ifEmpty { WEEKDAYS.getValue(date.dayOfWeek) }, saintMissing = day == null)
            }
        }
    }
}

/**
 * The eves of Nativity and Theophany, or the Friday before when that is a Saturday or Sunday.
 * The weekday is [date]'s; the month and day are [churchDate]'s.
 */
private fun isRoyalHoursEve(date: LocalDate, churchDate: LocalDate): Boolean {
    fun isEve(date: LocalDate) = MonthDay.from(date).let { it == MonthDay.of(12, 24) || it == MonthDay.of(1, 5) }
    return when (date.dayOfWeek) {
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> false
        DayOfWeek.FRIDAY -> (0L..2L).any { isEve(churchDate.plusDays(it)) }
        else -> isEve(churchDate)
    }
}

/**
 * The saint whose shared hymns to use, or null when the day's first name doesn't clearly say
 * what kind of saint it is. "St" alone isn't clear, and neither is a name that could be a
 * woman's; a wrong hymn is worse than the weekday's.
 */
fun saintOf(day: OrthoDay): Saint? {
    // The day's rank is its feast's, so a saint listed under one may be minor.
    if (day.feasts.any { !SEASON.containsMatchIn(it) }) return day.feasts.firstNotNullOfOrNull(::saintNamed)
    return day.saints.firstOrNull()?.let(::saintNamed)
}

/** A kind of saint, by the title in front of the name. A null set means we have no hymn for it. */
private enum class SaintKind(
    title: String,
    val one: String?,
    val several: String?,
    val woman: String? = null,
    val women: String? = several,
) {
    PRIEST_MARTYR("hieromartyrs?", "priest-martyr", "priest-martyrs", women = null),
    VENERABLE_MARTYR(
        """(?:monk|venerable|ven\.)[ -]?martyrs?""", "venerable-martyr", "venerable-martyrs", "venerable-woman-martyr",
    ),
    MARTYR("""\w*[ -]?martyrs?""", "martyr", "martyrs", "woman-martyr", "women-martyrs"),
    PROPHET("prophets?", "prophet", null),
    APOSTLE("apostles?", "apostle", "apostles"),
    // Shann's hymn speaks to several.
    UNMERCENARY("unmercenar(?:y|ies)", null, "unmercenary"),
    VENERABLE("""(?:ven\.|venerables?\b)""", "venerable", "venerables", "venerable-woman", "venerable-women"),
    ;

    /** Groups: the title, then everything after it. */
    val pattern = ignoringCase(
        """^(?:repose (?:of )?)?((?:the |holy |new |virgin )*$title)""" +
            """(?:,? (?:and )?(?:confessors?|healer|evangelists?|wonderworkers?))*(?: godbearing)? (.+)$""",
    )
}

private fun ignoringCase(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private val SEASON = ignoringCase("^(sunday|saturday|memorial|beginning|leavetaking|church new year|day of)\\b")
private val SAINT = ignoringCase("""^(?:repose (?:of )?)?(?:(?:st\.?|saint) |our (?:\w+ )?father (?:among the saints )?)(.+)$""")
private val HIERARCH = ignoringCase(
    """^([^,(]+?)(?: \([^)]*\))?,? (?:first )?(?:(?:arch)?bishop|metropolitan|metr\.|patriarch|patr\.|abp\.|pope)(?!\w)""",
)
private val CONFESSOR = ignoringCase("^([^,(]+?) the confessor\\b")
/** "…and his mother", "…and those with him": the first name is still the one celebrated. */
private val RELATIVES = ignoringCase(" (?:and|&) (?:his|her|their|those|the)\\b.*")
private val COMPANIONS = ignoringCase(" (?:and|&) (?:his |her |their )?companions\\b")
private val SEVERAL = ignoringCase(" and | & ")
private val ANOTHER_KIND = ignoringCase(" (?:and|&) (?:st\\.?|saint|ven\\.|righteous|holy|martyrs?) ")
/** "Isaac, Dalmatius, Faustus": single names between commas. */
private val LIST = Regex("""^[^,(]+, \p{Lu}\p{L}+(?:,|$)""")
private val PLACE = Regex(""" (?:of|at|in|from|on) (?:the )?(?!God\b)\p{Lu}.*""")

private fun saintNamed(name: String): Saint? {
    for (kind in SaintKind.entries) {
        val (title, rest) = kind.pattern.find(name)?.destructured ?: continue
        return saintOf(kind, title, rest)
    }
    val rest = SAINT.find(name)?.groupValues?.get(1) ?: return null
    HIERARCH.find(rest)?.let { return Saint("common.hierarch", it.groupValues[1].withoutPlace()) }
    return CONFESSOR.find(rest)?.groupValues?.get(1)?.takeUnless(::couldBeAWoman)
        ?.let { Saint("common.confessor", it.withoutPlace()) }
}

private fun saintOf(kind: SaintKind, title: String, rest: String): Saint? {
    val names = rest.substringBefore(" (").substringBefore(",")
    val companions = COMPANIONS in names
    // A hieromartyr's companions needn't be priests.
    val single = if (kind == SaintKind.PRIEST_MARTYR || !companions) RELATIVES.replace(names, "") else names
    val virgin = title.contains("virgin", ignoreCase = true)

    if (title.endsWith("s", ignoreCase = true) ||
        SEVERAL in single || companions && kind != SaintKind.PRIEST_MARTYR || LIST in rest
    ) {
        if (kind != SaintKind.MARTYR && ANOTHER_KIND in names) return null
        val women = virgin || names.split(SEVERAL).all { it.firstName() in WOMEN }
        return (if (women) kind.women else kind.several)?.let { Saint("common.$it", "") }
    }
    val set = when {
        virgin || single.firstName() in WOMEN -> kind.woman
        couldBeAWoman(single) -> null
        else -> kind.one
    }
    return set?.let { Saint("common.$it", single.withoutPlace()) }
}

private fun String.withoutPlace() = replace(PLACE, "").trim()
private fun String.firstName() = substringBefore(" ")

private fun couldBeAWoman(name: String) = name.firstName().let {
    it in WOMEN || (it.endsWith("a") || it.endsWith("e")) && it !in MEN
}

/** Women in orthocal's calendar, and names that don't look like a woman's in English. */
private val WOMEN = setOf(
    "Agape", "Agatha", "Agnes", "Anastasia", "Anna", "Anthousa", "Anysia", "Argyra", "Athanasia", "Barbara", "Bassa",
    "Catherine", "Charitina", "Chionia", "Christina", "Domnina", "Elizabeth", "Eugenia", "Euphemia", "Euphrosyne",
    "Eupraxia", "Evanthia", "Fausta", "Febronia", "Felicity", "Glyceria", "Golinduc", "Hannah", "Helen", "Hope",
    "Iraida", "Irene", "Isidora", "Julia", "Juliana", "Julitta", "Justina", "Ketevan", "Kyriaki", "Lucy", "Macrina",
    "Mariamne", "Marina", "Markella", "Martha", "Mary", "Matrona", "Maura", "Melania", "Melitina", "Natalia",
    "Neonila", "Nino", "Nonna", "Olga", "Parasceva", "Paraskeva", "Paraskeve", "Pelagia", "Perpetua", "Photini",
    "Priscilla", "Sophia", "Susanna", "Susannah", "Syncletica", "Tatiana", "Thais", "Thaïs", "Thecla", "Theodora",
    "Theodosia", "Theodota", "Thomais", "Xenia", "Zenais",
)

/** Men whose names end like a woman's. */
private val MEN = setOf(
    "Aquila", "Blaise", "Elisha", "Eugene", "George", "Isidore", "Joshua", "Jude", "Kosma", "Luke", "Nikita", "Sava",
    "Savva", "Terence", "Theodore", "Zosima",
)

/** Every set [hourPlan] can name, so a test can check that hours.txt has each. */
internal val HOUR_SETS: Set<String> = buildSet {
    (1..8).mapTo(this) { "tone$it" }
    (MOVABLE_FEASTS + FIXED_FEASTS).mapTo(this) { it.set }
    addAll(OWN_DATES.values + HOLY_WEEK.values + OWN_SUNDAYS.values + "thomas")
    addAll((OWN_DAYS.values + WEEKDAYS.values).flatten())
    SaintKind.entries.flatMap { listOfNotNull(it.one, it.several, it.woman, it.women) }.mapTo(this) { "common.$it" }
    addAll(listOf("common.hierarch", "common.confessor"))
}
