package com.vikstudios.bovary.ui.explore

import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.StringSetting
import java.text.Normalizer
import java.util.Locale

// How Explore sorts what it shows, with no screen in it, so it can be tested.

/** The four sections of Explore. `title` is a key of the strings files; `kind` is null for the expressions. */
enum class ExploreFilter(val id: String, val title: String, val art: String, val kind: String?) {
    WORDS("words", "Words", "obj_book", Lesson.WORD),
    SPEECHES("speeches", "Speeches", "obj_bubble", Lesson.SPEECH),
    QUOTES("quotes", "Quotes", "obj_quill", Lesson.QUOTE),
    EXPRESSIONS("expressions", "Expressions", "obj_bubble", null);

    /** The title of what was already read in the section. */
    val archiveTitle: String get() = if (this == WORDS) "Word stories" else title

    companion object {
        fun of(id: String): ExploreFilter = entries.firstOrNull { it.id == id } ?: WORDS
    }
}

/** The section left open, kept under the iOS key. */
internal val exploreSection = StringSetting("exploreSection", ExploreFilter.WORDS.id)

/** The great eras the speeches are grouped by, from the year in their byline. */
enum class ExploreEra(val title: String) {
    ANTIQUITY("Antiquity"),
    MEDIEVAL("Middle Ages and Renaissance"),
    CLASSICAL("17th and 18th centuries"),
    NINETEENTH("19th century"),
    MODERN("20th century and after"),
    UNDATED("Other");

    companion object {
        private val year = Regex("(前?)(?<!\\d)(\\d{2,4})(?!\\d)")

        /**
         * The era of a lesson: the first year in its byline ("Danton, 1792"),
         * read in any script's digits. A year under 500 is antiquity, whether
         * the byline says "BC" in its language or not; so is a Chinese year
         * marked as before our era ("前684年").
         */
        fun of(hand: String): ExploreEra {
            val digits = hand.map { if (it.isDigit()) Character.getNumericValue(it).digitToChar() else it }.joinToString("")
            val match = year.find(digits) ?: return UNDATED
            val value = match.groupValues[2].toInt()
            return when {
                match.groupValues[1].isNotEmpty() || value < 500 -> ANTIQUITY
                value < 1600 -> MEDIEVAL
                value < 1800 -> CLASSICAL
                value < 1900 -> NINETEENTH
                else -> MODERN
            }
        }
    }
}

/** Who a quotation is by: its byline without the year ("Voltaire, 1759"). */
object ExploreAuthor {
    private val separators = charArrayOf(',', '，', '、', '،', '(')

    fun of(hand: String): String {
        val cut = hand.indexOfAny(separators)
        return hand.take(maxOf(cut, 0)).trim().ifEmpty { hand.trim() }
    }

    /** The authors of these bylines, those with the most quotations first, then in alphabetical order. */
    fun ranked(hands: List<String>): List<String> =
        hands.groupingBy { of(it) }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }
}

/** The worlds the expressions were born in. */
object IdiomTheme {
    /** In the order they are offered. */
    val order = listOf("court", "war", "sea", "farm", "kitchen", "trade", "stage", "church")

    /** A key of the strings files. */
    fun title(theme: String): String = when (theme) {
        "court" -> "Court and kings"
        "war" -> "War"
        "sea" -> "The sea"
        "farm" -> "The countryside"
        "kitchen" -> "The kitchen"
        "trade" -> "Trade and money"
        "stage" -> "The stage"
        "church" -> "The church"
        else -> "Other"
    }

    /** A drawing of the kit for the theme. */
    fun art(theme: String): String = when (theme) {
        "court" -> "obj_lorgnette"
        "war" -> "obj_trophy"
        "sea" -> "obj_letter"
        "farm" -> "obj_rose"
        "kitchen" -> "obj_flame"
        "trade" -> "obj_idea"
        "stage" -> "obj_bubble"
        "church" -> "obj_book"
        else -> "obj_quill"
    }
}

private val accents = Regex("\\p{M}+")

/** Folds case and accents, so a search finds "Émotions" with "emo". */
internal fun folded(text: String, locale: Locale): String =
    Normalizer.normalize(Normalizer.normalize(text, Normalizer.Form.NFKD).replace(accents, ""), Normalizer.Form.NFKC)
        .lowercase(locale)

/** A list ready to be searched: each item with its folded texts. */
internal class SearchIndex<T>(val items: List<T>, private val locale: Locale, texts: (T) -> List<String>) {
    private val entries = items.map { item -> item to texts(item).map { folded(it, locale) } }

    /** The items one of whose texts holds the search; all of them for an empty search. */
    fun matching(query: String): List<T> {
        val needle = folded(query.trim(), locale)
        if (needle.isEmpty()) return items
        return entries.filter { (_, texts) -> texts.any { needle in it } }.map { it.first }
    }
}

internal fun lessonIndex(items: List<Lesson>, locale: Locale) =
    SearchIndex(items, locale) { listOfNotNull(it.title, it.hand, it.definition) }

internal fun idiomIndex(items: List<Idiom>, locale: Locale) =
    SearchIndex(items, locale) { listOf(it.expression, it.meaning) }
