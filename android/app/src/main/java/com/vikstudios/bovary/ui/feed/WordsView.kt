package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.billing.TrialEndingBanner
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.CuriosityCatalog
import com.vikstudios.bovary.data.CuriosityProgress
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.FreeAllowance
import com.vikstudios.bovary.data.IntSetting
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.WordDifficulty
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.lessons.LessonEnd
import com.vikstudios.bovary.ui.lessons.LessonPage
import com.vikstudios.bovary.ui.lessons.LessonPictures
import io.github.jan.supabase.postgrest.from
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the feed had on screen, kept while the member visits the other tabs. */
private object FeedMemory {
    var words by mutableStateOf<List<Word>>(emptyList())
    var items by mutableStateOf<List<FeedItem>>(emptyList())
    /** The language, the filter, the day and the difficulty the pages on screen were chosen with. */
    var loaded by mutableStateOf<String?>(null)
    /** Which of today's words is on screen, for the counter at the top. */
    var position by mutableIntStateOf(0)
    /** The page on screen, to come back to it. */
    var page = 0
    /** Where the pages added below today's were taken up to. */
    var tail = FeedItem.Tail()
    /** The page whose lesson, story or answer is open, so the feed knows where to move on from. */
    var opened by mutableStateOf<Opened?>(null)
    /** How many times the member has moved through the feed: until a few, the pages say that more words wait below. */
    val swipes = IntSetting("feedSwipes", 0)
    var shownFilter: String? = null
    var shownDifficulty: Int? = null

    class Opened(val page: String, val sheet: Sheet)

    fun open(page: String, sheet: Sheet) {
        LessonEnd.finished = null
        opened = Opened(page, sheet)
        Nav.present(sheet)
    }

    /**
     * Lays out the pages for the current filter, once per filter, day and
     * difficulty: coming back to the tab keeps the feed where it was.
     */
    fun load() {
        var filter = FeedFilter.find(Settings.feedFilter.value)
        // A topic kept for subscribers does not outlive the subscription. Checked
        // once the plans are known, or a subscriber would lose their filter at launch.
        if (filter.locked && !Subscriptions.isPremium && Subscriptions.plansKnown) {
            Settings.feedFilter.value = FeedFilter.everything.id
            filter = FeedFilter.everything
        }
        val level = WordDifficulty.level
        val key = "${Translations.language.code}|${filter.id}|${Days.todayOrdinal()}|$level"
        // An empty feed is read again: a favorite may have been added meanwhile.
        if (loaded == key && words.isNotEmpty()) return
        words = filter.words()
        // Stories, expressions and questions come in among the words of the unfiltered feed only.
        val whole = filter.kind == FeedFilter.Kind.Everything
        val stories = if (whole) LessonCatalog.today() else emptyList()
        val idioms = if (whole) ExpressionCatalog.today(8, level) else emptyList()
        val curiosities = if (whole) CuriosityCatalog.today(8, level) else emptyList()
        items = FeedItem.layout(words, stories, idioms, curiosities, LessonCatalog::word)
        tail = FeedItem.Tail(minOf(3, stories.size), idioms.size, curiosities.size)
        // The first page counts among the day's pages without being scrolled to.
        items.firstOrNull()?.let { FreeAllowance.reached(it.key) }
        // The first pictures are fetched before the feed is looked at.
        LessonPictures.prefetch(covers(0).take(6))
        loaded = key
        position = 0
        page = 0
        opened = null
        FeedBars.lesson = (items.firstOrNull() as? FeedItem.OfLesson)?.lesson
        words.firstOrNull()?.let { UserStore.markSeen(it.text) }
    }

    /**
     * Adds a dozen pages under the last: the words that follow today's, each
     * as its lesson when it has one, with stories, questions and expressions
     * among them. The unfiltered feed only: a filter has an end of its own.
     */
    fun extend() {
        if (FeedFilter.find(Settings.feedFilter.value).kind != FeedFilter.Kind.Everything) return
        val level = WordDifficulty.level
        val added = tail.next(
            FeedFilter.endless(words.map { it.text }.toSet()), LessonCatalog.today(),
            ExpressionCatalog.today(ExpressionCatalog.all.size, level),
            CuriosityCatalog.today(CuriosityCatalog.all.size, level), LessonCatalog::word,
        )
        if (added.isEmpty()) return
        items = items + added
        Analytics.track("feed_extended", mapOf("pages" to items.size))
    }

    /** The pictures of the lessons from a place of the feed on. */
    fun covers(from: Int): List<String> = items.drop(from).mapNotNull { (it.base as? FeedItem.OfLesson)?.lesson?.cover }
}

