package com.vikstudios.bovary.ui

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore

/**
 * The word of a notification just tapped: its lesson opens above whatever is
 * on screen, which is found again on closing; a word without a lesson opens its
 * page. It is a gift: it does not count among the day's free words. As
 * `WordLink` on iOS.
 */
object WordLink {
    /** What was opened from outside, so another word takes its place. */
    private var shown: Sheet? = null

    fun open(lemma: String, language: String?) {
        // Shown before the member changed language: the word is not of this one.
        if (language != null && language != Translations.language.code) return
        if (!Settings.hasOnboarded.value) return
        val sheet = LessonCatalog.word(lemma)?.let { Sheet.LessonReader(it) }
            ?: Catalog.word(lemma)?.let { Sheet.WordDetail(it) } ?: return
        // Already reading it: it stays where it was.
        if (Nav.sheets.lastOrNull()?.sheet == sheet) return
        shown?.let { Nav.dismiss(it) }
        shown = sheet
        Nav.present(sheet)
        UserStore.markSeen(lemma)
    }
}
