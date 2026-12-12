package com.vikstudios.bovary.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.LooksTwo
import androidx.compose.material.icons.filled.Looks3
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.ToolbarButton
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

/**
 * The home tab: one word per screen, in a vertical feed that pages like a
 * deck of cards. Above the feed: the way to Premium on the leading side, and
 * the feed's options on the trailing side.
 */
@Composable
fun WordsView() {
    val theme = AppTheme.at(Settings.theme.value)
    val filterId = Settings.feedFilter.value
    var words by remember { mutableStateOf<List<Word>>(emptyList()) }
    // The filter and the day the words on screen were chosen with.
    var loaded by remember { mutableStateOf<String?>(null) }

    // Chooses the words for the current filter, once per filter and day:
    // coming back to the tab keeps the feed where it was.
    fun load() {
        var filter = FeedFilter.find(Settings.feedFilter.value)
        // A topic kept for subscribers does not outlive the subscription. Checked
        // once the plans are known, or a subscriber would lose their filter at launch.
        if (filter.locked && !Subscriptions.isPremium && Subscriptions.plansKnown) {
            Settings.feedFilter.value = FeedFilter.everything.id
            filter = FeedFilter.everything
        }
        val key = "${filter.id}|${Days.todayOrdinal()}"
        // An empty feed is read again: a favorite may have been added meanwhile.
        if (loaded == key && words.isNotEmpty()) return
        words = filter.words()
        loaded = key
        words.firstOrNull()?.let { UserStore.markSeen(it.text) }
    }

    // The filter last seen here, to record each change once.
    var shownFilter by remember { mutableStateOf(filterId) }
    LaunchedEffect(filterId) {
        if (filterId != shownFilter) {
            Analytics.track("feed_filter_changed", mapOf("filter" to filterId, "before" to shownFilter))
            shownFilter = filterId
        }
    }
    LaunchedEffect(filterId, Subscriptions.isPremium, Subscriptions.plansKnown) { load() }
    // A new day brings new words, even if the app never left memory.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { load() }

    Box(Modifier.fillMaxSize().background(theme.ground)) {
        if (words.isEmpty()) {
            EmptyFeed(theme)
        } else {
            // A new filter is a new feed, read from its first word.
            key(loaded) { Feed(words, theme) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar(theme, filterId)
            // The day before the free trial ends, and on its last day.
            TrialEndingBanner(Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun Feed(words: List<Word>, theme: AppTheme) {
    val pager = rememberPagerState { words.size }
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.settledPage }.collect { page ->
            val word = words.getOrNull(page)
            if (word != null) FeedViews.log(word, page)
            if (first) {
                first = false
                return@collect
            }
            word?.let { UserStore.markSeen(it.text) }
        }
    }
    VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { index ->
        val offset = (pager.currentPage - index + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f - 0.75f * offset
                val scale = 1f - 0.1f * offset
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
        ) {
            WordPage(words[index], theme)
        }
    }
}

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

@Composable
private fun TopBar(theme: AppTheme, filterId: String) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!Subscriptions.isPremium) Crown(theme)
        Spacer(Modifier.weight(1f))
        val label = tr("Feed options")
        Box(
            Modifier.size(48.dp).semantics { contentDescription = label }.clip(CircleShape)
                .pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) },
        ) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(theme.text.copy(alpha = 0.1f))
                .border(1.5.dp, theme.text.copy(alpha = 0.25f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Tune, null, tint = theme.text, modifier = Modifier.size(22.dp))
            }
            // A dot says the feed is filtered.
            if (filterId != FeedFilter.everything.id) {
                Box(Modifier.align(Alignment.TopEnd).size(11.dp).clip(CircleShape).background(Palette.gold)
                    .border(2.dp, theme.ground, CircleShape))
            }
        }
    }
}

