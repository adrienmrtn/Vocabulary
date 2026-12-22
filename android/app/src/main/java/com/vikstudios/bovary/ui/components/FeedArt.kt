package com.vikstudios.bovary.ui.components

import com.vikstudios.bovary.data.Word

/**
 * The drawings of the home feed's pages (`FeedArt.swift`): a word without a
 * picture of its own gets one, picked from what it is about, the same one every
 * time for the same page.
 */
object FeedArt {
    /** The kit drawings that suit any word. */
    private val generic = listOf("obj_openbook", "obj_quill", "obj_books", "obj_lorgnette",
        "obj_magnifier", "obj_rose", "obj_letter", "obj_idea")

    /** The topics that have a drawing of their own in the kit. */
    private val topics = setOf("character", "society", "literature", "debate", "emotions",
        "business", "persuasion", "science", "nature", "travel", "history")

    /** A stable number for a text, the same on every launch and on iOS. */
    fun seed(text: String): Int =
        text.codePoints().toArray().fold(0) { value, code -> ((value.toLong() * 31 + code) and 0x7FFFFFFF).toInt() }

    /** The drawing of a word: that of its first topic, else one of the kit's objects. */
    fun art(word: Word): String =
        word.topics.orEmpty().firstOrNull { it in topics }?.let { "iso_$it" } ?: generic[seed(word.text) % generic.size]
}
