package app.patinaandpolish.simplyorthodox.data

/** A verse as the reading page shows it, with the [number] to print before it. */
data class NumberedVerse(val number: String, val text: String)

/** Only Holy Week's composite Gospels mix books. */
private val GOSPELS = mapOf("MAT" to "Matthew", "MRK" to "Mark", "LUK" to "Luke", "JHN" to "John")

/** "Epistle (St Basil)": which reading this is. */
val Reading.label: String
    get() = if (description.isBlank()) source else "$source ($description)".trim()

/** The passage in paragraphs. A number names its chapter, or its book, where that changes. */
fun Reading.paragraphs(): List<List<NumberedVerse>> {
    val severalBooks = passage.distinctBy { it.book }.size > 1
    val paragraphs = mutableListOf<MutableList<NumberedVerse>>()
    var last: Verse? = null
    for (verse in passage) {
        val newBook = verse.book != last?.book
        if (newBook || verse.startsParagraph) paragraphs += mutableListOf<NumberedVerse>()
        val number = when {
            newBook && severalBooks -> "${GOSPELS[verse.book] ?: verse.book} ${verse.chapter}.${verse.verse}"
            newBook || verse.chapter != last?.chapter -> "${verse.chapter}.${verse.verse}"
            else -> "${verse.verse}"
        }
        paragraphs.last() += NumberedVerse(number, verse.text)
        last = verse
    }
    return paragraphs
}
