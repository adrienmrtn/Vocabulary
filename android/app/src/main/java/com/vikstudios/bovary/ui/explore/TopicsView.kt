package com.vikstudios.bovary.ui.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LockBadge
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.StatusBarScrim
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.openTopic
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.feed.allowed
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

private val shortcuts = listOf(
    Triple("Favorites", "bonus_heart", Screen.Favorites),
    Triple("Collections", "obj_books", Screen.Collections),
    Triple("Your own words", "obj_book", Screen.OwnWords),
    Triple("History", "obj_openbook", Screen.History),
)

/**
 * The Explore tab, in four: words (the member's lists, the topics and every
 * word lesson), great speeches by era, famous quotations by author, and the
 * expressions of the language by the world they were born in. One search
 * field narrows whichever is open.
 */
@Composable
fun TopicsView() {
    var query by rememberSaveable { mutableStateOf("") }
    // The narrowing inside a section: an era, an author or a theme.
    var facet by rememberSaveable { mutableStateOf<String?>(null) }
    val section = ExploreFilter.of(exploreSection.value)
    val language = Translations.language
    val lessons = remember(language, section) {
        lessonIndex(section.kind?.let { LessonCatalog.of(it) }.orEmpty(), language.locale)
    }
    val idioms = remember(language, section) {
        idiomIndex(if (section == ExploreFilter.EXPRESSIONS) ExpressionCatalog.all else emptyList(), language.locale)
    }
    val topics = remember(language) {
        // The name as the member reads it, and the English one.
        SearchIndex(Topic.all, language.locale) { listOf(tr(it.name), it.name) }
    }
    val choose = { id: String? -> facet = id }
    // The page rises in once: not again when a row scrolls back into view, nor on the way back from a screen.
    var entering by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(700)
        entering = false
    }
    val rise = { seconds: Double -> if (entering) Modifier.rise(seconds) else Modifier }

    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        LazyColumn(Modifier.fillMaxSize().imePadding(), list,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("header") { ScreenHeader("Explore") }
            item("sections") {
                SectionSwitch(section, Modifier.padding(top = 6.dp).then(rise(0.03))) {
                    Analytics.track("explore_filter_changed", mapOf("filter" to it.id, "before" to section.id))
                    exploreSection.value = it.id
                    facet = null
                }
            }
            item("search") { SearchField(query, Modifier.padding(vertical = 6.dp).then(rise(0.05))) { query = it } }
            when (section) {
                ExploreFilter.WORDS -> words(query, topics, lessons, rise)
                ExploreFilter.SPEECHES -> speeches(query, lessons, facet, choose)
                ExploreFilter.QUOTES -> quotes(query, lessons, facet, choose)
                ExploreFilter.EXPRESSIONS -> expressions(query, idioms, facet, choose)
            }
        }
        StatusBarScrim { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset }
    }
}

// The sections

private fun LazyListScope.words(
    query: String,
    topics: SearchIndex<Topic>,
    lessons: SearchIndex<Lesson>,
    rise: (Double) -> Modifier,
) {
    if (query.isBlank()) {
        items(shortcuts.chunked(2), key = { "shortcuts-${it[0].first}" }) { pair ->
            Row(rise(0.08).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (title, image, screen) -> ShortcutTile(title, image, screen, Modifier.weight(1f)) }
            }
        }
    }
    val found = topics.matching(query)
    if (found.isNotEmpty()) {
        item("topics") { SectionTitle("Topics", rise(0.12)) }
        items(found.chunked(2), key = { "topic-${it[0].slug}" }) { pair ->
            Row(rise(0.12), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { TopicTile(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    val told = lessons.matching(query)
    if (told.isNotEmpty()) {
        item("stories") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FitText(tr("Word stories"), serif(22), Palette.ink, Modifier.weight(1f).padding(top = 8.dp).semantics { heading() },
                    minScale = 0.7f, textAlign = TextAlign.Start)
                if (hasArchive(query, lessons)) {
                    AlreadyReadLink(Modifier.padding(top = 8.dp)) { Nav.push(Screen.ReadArchive(ExploreFilter.WORDS.id)) }
                }
            }
        }
        lessonRows(query, unread(query, told))
    }
    if (found.isEmpty() && told.isEmpty()) item("nothing") { NothingHere() }
}

/** The speeches, by era. */
private fun LazyListScope.speeches(query: String, lessons: SearchIndex<Lesson>, facet: String?, choose: (String?) -> Unit) {
    val groups = unread(query, lessons.matching(query)).groupBy { ExploreEra.of(it.hand) }.toSortedMap()
    intro("obj_letter", "Speeches that changed history",
        "Who spoke, what was at stake, and the words that carried the crowd.", ExploreFilter.SPEECHES, hasArchive(query, lessons))
    facets(groups.keys.map { it.name to tr(it.title) }, facet, choose)
    // An era emptied by a search no longer narrows anything.
    val era = groups.keys.firstOrNull { it.name == facet }
    if (era == null && query.isBlank() && groups.isNotEmpty()) {
        // Era by era, oldest first.
        groups.forEach { (each, group) ->
            item("era-${each.name}") { GroupTitle(tr(each.title)) }
            lessonRows(query, group)
        }
    } else {
        lessonRows(query, if (era != null) groups.getValue(era) else groups.values.flatten())
    }
}

/** The quotations, by author. */
private fun LazyListScope.quotes(query: String, lessons: SearchIndex<Lesson>, facet: String?, choose: (String?) -> Unit) {
    val items = unread(query, lessons.matching(query))
    val authors = ExploreAuthor.ranked(items.map { it.hand })
    intro("obj_quill", "Words that stayed",
        "The famous lines of your language: who wrote them, when, and why they work.", ExploreFilter.QUOTES, hasArchive(query, lessons))
    facets(authors.map { it to it }, facet, choose)
    lessonRows(query, if (facet in authors) items.filter { ExploreAuthor.of(it.hand) == facet } else items)
}

/** The expressions, by theme. */
private fun LazyListScope.expressions(query: String, idioms: SearchIndex<Idiom>, facet: String?, choose: (String?) -> Unit) {
    val read = ExpressionProgress.read
    val found = idioms.matching(query)
    val items = if (query.isBlank()) found.filter { it.id !in read } else found
    val themes = IdiomTheme.order.filter { theme -> items.any { it.theme == theme } }
    val archive = query.isBlank() && idioms.items.any { it.id in read }
    intro("obj_bubble", "The expressions of your language",
        "Where they were born, what they meant then, and how to use them today.", ExploreFilter.EXPRESSIONS, archive)
    facets(themes.map { it to tr(IdiomTheme.title(it)) }, facet, choose)
    if (items.isEmpty()) {
        item("nothing") { if (archive) AllRead() else NothingHere() }
    }
    items(if (facet in themes) items.filter { it.theme == facet } else items, key = { "idiom-${it.id}" },
        contentType = { "story" }) { item ->
        IdiomRow(item, item.id in read, Modifier.animateItem(fadeOutSpec = null)) {
            if (!gated(item.id, "expression", read)) openIdiom(item, "explore")
        }
    }
}

// Their pieces

private fun LazyListScope.intro(art: String, title: String, line: String, section: ExploreFilter, archive: Boolean) {
    item("intro") { SectionIntro(art, title, line) }
    if (archive) {
        item("archive") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                AlreadyReadLink { Nav.push(Screen.ReadArchive(section.id)) }
            }
        }
    }
}

