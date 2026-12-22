package com.vikstudios.bovary.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelRecentMatch
import com.vikstudios.bovary.ui.duels.kit.DuelFriendEntry

/** A screen pushed above a tab's first screen, as a NavigationLink does on iOS. */
sealed interface Screen {
    data object History : Screen
    /** The history, opened on its cards ("Test me"). */
    data object HistoryTest : Screen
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
    /** What was already read in a section of Explore ("words", "speeches", "quotes", "expressions"). */
    data class ReadArchive(val kind: String) : Screen
    /** The path of levels. */
    data object Levels : Screen
    /** The weekly league of readers. */
    data object League : Screen
    data object Medals : Screen
    data object Statistics : Screen
    data object Customize : Screen
    data object AppIcon : Screen
    data object DeleteAccount : Screen
    data object Rate : Screen
    /** The road of the thirty leagues of the duels. */
    data object DuelLeagues : Screen
    data class Friend(val userId: String, val handle: String) : Screen
}

/** What slides up over the app, as a `.sheet` does on iOS. */
sealed interface Sheet {
    data class WordDetail(val word: Word) : Sheet
    data class SaveToCollection(val lemma: String) : Sheet
    /**
     * The offer. With `discountFirst`, the lower price shows first while its 24 hours last.
     * `source` says where it was opened from, for the analytics. `pitch` is
     * the key of the sentence that says what opens, for a gate that has one.
     */
    data class Offer(val discountFirst: Boolean = false, val source: String = "unknown", val pitch: String? = null) : Sheet
    data object FeedOptions : Sheet
    data object AddWord : Sheet
    /** The story of an expression of the feed, told one chapter at a time. */
    data class ExpressionStory(val idiom: Idiom) : Sheet

    /** A lesson of the feed, read from top to bottom. */
    data class LessonReader(val lesson: Lesson) : Sheet

    /** The answer to a question of the feed or of Explore. */
    data class CuriosityAnswer(val curiosity: Curiosity) : Sheet

    /** The day's free answer is spent: what comes back at midnight, and the offer. */
    data class StoryGate(val curiosity: Curiosity) : Sheet

    /** A level of the path, played to its result. */
    data class LevelPlay(val level: Int) : Sheet
    data object GoalPicker : Sheet
    data object LeagueRules : Sheet

    /** A ranked duel, from the choice of the subject to the result and its review. */
    data object DuelGame : Sheet

    /** A duel between friends: open it with `DuelFriendPresenter.present`. */
    data class DuelFriendGame(val entry: DuelFriendEntry) : Sheet
    /** A duel of the history, question by question (`DuelReviewStore.has` says which ones can be). */
    data class DuelReview(val match: DuelRecentMatch) : Sheet
    data class DuelLeaguePreview(val league: DuelLeague, val reached: Boolean) : Sheet

    /** A friend link opened from outside: the request, ready to send. */
    data class FriendLink(val handle: String) : Sheet
    data object EditHandle : Sheet
    data object AddFriend : Sheet
    data object MyFriendCode : Sheet
    data object ScanFriendCode : Sheet

    /** Covers the whole screen, as a `.fullScreenCover` on iOS, rather than sliding up as a card. */
    val fullScreen: Boolean 
        get() = when (this) {
            is ExpressionStory, is LessonReader, is CuriosityAnswer, is LevelPlay, DuelGame, is DuelFriendGame, is DuelReview,
            is DuelLeaguePreview -> true
            else -> false
        }

    /** As tall as what it shows, as a `.medium` sheet on iOS. */
    val compact: Boolean get() = this == GoalPicker || this is SaveToCollection
}

/**
 * Where the member is: a stack of screens for each tab, and the sheets open
 * over everything. A sheet keeps its own stack of screens (the feed's
 * options open History and Themes inside the sheet, as on iOS).
 */
object Nav {
    const val TABS = 5

    /** The index of the Duels tab, where friend links lead. */
    const val DUELS = 3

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

    /** Opens a tab on its first screen, with nothing over it. */
    fun openTab(index: Int) {
        sheets.clear()
        popToRoot(index)
        com.vikstudios.bovary.data.Settings.selectedTab.value = index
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