/**
 * The home tab: one page per screen, in a vertical feed that pages like a
 * deck of cards: the day's words told as lessons, and among them speeches,
 * quotations, expressions and questions. Above the feed: its options, where
 * the member is in today's words, and the way to Premium.
 */
@Composable
fun WordsView() {
    val theme = AppTheme.at(Settings.theme.value)
    val filterId = Settings.feedFilter.value
    val difficulty = Settings.wordDifficulty.value
    val memory = FeedMemory

    // The filter and the difficulty last seen here, to record each change once.
    LaunchedEffect(filterId) {
        val before = memory.shownFilter
        if (before != null && filterId != before) {
            Analytics.track("feed_filter_changed", mapOf("filter" to filterId, "before" to before))
        }
        memory.shownFilter = filterId
    }
    LaunchedEffect(difficulty) {
        val before = memory.shownDifficulty
        if (before != null && difficulty != before) {
            Analytics.track("word_difficulty_changed", mapOf("difficulty" to difficulty, "before" to before,
                "estimated" to WordDifficulty.estimated))
        }
        memory.shownDifficulty = difficulty
    }
    LaunchedEffect(filterId, difficulty, Subscriptions.isPremium, Subscriptions.plansKnown) { memory.load() }
    // A new day brings new words, even if the app never left memory.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { memory.load() }

    val ground by animateColorAsState(theme.ground, tween(300), label = "ground")
    Box(Modifier.fillMaxSize().background(ground)) {
        if (memory.words.isEmpty()) {
            EmptyFeed(theme)
        } else {
            // A new filter is a new feed, read from its first word.
            key(memory.loaded) { Feed(theme) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Crossfade(FeedBars.lesson != null && memory.words.isNotEmpty(), animationSpec = tween(250), label = "bar") { onPicture ->
                if (onPicture) LessonTopBar() else TopBar(theme, filterId, memory.position, memory.words.size)
            }
            // The day before the free trial ends, and on its last day.
            TrialEndingBanner(Modifier.padding(horizontal = 16.dp))
        }
    }
}

/** The pages the member may reach: all of them with Premium, the day's fifteen without, then the gate. */
private class Pages(val items: List<FeedItem>, gated: Boolean) {
    private val open = if (gated) FreeAllowance.open(items.map { it.key }) else items.size
    val count = if (open < items.size) open + 1 else open

    /** The page at this place, or null for the gate. */
    operator fun get(index: Int): FeedItem? = if (index < open) items.getOrNull(index) else null
}

@Composable
private fun Feed(theme: AppTheme) {
    val memory = FeedMemory
    val items = memory.items
    // A member without Premium, once the plans are known, so a subscriber never sees a gate while the app starts.
    val gated = !Subscriptions.isPremium && Subscriptions.plansKnown
    val pages = remember(items, gated) { Pages(items, gated) }
    val latest by rememberUpdatedState(pages)
    val pager = rememberPagerState(memory.page.coerceIn(0, maxOf(0, pages.count - 1))) { latest.count }
    val hint = memory.swipes.value < 3

    LaunchedEffect(pager) {
        snapshotFlow { (latest[pager.currentPage]?.base as? FeedItem.OfLesson)?.lesson }.collect { FeedBars.lesson = it }
    }
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.settledPage }.collect { page ->
            land(latest[page], page, arriving = !first)
            first = false
        }
    }
    // Back from a lesson, a story or an answer read to its end: the feed slides on to the next page by itself.
    val scope = rememberCoroutineScope()
    val opened = memory.opened
    val closed = opened != null && Nav.sheets.none { it.sheet == opened.sheet }
    LaunchedEffect(closed) {
        if (opened == null || !closed) return@LaunchedEffect
        memory.opened = null
        val from = items.indexOfFirst { it.key == opened.page }
        if (!readToItsEnd(opened.sheet) || from < 0 || from + 1 >= pages.count) return@LaunchedEffect
        Analytics.track("feed_moved_on", mapOf("from" to opened.page, "to" to (pages[from + 1]?.key ?: FeedItem.GATE_KEY)))
        scope.launch {
            delay(350)
            pager.animateScrollToPage(from + 1, animationSpec = spring(dampingRatio = 0.86f, stiffness = 110f))
        }
    }

    VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1,
        key = { pages[it]?.key ?: FeedItem.GATE_KEY }) { index ->
        val item = pages[index]
        // A lesson is a picture: it slides whole, as a video would.
        val flat = item?.base is FeedItem.OfLesson
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val offset = if (flat) 0f
                else (pager.currentPage - index + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                alpha = 1f - 0.75f * offset
                val scale = 1f - 0.1f * offset
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
        ) {
            when (val shown = item?.base) {
                null -> FeedGatePage(theme)
                is FeedItem.OfWord -> WordPage(shown.word, theme, first = index == 0, hint = hint)
                is FeedItem.OfIdiom -> ExpressionPage(shown.idiom, theme) {
                    memory.open(item.key, Sheet.ExpressionStory(shown.idiom))
                }
                is FeedItem.OfCuriosity -> CuriosityPage(shown.curiosity, theme) {
                    reveal(shown.curiosity, item.key, premium = !gated)
                }
                is FeedItem.OfLesson -> LessonPage(shown.lesson, hint = hint,
                    lemma = shown.lesson.id.takeIf { shown.lesson.isWord && Catalog.word(it) != null }) {
                    memory.open(item.key, Sheet.LessonReader(shown.lesson))
                }
                is FeedItem.Again -> Unit
            }
        }
    }
}

