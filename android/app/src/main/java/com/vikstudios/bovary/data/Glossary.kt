package com.vikstudios.bovary.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// The terms a reader may not know (a region, an old game, a trade), as on iOS
// (`Glossary.swift`): underlined wherever they appear, a tap says what they are.

/** One entry of `glossary_<code>.json`, in the member's language. */
@Serializable
data class GlossaryEntry(
    /** The forms it takes in the texts. */
    val terms: List<String> = emptyList(),
    val title: String,
    val text: String,
    /** A picture of the asset catalogue, without its "note_" prefix. */
    val image: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    val map: Place? = null,
) {
    @Serializable
    data class Place(
        val lat: Double,
        val lon: Double,
        /** How far the region reaches around its centre; 0 for a town. */
        @SerialName("radius_km") val radiusKm: Double = 0.0,
        /** The width of the view, so that the country is recognised. */
        @SerialName("span_km") val spanKm: Double = 900.0,
        val label: String = "",
    )
}

/** One piece of a word or an expression: "coup blanc", and what it means. */
@Serializable
data class WordPiece(val word: String, val note: String)

/** Finds the terms of a glossary in a text. */
class GlossaryMatcher(entries: List<GlossaryEntry>, private val languageCode: String) {
    /** Where a term stands: `start` to `end`, not included. */
    data class Match(val start: Int, val end: Int, val entry: Int)

    // The longest first: "jeu de quilles" wins over "quilles".
    private val terms = entries.flatMapIndexed { index, entry -> entry.terms.filter { it.isNotEmpty() }.map { it to index } }
        .sortedByDescending { it.first.length }

    /** Each entry once, the first time it appears. */
    fun matches(text: String): List<Match> {
        val found = mutableListOf<Match>()
        for ((term, entry) in terms) {
            if (found.any { it.entry == entry }) continue
            var at = text.indexOf(term)
            while (at >= 0) {
                val end = at + term.length
                if (isWhole(text, at, end) && found.none { it.start < end && at < it.end }) {
                    found += Match(at, end, entry)
                    break
                }
                at = text.indexOf(term, end)
            }
        }
        return found.sortedBy { it.start }
    }

    /**
     * The term is not a piece of a longer word. Japanese and Chinese set no
     * spaces, and Korean glues its particles after the word.
     */
    private fun isWhole(text: String, start: Int, end: Int): Boolean = when (languageCode) {
        "ja", "zh-Hans", "zh-Hant" -> true
        else -> !(start > 0 && belongsToWord(text.codePointBefore(start))) &&
            (languageCode == "ko" || !(end < text.length && belongsToWord(text.codePointAt(end))))
    }

    private fun belongsToWord(character: Int): Boolean =
        Character.isLetterOrDigit(character) || Character.getType(character) == Character.NON_SPACING_MARK.toInt()
}

object Glossary {
    private class Loaded(val entries: List<GlossaryEntry>, code: String) {
        val matcher = GlossaryMatcher(entries, code)
    }

    private val file = LanguageFile { code ->
        Loaded(readAsset("glossary_$code.json") { Catalog.json.decodeFromString<List<GlossaryEntry>>(it) }.orEmpty(), code)
    }

    /** For tests. */
    fun use(code: String, entries: List<GlossaryEntry>) = file.use(code, Loaded(entries, code))

    val all: List<GlossaryEntry> get() = file.current.entries

    fun matches(text: String): List<GlossaryMatcher.Match> = file.current.matcher.matches(text)

    fun hasTerm(text: String): Boolean = matches(text).isNotEmpty()
}
