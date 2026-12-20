package com.vikstudios.bovary.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.ui.lessons.Lesson

/** A screen pushed above a tab's first screen, as a NavigationLink does on iOS. */
sealed interface Screen {
    data object History : Screen
    data object Themes : Screen
    data object Favorites : Screen
    data object Collections : Screen
    data class Collection(val id: String) : Screen
    data object OwnWords : Screen
    data class TopicWords(val slug: String) : Screen
    data object Settings : Screen
    data object Reminders : Screen
    data object Voices : Screen
    data object Language : Screen
    /** A game. `pool` names the words asked about; null is the whole catalogue. */
    data class Game(val mode: String, val title: String, val pool: List<String>? = null, val topic: String? = null) : Screen
}

/** What slides up over the app, as a `.sheet` does on iOS. */
sealed interface Sheet {
    data class WordDetail(val word: Word) : Sheet
    data class SaveToCollection(val lemma: String) : Sheet
    /**
     * The offer. With `discountFirst`, the lower price shows first while its 24 hours last.
     * `source` says where it was opened from, for the analytics.
     */
    data class Offer(val discountFirst: Boolean = false, val source: String = "unknown") : Sheet
    data object FeedOptions : Sheet
    data object AddWord : Sheet
    /** The story of an expression of the feed, told one chapter at a time. */
    data class ExpressionStory(val idiom: Idiom) : Sheet

    /** A lesson of the feed, read from top to bottom. */
    data class LessonReader(val lesson: Lesson) : Sheet

    /** Covers the whole screen, as a `.fullScreenCover` on iOS, rather than sliding up as a card. */
    val fullScreen: Boolean get() = this is ExpressionStory || this is LessonReader
}

/**
 * Where the member is: a stack of screens for each tab, and the sheets open
 * over everything. A sheet keeps its own stack of screens (the feed's
 * options open History and Themes inside the sheet, as on iOS).
 */
object Nav {
    const val TABS = 5

    val stacks: List<SnapshotStateList<Screen>> = List(TABS) { mutableStateListOf() }

    val sheets = mutableStateListOf<SheetEntry>()

    class SheetEntry(val sheet: Sheet) {
        val stack = mutableStateListOf<Screen>()
    }

    private val tab: Int get() = com.vikstudios.bovary.data.Settings.selectedTab.value.coerceIn(0, TABS - 1)

    /** Pushes a screen where the member is: inside the top sheet if one is open, else on the current tab. */
    fun push(screen: Screen) {
        val top = sheets.lastOrNull()
        if (top != null) top.stack.add(screen) else stacks[tab].add(screen)
    }

    /** One step back: the top sheet's screen, the top sheet, or the tab's screen. False when there is nothing to close. */
    fun back(): Boolean {
        val top = sheets.lastOrNull()
        when {
            top != null && top.stack.isNotEmpty() -> top.stack.removeAt(top.stack.lastIndex)
            top != null -> sheets.removeAt(sheets.lastIndex)
            stacks[tab].isNotEmpty() -> stacks[tab].removeAt(stacks[tab].lastIndex)
            else -> return false
        }
        return true
    }

    fun present(sheet: Sheet) {
        sheets.add(SheetEntry(sheet))
    }

    /** Closes the given sheet, or the top one. */
    fun dismiss(sheet: Sheet? = null) {
        val index = if (sheet == null) sheets.lastIndex else sheets.indexOfLast { it.sheet == sheet }
        if (index >= 0) sheets.removeAt(index)
    }

    /** Back to a tab's first screen, as tapping the selected tab does. */
    fun popToRoot(tab: Int) = stacks[tab].clear()

    /** Everything closed: after a sign-out, a deletion or a new language. */
    fun reset() {
        stacks.forEach { it.clear() }
        sheets.clear()
    }
}