/** The crown opens the offer. While the lower price has time left, it counts that time down, second by second. */
@Composable
private fun Crown(theme: AppTheme) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val counting = Subscriptions.hasDiscount && DiscountWindow.remaining(now) > 0
    LaunchedEffect(counting) {
        while (counting) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    Row(
        Modifier.height(48.dp).clip(CircleShape).background(theme.text.copy(alpha = 0.1f))
            .border(1.5.dp, theme.text.copy(alpha = 0.25f), CircleShape)
            .pressable {
                Haptics.tap()
                Analytics.track("premium_crown_tapped", mapOf("counting" to counting))
                Nav.present(Sheet.Offer(discountFirst = true, source = "home_crown"))
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(Icons.Filled.WorkspacePremium, null, tint = Palette.gold, modifier = Modifier.size(18.dp))
        val left = DiscountWindow.remaining(now)
        Text(if (counting && left > 0) tr("Offer ends in %@", DiscountWindow.clock(left)) else tr("Premium"),
            style = sans(14, FontWeight.SemiBold), color = theme.text, maxLines = 1)
    }
}

/** The filter has no word to show: say so, and offer the way back. */
@Composable
private fun EmptyFeed(theme: AppTheme) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Text(tr("Nothing here yet"), style = serif(30), color = theme.text)
        Text(tr("No word matches this filter for now."), style = serif(19, bold = false),
            color = theme.text.copy(alpha = 0.75f), textAlign = TextAlign.Center)
        Text(tr("All words"), style = sans(16, FontWeight.SemiBold), color = theme.ground,
            modifier = Modifier.padding(top = 10.dp).height(50.dp).clip(CircleShape).background(theme.text)
                .pressable { Haptics.tap(); Settings.feedFilter.value = FeedFilter.everything.id }
                .padding(horizontal = 24.dp, vertical = 14.dp))
    }
}

@Composable
private fun WordPage(word: Word, theme: AppTheme) {
    val context = LocalContext.current
    val liked = UserStore.isFavorite(word.text)
    val saved = UserStore.isSaved(word.text)
    Column(Modifier.padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(word.text, style = serif(52), color = theme.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val listen = tr("Listen to %@", word.text)
        Row(
            Modifier.heightIn(min = 48.dp).semantics { contentDescription = listen }.clip(CircleShape)
                .background(theme.text.copy(alpha = 0.08f)).border(1.5.dp, theme.text.copy(alpha = 0.25f), CircleShape)
                .pressable {
                    Haptics.tap()
                    Speaker.say(word.text)
                    Analytics.track("pronunciation_played", mapOf("lemma" to word.text, "source" to "feed"))
                }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr(word.pronunciation.ifEmpty { "Listen" }), style = sans(16, FontWeight.Medium), color = theme.text)
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = theme.text, modifier = Modifier.size(20.dp))
        }
        Text(word.definition, style = serif(22, bold = false), color = theme.text, textAlign = TextAlign.Center)
        // The way into the word's story: the one thing to tap on the page.
        Row(
            Modifier.padding(top = 14.dp).heightIn(min = 52.dp).clip(CircleShape).background(theme.text)
                .pressable {
                    Haptics.tap()
                    Nav.present(Sheet.WordDetail(word))
                    Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to "feed"))
                }.padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = theme.ground, modifier = Modifier.size(18.dp))
            Text(tr("Discover its story"), style = sans(17, FontWeight.SemiBold), color = theme.ground)
        }
        Row(Modifier.graphicsLayer { alpha = 0.85f }, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            PageAction(Icons.Filled.Share, "Share", theme) {
                Analytics.track("word_shared", mapOf("lemma" to word.text, "source" to "feed"))
                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "${word.text}: ${word.definition}")
                context.startActivity(Intent.createChooser(intent, null))
            }
            PageAction(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Add to a collection", theme) {
                Haptics.tap()
                Nav.present(Sheet.SaveToCollection(word.text))
            }
            PageAction(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite", theme) {
                Haptics.tap()
                UserStore.toggleFavorite(word.text)
            }
        }
    }
}

@Composable
private fun PageAction(icon: ImageVector, label: String, theme: AppTheme, onClick: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.clip(CircleShape).pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = theme.text, modifier = Modifier.size(26.dp))
    }
}

// The feed's options