private fun LazyListScope.facets(options: List<Pair<String, String>>, facet: String?, choose: (String?) -> Unit) {
    if (options.size > 1) {
        item("facets") { FacetChips(options, facet.takeIf { id -> options.any { it.first == id } }, choose) }
    }
}

private fun LazyListScope.lessonRows(query: String, lessons: List<Lesson>) {
    val read = LessonProgress.read
    if (lessons.isEmpty()) {
        item("nothing") { if (query.isBlank() && read.isNotEmpty()) AllRead() else NothingHere() }
    }
    items(lessons, key = { "lesson-${it.id}" }, contentType = { "story" }) { lesson ->
        LessonRow(lesson, lesson.id in read, Modifier.animateItem(fadeOutSpec = null)) {
            if (if (lesson.isWord) allowed(lesson) else !gated(lesson.id, lesson.kind, read)) openLesson(lesson, "explore_list")
        }
    }
}

/** What is still to read: a story read leaves the list for "Already read". A search looks through everything. */
private fun unread(query: String, items: List<Lesson>): List<Lesson> =
    if (query.isBlank()) items.filter { it.id !in LessonProgress.read } else items

private fun hasArchive(query: String, lessons: SearchIndex<Lesson>): Boolean =
    query.isBlank() && lessons.items.any { it.id in LessonProgress.read }

internal fun openLesson(lesson: Lesson, source: String) {
    Analytics.track("lesson_opened", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to source))
    Nav.present(Sheet.LessonReader(lesson))
}

internal fun openIdiom(idiom: Idiom, source: String) {
    Analytics.track("expression_opened", mapOf("id" to idiom.id, "source" to source))
    Nav.present(Sheet.ExpressionStory(idiom))
}

/**
 * True when the story stays locked: speeches, quotes and expressions open with
 * Premium, unless read before. The offer opens in their place.
 */
private fun gated(id: String, kind: String, read: Set<String>): Boolean {
    if (Subscriptions.isPremium || id in read) return false
    Analytics.track("gate_shown", mapOf("gate" to "explore", "kind" to kind, "id" to id))
    Nav.present(Sheet.Offer(source = "explore_gate",
        pitch = "Unlock every speech, quote and expression to cultivate yourself with Bovary Premium"))
    return true
}

@Composable
private fun ShortcutTile(title: String, image: String, screen: Screen, modifier: Modifier) {
    Row(modifier.fillMaxHeight().heightIn(min = 64.dp).card().semantics { role = Role.Button }.pressable { Nav.push(screen) }
        .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FitImage(image, Modifier.size(46.dp))
        // Half a tile is narrow: large text barely grows here, so no word is cut.
        val size = with(LocalDensity.current) { 16 * minOf(fontScale, 1.05f) / fontScale }
        Text(tr(title), style = sans(size, FontWeight.Medium), color = Palette.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** A theme, on Explore and on Practice: its scene from edge to edge, its name, and how many words it holds. */
@Composable
fun TopicTile(topic: Topic, modifier: Modifier = Modifier, count: Int? = null,
              onClick: () -> Unit = { openTopic(topic, Screen.TopicWords(topic.slug)) }) {
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.clip(shape).background(Color.White).border(1.5.dp, Palette.line, shape)
        .semantics { role = Role.Button }.pressable { onClick() }) {
        Column {
            Image(painterResource(Images.res(topic.art)), null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.18f).background(Palette.blueTint))
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FitText(tr(topic.name), slab(18), Palette.ink, minScale = 0.65f, textAlign = TextAlign.Start)
                if (count != null) FitText(tr("%@ words", "$count"), sans(13, FontWeight.Medium), Palette.muted,
                    minScale = 0.7f, textAlign = TextAlign.Start)
            }
        }
        if (topic.isLocked(Subscriptions.isPremium)) LockBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}
