package com.vikstudios.bovary.ui.feed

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Looks3
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.LooksTwo
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.WordDifficulty
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.ToolbarButton
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LinkRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans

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
            // How hard the words are: the level the test found, or the member's choice.
            Column(Modifier.rise(0.22), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardLabel("Difficulty of your words")
                (0..3).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { DifficultyChip(it, Modifier.weight(1f)) }
                    }
                }
            }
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

/** One level of difficulty, or "Automatic": the level found by the test. */
@Composable
private fun DifficultyChip(level: Int, modifier: Modifier) {
    val on = Settings.wordDifficulty.value == level
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().height(52.dp).semantics { selected = on }.clip(shape)
            .background(if (on) Palette.brandBlue else Color.White)
            .border(2.dp, if (on) Color.Transparent else Palette.line, shape)
            .pressable {
                Haptics.select()
                Settings.wordDifficulty.value = level
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(if (level == 0) Icons.Filled.AutoFixHigh else filterIcon(listOf("one", "two", "three")[level - 1]), null,
            tint = if (on) Color.White else Palette.brandBlue, modifier = Modifier.size(20.dp))
        FitText(if (level == 0) tr("Automatic") else tr(WordDifficulty.name(level)), sans(15, FontWeight.Bold),
            if (on) Color.White else Palette.ink, Modifier.weight(1f), minScale = 0.7f, textAlign = TextAlign.Start)
    }
}