/** A page came to rest on screen: null is the gate. `arriving` is false for the page the feed opens on. */
private fun land(item: FeedItem?, page: Int, arriving: Boolean) {
    val memory = FeedMemory
    memory.page = page
    if (item == null) {
        if (arriving) Analytics.track("feed_gate_shown", mapOf("pages" to FreeAllowance.pagesToday.size))
        return
    }
    if (arriving) {
        FreeAllowance.reached(item.key)
        Haptics.page()
        if (memory.swipes.value < 3) memory.swipes.value += 1
    }
    // The pictures of the pages that follow are fetched while this one is read.
    LessonPictures.prefetch(memory.covers(page + 1).take(5))
    // Near the bottom, more pages come: the feed has no end.
    if (page >= memory.items.size - 4) memory.extend()
    val lemma = when (val shown = item.base) {
        is FeedItem.OfLesson -> {
            if (arriving) Analytics.track("lesson_viewed", mapOf("id" to shown.lesson.id))
            // A word shown as its lesson is still a word of the day.
            shown.lesson.id.takeIf { id -> memory.words.any { it.text == id } }
        }
        is FeedItem.OfWord -> shown.word.text
        is FeedItem.OfIdiom -> {
            if (arriving) Analytics.track("expression_viewed", mapOf("id" to shown.idiom.id))
            null
        }
        is FeedItem.OfCuriosity -> {
            if (arriving) Analytics.track("curiosity_shown", mapOf("id" to shown.curiosity.id))
            null
        }
        is FeedItem.Again -> null
    } ?: return
    val index = memory.words.indexOfFirst { it.text == lemma }.takeIf { it >= 0 }
    if (index != null) memory.position = index
    FeedViews.log(lemma, index)
    if (arriving) {
        UserStore.markSeen(lemma)
        Rewards.check()
    }
}

/** What was opened from a page has been read to its end. */
private fun readToItsEnd(sheet: Sheet): Boolean = when (sheet) {
    is Sheet.LessonReader -> LessonEnd.finished == sheet.lesson.id
    is Sheet.ExpressionStory -> sheet.idiom.id in ExpressionProgress.read
    is Sheet.CuriosityAnswer -> sheet.curiosity.id in CuriosityProgress.read
    else -> false
}

/**
 * Opens the answer to a question: the lesson that tells it when the language
 * has one, the answer's own chapters otherwise. Without Premium, one new
 * answer a day.
 */
private fun reveal(curiosity: Curiosity, page: String, premium: Boolean) {
    if (!FreeAllowance.mayOpenStory(curiosity.id, premium)) {
        Nav.present(Sheet.StoryGate(curiosity))
        return
    }
    FreeAllowance.openStory(curiosity.id)
    val told = curiosity.story
    if (told != null) CuriosityProgress.markRead(curiosity.id)
    FeedMemory.open(page, if (told != null) Sheet.LessonReader(told) else Sheet.CuriosityAnswer(curiosity))
}

/** The word on screen and since when, for the time spent on each word (`word_viewed`). */
private object FeedViews {
    private var lemma: String? = null
    private var since = 0L

    /** Records the word now on screen, with how long the previous one stayed. Coming back to the same word is not a new view. */
    fun log(shown: String, position: Int?) {
        if (shown == lemma) return
        val now = System.currentTimeMillis()
        val word = Catalog.word(shown)
        val details = mutableMapOf<String, Any?>(
            "lemma" to shown,
            "position" to position,
            "filter" to Settings.feedFilter.value,
            "level" to word?.level,
            "topic" to word?.topics?.firstOrNull(),
            "favorite" to UserStore.isFavorite(shown),
        )
        lemma?.let { previous ->
            details["prev_lemma"] = previous
            details["prev_dwell_ms"] = now - since
        }
        lemma = shown
        since = now
        Analytics.track("word_viewed", details)
    }
}
