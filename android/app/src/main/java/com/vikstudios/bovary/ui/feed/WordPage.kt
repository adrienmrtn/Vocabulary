package com.vikstudios.bovary.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.ipaText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.FeedArt
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlin.math.min

/** A word that has no lesson: the drawing of its topic, its meaning, a sentence, and the way to its page. (`WordCard` on iOS.) */
@Composable
internal fun WordCard(word: Word, theme: AppTheme, hint: Boolean, allowed: () -> Boolean = { true }) {
    FeedCard(
        theme = theme,
        badge = if (Catalog.isWordOfTheDay(word.text)) FeedBadge(tr("Word of the day"), "obj_idea", Palette.sunYellow)
            else FeedBadge(tr("Word"), "obj_book"),
        title = word.text,
        titleSize = 38,
        titleLines = 1,
        cta = tr("Discover its story"),
        cover = FeedArt.art(word),
        hint = hint,
        liked = UserStore.isFavorite(word.text),
        like = { Haptics.tap(); UserStore.toggleFavorite(word.text) },
        saved = UserStore.isSaved(word.text),
        save = { Nav.present(Sheet.SaveToCollection(word.text)) },
        shareText = "${word.text}: ${word.definition}\n\n$invitation",
        onShare = {
            Analytics.track("word_shared", mapOf("lemma" to word.text, "source" to "feed"))
            Rewards.noteShare()
        },
        open = {
            if (allowed()) {
                Nav.present(Sheet.WordDetail(word))
                Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to "feed"))
            }
        },
    ) {
        val listen = tr("Listen to %@", word.text)
        val quiet = theme.text.copy(alpha = 0.65f)
        Row(Modifier.semantics { contentDescription = listen; role = Role.Button }.clip(CircleShape).pressable(haptic = true) {
            Speaker.say(word.text)
            Analytics.track("pronunciation_played", mapOf("lemma" to word.text, "source" to "feed"))
        }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (word.pronunciation.isEmpty()) tr("Listen") else ipaText(word.pronunciation),
                style = sans(16, FontWeight.Medium), color = quiet, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = quiet, modifier = Modifier.size(18.dp))
        }
        FeedMeaning(word.definition, theme)
        // The word at work, in a sentence: how it is used.
        if (word.example.isNotEmpty()) {
            Text(Quotes.wrap(word.example), style = sans(16).copy(lineHeight = 22.sp).readingItalic(),
                color = theme.text.copy(alpha = 0.75f))
        }
    }
}

/** The filter has no word to show: say so, and offer the way back. */
@Composable
internal fun EmptyFeed(theme: AppTheme) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        FitImage("mascot_think", Modifier.height(170.dp))
        Text(tr("Nothing here yet"), style = serif(30), color = theme.text, textAlign = TextAlign.Center)
        Text(tr("No word matches this filter for now."), style = serif(19, bold = false),
            color = theme.text.copy(alpha = 0.75f), textAlign = TextAlign.Center)
        Text(tr("All words"), style = sans(16, FontWeight.SemiBold), color = theme.ground,
            modifier = Modifier.padding(top = 10.dp).heightIn(min = 50.dp).clip(CircleShape).background(theme.text)
                .pressable { Haptics.tap(); Settings.feedFilter.value = FeedFilter.everything.id }
                .padding(horizontal = 24.dp, vertical = 14.dp))
    }
}
