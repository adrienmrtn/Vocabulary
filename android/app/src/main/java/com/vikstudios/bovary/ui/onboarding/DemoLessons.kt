package com.vikstudios.bovary.ui.onboarding

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LanguageFile
import com.vikstudios.bovary.data.WordPiece
import com.vikstudios.bovary.data.readAsset
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The lesson to try on a word of the test: what `testwords_<code>.json` tells of it. */
@Serializable
internal data class WordDemo(
    val word: String,
    val definition: String = "",
    val etymology: String? = null,
    val story: String? = null,
    val example: String? = null,
    val synonyms: List<String> = emptyList(),
    val antonym: String? = null,
    val tip: String? = null,
    /** Its roots, each with its meaning, and how they join ("+" or "→"). */
    val parts: List<WordPiece> = emptyList(),
    val join: String? = null,
    /** A picture of the thing itself, without its "note_" prefix. */
    val image: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
) {
    val hasUsage: Boolean get() = example != null || synonyms.isNotEmpty() || tip != null

    companion object {
        private val words = LanguageFile { code ->
            readAsset("testwords_$code.json") { Catalog.json.decodeFromString<List<WordDemo>>(it) }.orEmpty()
        }

        fun of(word: String): WordDemo? =
            words.current.firstOrNull { it.word == word && it.definition.isNotEmpty() && it.etymology != null && it.story != null }
    }
}

/** The expression the onboarding tells, from `demoexpression_<code>.json`, English when there is none. */
@Serializable
internal data class IdiomDemo(
    val expression: String,
    val meaning: String,
    val origin: String? = null,
    val story: String? = null,
    val example: String? = null,
    val tip: String? = null,
    /** What makes it click: the first form and what it became, or its words one by one. */
    val parts: List<WordPiece> = emptyList(),
    val join: String? = null,
    /** A picture of the thing at the heart of it, without its "note_" prefix. */
    val image: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
) {
    companion object {
        private val file = LanguageFile { read(it) ?: read("en") }

        val current: IdiomDemo? get() = file.current

        private fun read(code: String): IdiomDemo? =
            readAsset("demoexpression_$code.json") { Catalog.json.decodeFromString<IdiomDemo>(it) }
                ?.takeIf { it.expression.isNotEmpty() && it.meaning.isNotEmpty() }
    }
}
