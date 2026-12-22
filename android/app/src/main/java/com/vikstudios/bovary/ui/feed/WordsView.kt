package com.vikstudios.bovary.ui.feed

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.billing.TrialEndingBanner
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.WordDifficulty
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.lessons.LessonPage
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import kotlin.math.absoluteValue
import kotlinx.coroutines.delay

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
    /** The page on screen is a lesson: its picture runs under the top bar. */
    var onLesson by mutableStateOf(false)
    var shownFilter: String? = null
    var shownDifficulty: Int? = null
}

/**
 * The home tab: one word per screen, in a vertical feed that pages like a
 * deck of cards, with a question or an expression after every second word.
 * Above the feed: the feed's options, where the member is in today's words,
 * and the way to Premium.
 */
@Composable
fun WordsView() {
    val theme = AppTheme.at(Settings.theme.value)
    val filterId = Settings.feedFilter.value
    val difficulty = Settings.wordDifficulty.value
    val memory = FeedMemory

    // Lays out the pages for the current filter, once per filter, day and
    // difficulty: coming back to the tab keeps the feed where it was.
    fun load() {
        var filter = FeedFilter.find(Settings.feedFilter.value)
        // A topic kept for subscribers does not outlive the subscription. Checked
        // once the plans are known, or a subscriber would lose their filter at launch.
        if (filter.locked && !Subscriptions.isPremium && Subscriptions.plansKnown) {
            Settings.feedFilter.value = FeedFilter.everything.id
            filter = FeedFilter.everything
        }
        // The language is part of it: the feed is kept while the member visits the other tabs.
        val key = "${Translations.language.code}|${filter.id}|${Days.todayOrdinal()}|${WordDifficulty.level}"
        // An empty feed is read again: a favorite may have been added meanwhile.
        if (memory.loaded == key && memory.words.isNotEmpty()) return
        val words = filter.words()
        val idioms = if (filter.kind == FeedFilter.Kind.Everything) {
            ExpressionCatalog.today(maxOf(1, words.size / 4), WordDifficulty.level)
        } else emptyList()
        memory.words = words
        // A language with lessons has a feed made of them, as on iOS: each word as its
        // illustrated lesson, and a great speech now and then. No question, no expression.
        memory.items = if (LessonCatalog.all.isNotEmpty()) {
            val stories = if (filter.kind == FeedFilter.Kind.Everything) LessonCatalog.today() else emptyList()
            FeedItem.lessons(words, stories) { LessonCatalog.word(it) }
        } else {
            FeedItem.layout(words, idioms, UserStore.state.history.map { it.lemma }.toSet())
        }
        memory.onLesson = memory.items.firstOrNull() is FeedItem.OfLesson
        // The first pictures are fetched before the feed is looked at.
        LessonPictures.prefetch(covers(memory.items, 0).take(6))
        memory.loaded = key
        memory.position = 0
        memory.page = 0
        words.firstOrNull()?.let { UserStore.markSeen(it.text) }
    }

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
    LaunchedEffect(filterId, difficulty, Subscriptions.isPremium, Subscriptions.plansKnown) { load() }
    // A new day brings new words, even if the app never left memory.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { load() }

    Box(Modifier.fillMaxSize().background(theme.ground)) {
        if (memory.words.isEmpty()) {
            EmptyFeed(theme)
        } else {
            // A new filter is a new feed, read from its first word.
            key(memory.loaded) { Feed(memory.items, memory.words, theme) { memory.position = it } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (memory.onLesson && memory.words.isNotEmpty()) {
                LessonTopBar(theme)
            } else {
                TopBar(theme, filterId, memory.position, memory.words.size)
            }
            // The day before the free trial ends, and on its last day.
            TrialEndingBanner(Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun Feed(items: List<FeedItem>, words: List<Word>, theme: AppTheme, onPosition: (Int) -> Unit) {
    val pager = rememberPagerState(initialPage = FeedMemory.page.coerceIn(0, maxOf(0, items.size - 1))) { items.size }
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.settledPage }.collect { page ->
            FeedMemory.page = page
            val item = items.getOrNull(page) ?: return@collect
            if (!first) Haptics.page()
            FeedMemory.onLesson = item is FeedItem.OfLesson
            // The pictures of the pages that follow are fetched while this one is read.
            LessonPictures.prefetch(covers(items, page + 1).take(5))
            when (val shown = item.base) {
                is FeedItem.OfLesson -> {
                    if (!first) Analytics.track("lesson_viewed", mapOf("id" to shown.lesson.id))
                    // A word shown as its lesson is still a word of the day.
                    val index = words.indexOfFirst { it.text == shown.lesson.id }
                    if (index >= 0) {
                        onPosition(index)
                        FeedViews.log(words[index], index)
                        if (!first) UserStore.markSeen(words[index].text)
                    }
                }
                is FeedItem.OfQuiz -> if (!first) Analytics.track("feed_quiz_viewed", mapOf("slot" to "${shown.quiz.slot}"))
                is FeedItem.OfIdiom -> if (!first) Analytics.track("expression_viewed", mapOf("id" to shown.idiom.id))
                is FeedItem.OfWord -> {
                    val index = words.indexOf(shown.word).coerceAtLeast(0)
                    onPosition(index)
                    FeedViews.log(shown.word, index)
                    if (!first) UserStore.markSeen(shown.word.text)
                }
                is FeedItem.OfCuriosity, is FeedItem.Again -> Unit
            }
            first = false
        }
    }
    VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { items[it].key }) { index ->
        // A lesson is a picture: it slides whole, as a video would.
        val flat = items[index] is FeedItem.OfLesson
        val offset = if (flat) 0f
        else (pager.currentPage - index + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f - 0.75f * offset
                val scale = 1f - 0.1f * offset
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
        ) {
            when (val item = items[index].base) {
                is FeedItem.OfWord -> WordPage(item.word, theme)
                is FeedItem.OfIdiom -> ExpressionPage(item.idiom, theme) { Nav.present(Sheet.ExpressionStory(item.idiom)) }
                is FeedItem.OfQuiz -> FeedQuizPage(item.quiz, theme)
                is FeedItem.OfLesson -> LessonPage(item.lesson,
                    lemma = item.lesson.id.takeIf { id -> words.any { it.text == id } }) {
                    Nav.present(Sheet.LessonReader(item.lesson))
                }
                is FeedItem.OfCuriosity, is FeedItem.Again -> Unit
            }
        }
    }
}

/** The pictures of the lessons from a place of the feed on. */
private fun covers(items: List<FeedItem>, from: Int): List<String> =
    items.drop(from).mapNotNull { (it as? FeedItem.OfLesson)?.lesson?.cover }

/** The word on screen and since when, for the time spent on each word (`word_viewed`). */
private object FeedViews {
    private var lemma: String? = null
    private var since = 0L

    /** Records the word now on screen, with how long the previous one stayed. Coming back to the same word is not a new view. */
    fun log(word: Word, position: Int) {
        if (word.text == lemma) return
        val now = System.currentTimeMillis()
        val details = mutableMapOf<String, Any?>(
            "lemma" to word.text,
            "position" to position,
            "filter" to Settings.feedFilter.value,
            "level" to word.level,
            "topic" to word.topics?.firstOrNull(),
            "favorite" to UserStore.isFavorite(word.text),
        )
        lemma?.let { previous ->
            details["prev_lemma"] = previous
            details["prev_dwell_ms"] = now - since
        }
        lemma = word.text
        since = now
        Analytics.track("word_viewed", details)
    }
}

/** The feed's options on the leading side, where the member is in the middle, the crown on the trailing side. */
@Composable
private fun TopBar(theme: AppTheme, filterId: String, position: Int, total: Int) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val label = tr("Feed options")
        Box(Modifier.size(44.dp).semantics { contentDescription = label }) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(theme.text.copy(alpha = 0.07f))
                    .pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Tune, null, tint = theme.text, modifier = Modifier.size(21.dp))
            }
            // A dot says the feed is filtered.
            if (filterId != FeedFilter.everything.id) {
                Box(Modifier.align(Alignment.TopEnd).size(11.dp).clip(CircleShape).background(Palette.accentPink)
                    .border(2.dp, theme.ground, CircleShape))
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (total > 0) Progress(theme, position, total)
        }
        if (!Subscriptions.isPremium) Crown(theme) else Spacer(Modifier.size(44.dp))
    }
}

