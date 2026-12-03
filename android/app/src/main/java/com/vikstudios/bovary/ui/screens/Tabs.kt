package com.vikstudios.bovary.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.FlameView
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.WeekDay
import com.vikstudios.bovary.ui.components.WeekRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import java.text.Normalizer

/** The scrolling column of a tab's first screen, under the status bar. */
@Composable
fun TabColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Palette.cream).statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

// Topics

/** Folds case and accents, so a search finds "Émotions" with "emo". */
private fun folded(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Translations.language.locale)

@Composable
fun TopicsView() {
    var query by remember { mutableStateOf("") }
    val shortcuts = listOf(
        Triple("Favorites", Icons.Filled.Favorite, Screen.Favorites),
        Triple("Collections", Icons.Filled.BookmarkBorder, Screen.Collections),
        Triple("Your own words", Icons.Filled.Edit, Screen.OwnWords),
        Triple("History", Icons.Filled.Schedule, Screen.History),
    )
    val trimmed = query.trim()
    val topics = if (trimmed.isEmpty()) Topic.all else Topic.all.filter {
        // The name as the member reads it, whatever its case and accents.
        folded(tr(it.name)).contains(folded(trimmed)) || folded(it.name).contains(folded(trimmed))
    }
    TabColumn {
        ScreenHeader("Explore topics")
        Row(
            Modifier.rise(0.04).fillMaxWidth().height(48.dp).clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.Search, null, tint = Palette.muted)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text(tr("Search"), style = sans(16), color = Palette.muted)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = sans(16).copy(color = Palette.ink),
                    cursorBrush = SolidColor(Palette.brandBlue),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth())
            }
        }
        Column(Modifier.rise(0.08), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shortcuts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (title, icon, screen) ->
                        Row(
                            Modifier.weight(1f).height(64.dp).card().pressable { Nav.push(screen) }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(22.dp))
                            Text(tr(title), style = sans(16, FontWeight.Medium), color = Palette.ink, maxLines = 2)
                        }
                    }
                }
            }
        }
        SectionTitle("About ourselves", Modifier.rise(0.12))
        Column(Modifier.rise(0.16), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            topics.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { topic -> TopicTile(topic, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * The one way into a topic. A topic kept for subscribers opens the offer
 * instead of its destination, and opens normally once the member subscribes.
 */
fun openTopic(topic: Topic, destination: Screen) {
    if (topic.isLocked(Subscriptions.isPremium)) {
        Haptics.tap()
        Nav.present(Sheet.Offer(source = "topic"))
    } else {
        Nav.push(destination)
    }
}

@Composable
fun TopicTile(topic: Topic, modifier: Modifier = Modifier) {
    Column(modifier.card().pressable { openTopic(topic, Screen.TopicWords(topic.slug)) }) {
        Box(Modifier.fillMaxWidth().height(124.dp)) {
            FillImage(topic.image, Modifier.fillMaxSize())
            if (topic.isLocked(Subscriptions.isPremium)) LockBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        // Two lines kept for every name, so the tiles line up.
        Text(tr(topic.name), style = serif(18), color = Palette.ink, maxLines = 2, minLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
    }
}

/** The small lock drawn on a topic kept for subscribers. */
@Composable
fun LockBadge(modifier: Modifier = Modifier) {
    val label = tr("Premium")
    Box(modifier.size(28.dp).clip(CircleShape).background(Palette.ink.copy(alpha = 0.78f))
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}

/** What a topic kept for subscribers shows to everyone else, wherever it was opened from. */
@Composable
fun LockedTopicNotice() {
    Column(Modifier.fillMaxSize().background(Palette.cream).padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Lock, null, tint = Palette.brandBlue, modifier = Modifier.size(34.dp))
        }
        Text(tr("All ten, in your feed, your lists and your games."), style = serif(20, bold = false), color = Palette.muted,
            textAlign = TextAlign.Center)
        PrimaryButton("Unlock all of Bovary") { Nav.present(Sheet.Offer(source = "locked_topic")) }
    }
}

@Composable
fun TopicScreen(slug: String) {
    val topic = Topic.all.firstOrNull { it.slug == slug } ?: return
    if (topic.isLocked(Subscriptions.isPremium)) {
        // However the screen was reached, a topic kept for subscribers stays closed.
        ScreenFrame(topic.name) { LockedTopicNotice() }
        return
    }
    val words = topic.words
    ListScreen(topic.name, words.isEmpty(), "No words in this topic yet.") {
        // No button when there is nothing to ask.
        if (Game.canPlay(words)) {
            item {
                PrimaryButton(if (words.size == 1) tr("Practice this word") else tr("Practice these %@ words", "${words.size}")) {
                    Nav.push(Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
                }
            }
        }
        items(words.size, key = { words[it].text }) { WordRow(words[it]) }
    }
}

// Practice

@Composable
fun PracticeView() {
    val challenges = listOf(GameMode.SPRINT to "ch_sprint", GameMode.RUSH to "ch_rush", GameMode.PERFECTION to "ch_perfection")
    TabColumn {
        ScreenHeader("Practice")
        Row(Modifier.rise(0.04).fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Quick quiz"), style = serif(20), color = Palette.ink)
                Text(tr("Ten questions, a mix of all games"), style = sans(14), color = Palette.muted)
                Text(tr("Start"), style = sans(14, FontWeight.SemiBold), color = Color(0xFF0A4FDB), maxLines = 1,
                    modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp).clip(CircleShape).background(Palette.blueTint)
                        .pressable { Nav.push(Screen.Game(GameMode.SHUFFLE.id, GameMode.SHUFFLE.title)) }
                        .padding(horizontal = 16.dp, vertical = 12.dp))
            }
            FillImage("level", Modifier.size(92.dp).clip(RoundedCornerShape(12.dp)))
        }
        SectionTitle("For you", Modifier.rise(0.08))
        ImageRow("Your history", "history", Modifier.rise(0.08)) { Nav.push(Screen.History) }
        SectionTitle("Challenges", Modifier.rise(0.12))
        Row(Modifier.rise(0.12), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            challenges.forEach { (mode, image) ->
                Column(Modifier.weight(1f).card().pressable { Nav.push(Screen.Game(mode.id, mode.title)) }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FillImage(image, Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(10.dp)))
                    Text(tr(mode.title), style = serif(17), color = Palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.rise(0.16).fillMaxWidth().card().pressable { Nav.push(Screen.Game(GameMode.SHUFFLE.id, GameMode.SHUFFLE.title)) }
            .padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Try Game shuffle"), style = serif(20), color = Palette.ink)
                Text(tr(GameMode.SHUFFLE.rule), style = sans(14), color = Palette.muted)
            }
            Box(Modifier.size(44.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Shuffle, null, tint = Palette.brandBlue, modifier = Modifier.size(24.dp))
            }
        }
        SectionTitle("Categories", Modifier.rise(0.2))
        Column(Modifier.rise(0.2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Topic.all.take(4).forEach { topic ->
                val words = topic.words
                // A topic with no word in this language has nothing to play.
                if (Game.canPlay(words)) {
                    ImageRow(topic.name, topic.image, locked = topic.isLocked(Subscriptions.isPremium)) {
                        openTopic(topic, Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
                    }
                }
            }
        }
    }
}

@Composable
fun ImageRow(title: String, image: String, modifier: Modifier = Modifier, locked: Boolean = false, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().height(78.dp).card().pressable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(title), style = serif(20), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 10.dp))
        Box(Modifier.width(110.dp).fillMaxSize()) {
            FillImage(image, Modifier.fillMaxSize())
            if (locked) LockBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}

// Stats

@Composable
fun StatsView() {
    val state = UserStore.state
    val saved = state.collections.flatMap { it.words }.toSet().size
    val counters = listOf(
        Triple("${state.history.size}", "Read", Icons.AutoMirrored.Filled.FormatAlignLeft),
        Triple("${state.favorites.size}", "Favorited", Icons.Filled.Favorite),
        Triple("$saved", "Saved", Icons.Filled.Bookmark),
    )
    TabColumn {
        ScreenHeader("Word stats")
        Row(
            Modifier.rise(0.04).fillMaxWidth().heightIn(min = 76.dp).card()
                .pressable { Nav.push(Screen.Game(GameMode.SHUFFLE.id, GameMode.SHUFFLE.title)) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FillImage("level", Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("Take a test"), style = serif(20), color = Palette.ink)
                Text(tr(GameMode.SHUFFLE.rule), style = sans(14), color = Palette.muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
        }
        Row(Modifier.rise(0.08).fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FlameView(UserStore.streak, modifier = Modifier.size(72.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Your streak"), style = serif(20), color = Palette.ink)
                WeekRow(UserStore.week.map { WeekDay(it.first, it.second) }, Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.rise(0.12), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            counters.forEach { (value, label, icon) ->
                Column(Modifier.weight(1f).card().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(value, style = serif(24), color = Palette.ink, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
                    }
                    // Two lines for the long languages; every card keeps the same height.
                    Text(tr(label), style = sans(14), color = Palette.muted, maxLines = 2, minLines = 2)
                }
            }
        }
    }
}

