package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.BovaryLines
import com.vikstudios.bovary.ui.components.BovaryNote
import com.vikstudios.bovary.ui.components.FeedArt
import com.vikstudios.bovary.ui.components.FeedArtTile
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min
import kotlinx.coroutines.flow.first

/**
 * A word of the feed that has no lesson: Bovary's line now and then, a
 * drawing of what the word is about, the word, how it sounds, its meaning, a
 * sentence that uses it, and four plain icons at the foot of the page.
 * `first` is the page the feed opens on: Bovary greets there.
 */
@Composable
internal fun WordPage(word: Word, theme: AppTheme, first: Boolean, hint: Boolean) {
    val context = LocalContext.current
    val liked = UserStore.isFavorite(word.text)
    val saved = UserStore.isSaved(word.text)
    val plain = Settings.theme.value == 0
    val ofTheDay = Catalog.isWordOfTheDay(word.text)
    val note = if (first) BovaryLines.greeting(UserStore.state.displayName) else BovaryLines.nudge(word.text)
    FitColumn(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
        FeedSpacer(feedTopRoom() + if (note == null) 12.dp else 4.dp)
        if (note != null) BovaryNote(note, Modifier.padding(bottom = 16.dp), pose = if (first) "wave" else "peek", dark = !plain)
        // A drawing above the word, from what it is about, and the badge of the day's word.
        FeedArtTile(if (ofTheDay) "obj_idea" else FeedArt.art(word), Modifier.padding(bottom = 14.dp), size = 104.dp,
            tint = if (!plain) theme.text.copy(alpha = 0.1f)
            else if (ofTheDay) Palette.sunYellow.copy(alpha = 0.25f) else FeedArt.tint(word))
        if (ofTheDay) {
            Text(trCapitals("Word of the day"), style = sans(12, FontWeight.Bold).tracked(0.8), color = Palette.ink, maxLines = 1,
                modifier = Modifier.padding(bottom = 10.dp).background(Palette.sunYellow, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp))
        }
        FitText(word.text, slab(38), theme.text, Modifier.fillMaxWidth().semantics { heading() })
        ListenPill(word, "feed", Modifier.padding(top = 12.dp), ink = if (plain) Palette.deepTeal else theme.text,
            ground = if (plain) Palette.mint else theme.text.copy(alpha = 0.14f))
        Text(word.definition, style = sans(19).copy(lineHeight = 26.sp),
            color = if (plain) Palette.muted else theme.text.copy(alpha = 0.85f), textAlign = TextAlign.Center,
            maxLines = 5, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 18.dp))
        // The word at work, in a sentence: how it is used.
        if (word.example.isNotEmpty()) {
            Text(Quotes.wrap(word.example), style = sans(16).copy(lineHeight = 22.sp).readingItalic(),
                color = if (plain) Palette.muted else theme.text.copy(alpha = 0.7f), textAlign = TextAlign.Center, maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth()
                    .background(if (plain) Palette.blueTint.copy(alpha = 0.6f) else theme.text.copy(alpha = 0.08f),
                        RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp))
        }
        FeedSpacer(20.dp)
        // Four plain icons: the word's story, share, favorite, save.
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            PageAction(Icons.Outlined.Info, "Discover its story", theme.text) {
                Nav.present(Sheet.WordDetail(word))
                Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to "feed"))
            }
            PageAction(Icons.Outlined.Share, "Share", theme.text) {
                Analytics.track("word_shared", mapOf("lemma" to word.text, "source" to "feed"))
                Rewards.noteShare()
                context.shareText("${word.text}: ${word.definition}\n\n$invitation")
            }
            PageAction(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite",
                if (liked) Palette.accentPink else theme.text, on = liked) {
                UserStore.toggleFavorite(word.text)
            }
            PageAction(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Add to a collection", theme.text,
                on = saved) {
                Nav.present(Sheet.SaveToCollection(word.text))
            }
        }
        ScrollHint(hint, Modifier.padding(top = 8.dp))
        // The tab bar sits below.
        Spacer(Modifier.height(feedBottomRoom()))
    }
}

/** How a word sounds, on a pill that says it aloud. */
@Composable
internal fun ListenPill(word: Word, source: String?, modifier: Modifier = Modifier, ink: Color = Palette.deepTeal,
                        ground: Color = Palette.mint) {
    val listen = tr("Listen to %@", word.text)
    Row(
        modifier.heightIn(min = 36.dp).semantics { contentDescription = listen; role = Role.Button }.clip(CircleShape)
            .background(ground)
            .pressable {
                Haptics.tap()
                Speaker.say(word.text)
                if (source != null) Analytics.track("pronunciation_played", mapOf("lemma" to word.text, "source" to source))
            }.padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(if (word.pronunciation.isEmpty()) tr("Listen") else ipaText(word.pronunciation), style = sans(16), color = ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = ink, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun PageAction(icon: ImageVector, label: String, tint: Color, on: Boolean = false, onClick: () -> Unit) {
    val text = tr(label)
    // The icon bounces when it fills.
    val bounce = remember { Animatable(1f) }
    var last by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !last) {
            bounce.animateTo(1.25f, tween(120))
            bounce.animateTo(1f, spring(dampingRatio = 0.4f))
        }
        last = on
    }
    Box(Modifier.size(48.dp).semantics { contentDescription = text; selected = on; role = Role.Button }.clip(CircleShape)
        .pressable { Haptics.tap(); onClick() },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp).graphicsLayer {
            scaleX = bounce.value
            scaleY = bounce.value
        })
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