/** Over a lesson's picture: Bovary's mark, then the filter and the crown in white. */
@Composable
private fun LessonTopBar(theme: AppTheme) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(painterResource(R.drawable.lesson_logo), contentDescription = null,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)))
        Text("Bovary", style = slab(20).copy(shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 12f)),
            color = Color.White, maxLines = 1)
        Spacer(Modifier.weight(1f))
        val label = tr("Feed options")
        Box(
            Modifier.size(44.dp).semantics { contentDescription = label }.clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Tune, null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        if (!Subscriptions.isPremium) Crown(theme, onPicture = true)
    }
}

/**
 * Where the member is in today's words: "3/20" and a bar. Opens the feed's
 * options. The count is never cut or wrapped: the bar beside it gives way instead.
 */
@Composable
private fun Progress(theme: AppTheme, position: Int, total: Int) {
    val shown = minOf(position + 1, total)
    val fraction by animateFloatAsState(shown.toFloat() / maxOf(total, 1), tween(250), label = "progress")
    val label = tr("Feed options")
    Row(
        Modifier.height(36.dp).semantics { contentDescription = label; stateDescription = "$shown / $total" }
            .clip(CircleShape).background(theme.text.copy(alpha = 0.07f))
            .pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.BookmarkBorder, null, tint = theme.text, modifier = Modifier.size(16.dp))
        Text("$shown/$total", style = sans(14, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = theme.text,
            maxLines = 1, softWrap = false)
        val fill = if (Settings.theme.value == 0) Palette.teal else theme.text
        Box(Modifier.width(70.dp).height(5.dp).clip(CircleShape).background(theme.text.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(fill))
        }
    }
}

