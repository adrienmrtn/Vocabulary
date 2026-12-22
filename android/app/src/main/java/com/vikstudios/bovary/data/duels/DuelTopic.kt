package com.vikstudios.bovary.data.duels

import androidx.compose.ui.graphics.Color
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.ui.Palette

/** What a ranked duel is about, chosen before the search: the server's `p_subject`. Titles and rules are read through `tr`. */
enum class DuelTopic(val id: String, val title: String, val rule: String, /** A kit object. */ val art: String, val color: Color) {
    MIXED("mixed", "A bit of everything", "Words, expressions, quotes and speeches", "obj_trophy", Palette.brandBlue),
    WORDS("words", "Words", "Meanings, synonyms, odd one out, say it better", "obj_book", Palette.brandBlue),
    EXPRESSIONS("expressions", "Expressions", "What they mean, where they come from", "obj_bubble", Palette.coral),
    QUOTES("quotes", "Quotes", "Who said it, the missing word", "obj_quill", Palette.accentPink),
    SPEECHES("speeches", "Speeches", "Great speeches, their lines and their dates", "obj_letter", Palette.plum);

    val tint: Color get() = color.copy(alpha = 0.12f)

    companion object {
        private const val KEY = "duel.topic"

        /** The member's last choice (Mixed the first time). */
        var current: DuelTopic
            get() = entries.firstOrNull { it.id == Prefs.string(KEY) } ?: MIXED
            set(value) = Prefs.putString(KEY, value.id)
    }
}