/** The icon of a filter, by the name `FeedFilter` gives it. */
fun filterIcon(name: String): ImageVector = when (name) {
    "sparkles" -> Icons.Filled.AutoAwesome
    "heart" -> Icons.Filled.FavoriteBorder
    "person" -> Icons.Filled.Person
    "megaphone" -> Icons.Filled.Campaign
    "forum" -> Icons.Filled.Forum
    "briefcase" -> Icons.Filled.BusinessCenter
    "books" -> Icons.AutoMirrored.Filled.LibraryBooks
    "science" -> Icons.Filled.Science
    "leaf" -> Icons.Filled.Spa
    "flight" -> Icons.Filled.Flight
    "account_balance" -> Icons.Filled.AccountBalance
    "one" -> Icons.Filled.LooksOne
    "two" -> Icons.Filled.LooksTwo
    "three" -> Icons.Filled.Looks3
    "quote" -> Icons.Filled.FormatQuote
    "heart_filled" -> Icons.Filled.Favorite
    "eye_off" -> Icons.Filled.VisibilityOff
    else -> Icons.AutoMirrored.Filled.Label
}

/** What the three dots open: the filters, then the history and the themes. */
@Composable
fun FeedSheet() {
    ScreenFrame("Your feed", showBack = false, actions = { ToolbarButton("Done") { Nav.dismiss(Sheet.FeedOptions) } }) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            FilterChip(FeedFilter.everything, Modifier.rise(0.05))
            FilterSection("By theme", FeedFilter.topics, Modifier.rise(0.1))
            FilterSection("By level", FeedFilter.levels, Modifier.rise(0.15))
            FilterSection("Yours", FeedFilter.personal, Modifier.rise(0.2))
            Column(Modifier.rise(0.25).card(20.dp)) {
                LinkRow(Icons.Filled.History, "History") { Nav.push(Screen.History) }
                Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(Palette.line))
                LinkRow(Icons.Filled.Palette, "Themes") { Nav.push(Screen.Themes) }
            }
        }
    }
}

@Composable
private fun FilterSection(title: String, filters: List<FeedFilter>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardLabel(title)
        filters.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { FilterChip(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FilterChip(filter: FeedFilter, modifier: Modifier) {
    val on = filter.id == Settings.feedFilter.value
    val locked = filter.isLocked(Subscriptions.isPremium)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { selected = on }.clip(shape)
            .background(if (on) Palette.brandBlue else Color.White)
            .border(1.5.dp, if (on) Color.Transparent else Palette.line, shape)
            .pressable {
                if (locked) {
                    Haptics.tap()
                    Nav.present(Sheet.Offer(source = "feed_options"))
                } else {
                    Haptics.select()
                    Settings.feedFilter.value = filter.id
                    Nav.dismiss(Sheet.FeedOptions)
                }
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(filterIcon(filter.icon), null, tint = if (on) Color.White else Palette.brandBlue, modifier = Modifier.size(20.dp))
        Text(tr(filter.name), style = sans(15, FontWeight.SemiBold), color = if (on) Color.White else Palette.ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (locked) Icon(Icons.Filled.Lock, null, tint = Palette.muted, modifier = Modifier.size(14.dp))
    }
}

/** A row that opens another screen: an icon, a title, a chevron. */
@Composable
fun LinkRow(icon: ImageVector, title: String, trailing: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.width(24.dp).size(20.dp))
        Text(tr(title), style = sans(16, FontWeight.Medium), color = Palette.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = sans(15), color = Palette.muted, maxLines = 1)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

// A word in full

/** Everything about one word. Its story comes first, on a card of its own. */
@Composable
fun WordDetailView(word: Word) {
    Column(
        Modifier.fillMaxSize().background(Palette.cream).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(word.text, style = serif(40), color = Palette.ink)
            if (word.pronunciation.isNotEmpty()) Text(tr("/%@/", word.pronunciation), style = sans(15), color = Palette.muted)
        }
        Text(word.definition, style = serif(22, bold = false), color = Palette.ink)
        if (word.origin.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardLabel("Its story")
                Text(word.origin, style = serif(19, bold = false), color = Palette.ink)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CardLabel("Example")
            Text(word.example, style = sans(17), color = Palette.ink)
        }
        if (!word.quote.isNullOrEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CardLabel("In literature")
                Text(word.quote, style = serif(18, bold = false), color = Palette.ink)
                if (!word.quoteSource.isNullOrEmpty()) Text(tr("— %@", word.quoteSource), style = sans(14), color = Palette.muted)
            }
        }
        if (word.synonyms.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardLabel("Synonyms")
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    word.synonyms.forEach { synonym ->
                        Text(synonym, style = sans(14, FontWeight.Medium), color = Palette.synonymText, maxLines = 1,
                            modifier = Modifier.clip(CircleShape).background(Palette.blueTint)
                                .padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }
}