/** The crown opens the offer. While the lower price has time left, it counts that time down, second by second. */
@Composable
private fun Crown(theme: AppTheme, onPicture: Boolean = false) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val counting = Subscriptions.hasDiscount && DiscountWindow.remaining(now) > 0
    LaunchedEffect(counting) {
        while (counting) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val label = tr("Premium")
    val open = Modifier.semantics { contentDescription = label }.clip(CircleShape).pressable {
        Haptics.tap()
        Analytics.track("premium_crown_tapped", mapOf("counting" to counting))
        Nav.present(Sheet.Offer(discountFirst = true, source = "home_crown"))
    }
    if (counting) {
        val left = DiscountWindow.remaining(now)
        Row(
            Modifier.height(44.dp).then(open).background(Palette.violet).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(if (left > 0) DiscountWindow.clock(left) else tr("Premium"),
                style = sans(13, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Color.White, maxLines = 1)
        }
    } else {
        Box(Modifier.size(44.dp).then(open)
            .background(if (onPicture) Color.Black.copy(alpha = 0.45f) else theme.text.copy(alpha = 0.07f)),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.WorkspacePremium, null,
                tint = if (onPicture) Color.White else if (Settings.theme.value == 0) Palette.violet else theme.text,
                modifier = Modifier.size(22.dp))
        }
    }
}

/** The filter has no word to show: say so, and offer the way back. */
@Composable
private fun EmptyFeed(theme: AppTheme) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Text(tr("Nothing here yet"), style = serif(30), color = theme.text, textAlign = TextAlign.Center)
        Text(tr("No word matches this filter for now."), style = serif(19, bold = false),
            color = theme.text.copy(alpha = 0.75f), textAlign = TextAlign.Center)
        Text(tr("All words"), style = sans(16, FontWeight.SemiBold), color = theme.ground,
            modifier = Modifier.padding(top = 10.dp).height(50.dp).clip(CircleShape).background(theme.text)
                .pressable { Haptics.tap(); Settings.feedFilter.value = FeedFilter.everything.id }
                .padding(horizontal = 24.dp, vertical = 14.dp))
    }
}

/**
 * A word of the feed, as in 1.0.2: the word large in Roboto Slab, how it
 * sounds on a pill, its meaning, and four plain icons at the foot of the page.
 */
@Composable
private fun WordPage(word: Word, theme: AppTheme) {
    val context = LocalContext.current
    val liked = UserStore.isFavorite(word.text)
    val saved = UserStore.isSaved(word.text)
    val plain = Settings.theme.value == 0
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FeedSpacer(feedTopRoom() + 36.dp)
        FitText(word.text, slab(48), theme.text, Modifier.fillMaxWidth())
        val listen = tr("Listen to %@", word.text)
        Row(
            Modifier.padding(top = 12.dp).height(34.dp).semantics { contentDescription = listen }.clip(CircleShape)
                .background(if (plain) Palette.mint else theme.text.copy(alpha = 0.14f))
                .pressable {
                    Haptics.tap()
                    Speaker.say(word.text)
                    Analytics.track("pronunciation_played", mapOf("lemma" to word.text, "source" to "feed"))
                }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val ink = if (plain) Palette.deepTeal else theme.text
            Text(if (word.pronunciation.isEmpty()) tr("Listen") else "/${word.pronunciation}/", style = sans(16),
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = ink, modifier = Modifier.size(17.dp))
        }
        Text(word.definition, style = sans(21).copy(lineHeight = 28.sp),
            color = if (plain) Accents.slate else theme.text.copy(alpha = 0.85f), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp))
        FeedSpacer(20.dp)
        // Four plain icons: the word's story, share, favorite, save.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            PageAction(Icons.Outlined.Info, "Discover its story", theme.text) {
                Nav.present(Sheet.WordDetail(word))
                Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to "feed"))
            }
            PageAction(Icons.Outlined.Share, "Share", theme.text) {
                Analytics.track("word_shared", mapOf("lemma" to word.text, "source" to "feed"))
                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "${word.text}: ${word.definition}")
                context.startActivity(Intent.createChooser(intent, null))
            }
            PageAction(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite",
                if (liked) Palette.accentPink else theme.text, pop = liked) {
                UserStore.toggleFavorite(word.text)
            }
            PageAction(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Add to a collection", theme.text) {
                Nav.present(Sheet.SaveToCollection(word.text))
            }
        }
        Spacer(Modifier.height(feedBottomRoom()))
    }
}

@Composable
private fun PageAction(icon: ImageVector, label: String, tint: Color, pop: Boolean = false, onClick: () -> Unit) {
    val text = tr(label)
    // The heart bounces when it fills.
    val bounce = remember { Animatable(1f) }
    var last by remember { mutableStateOf(pop) }
    LaunchedEffect(pop) {
        if (pop && !last) {
            bounce.animateTo(1.25f, tween(120))
            bounce.animateTo(1f, spring(dampingRatio = 0.4f))
        }
        last = pop
    }
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.clip(CircleShape)
        .pressable { Haptics.tap(); onClick() },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp).graphicsLayer {
            scaleX = bounce.value
            scaleY = bounce.value
        })
    }
}
