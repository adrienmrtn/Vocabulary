package com.vikstudios.bovary.ui.components

import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import java.time.Duration
import java.time.Instant

// Word lists

/** One catalogue word in a list: tap for the detail sheet, bookmark to collect, heart to favourite. */
@Composable
fun WordRow(
    word: Word,
    modifier: Modifier = Modifier,
    caption: String? = null,
    /** In a topic: a green tick on the words already met. */
    showsRead: Boolean = false,
    /** What a long press does, for a row with a menu. */
    onLongClick: (() -> Unit)? = null,
) {
    val saved = UserStore.isSaved(word.text)
    val liked = UserStore.isFavorite(word.text)
    Row(modifier.fillMaxWidth().card().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.weight(1f).combinedClickable(onLongClick = onLongClick) {
            Haptics.tap()
            Nav.present(Sheet.WordDetail(word))
            Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to Analytics.currentScreen))
        },
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(word.text, style = serif(22), color = Palette.ink, modifier = Modifier.weight(1f, fill = false))
                if (showsRead && (UserStore.state.history.any { it.lemma == word.text } || word.text in LessonProgress.read)) {
                    ReadTick()
                }
            }
            Text(word.definition, style = sans(15), color = Palette.ink)
            if (caption != null) Text(tr(caption), style = sans(13), color = Palette.muted)
        }
        RowIcon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, saved, "Add to a collection") {
            Haptics.tap()
            Nav.present(Sheet.SaveToCollection(word.text))
        }
        RowIcon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, liked,
            if (liked) "Remove from favorites" else "Add to favorites") {
            Haptics.tap()
            UserStore.toggleFavorite(word.text)
        }
    }
}

private val readGreen = Color(0xFF1F9D5C)

/** The green tick of what was already read: "Read". */
@Composable
fun ReadTick(modifier: Modifier = Modifier) {
    Row(modifier.background(readGreen.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Filled.CheckCircle, null, tint = readGreen, modifier = Modifier.size(15.dp))
        Text(tr("Read"), style = sans(12, FontWeight.Bold), color = readGreen, maxLines = 1)
    }
}

@Composable
private fun RowIcon(icon: ImageVector, on: Boolean, label: String, onClick: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Palette.brandBlue else Palette.ink, modifier = Modifier.size(22.dp))
    }
}

/** The frame shared by the list screens: cream ground, title, an empty message. */
@Composable
fun ListScreen(
    title: String,
    isEmpty: Boolean,
    emptyMessage: String,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    ScreenFrame(title, actions = actions) { ListBody(title, isEmpty, emptyMessage, content) }
}

/** What a list screen shows under its title. */
@Composable
fun ListBody(title: String, isEmpty: Boolean, emptyMessage: String, content: LazyListScope.() -> Unit) {
    LaunchedEffect(Unit) {
        Haptics.page()
        Analytics.screen("list: $title", mapOf("empty" to isEmpty))
    }
    if (isEmpty) {
        Text(tr(emptyMessage), style = serif(20, bold = false), color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 120.dp))
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** "3 hours ago", in the app's language. */
fun relative(stamp: String, now: Instant = Instant.now()): String? {
    val date = runCatching { Instant.parse(stamp) }.getOrNull() ?: return null
    val seconds = Duration.between(date, now).seconds.coerceAtLeast(0)
    val formatter = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(Translations.language.locale))
    val (amount, unit) = when {
        seconds < 60 -> seconds to RelativeDateTimeFormatter.RelativeUnit.SECONDS
        seconds < 3600 -> seconds / 60 to RelativeDateTimeFormatter.RelativeUnit.MINUTES
        seconds < 86_400 -> seconds / 3600 to RelativeDateTimeFormatter.RelativeUnit.HOURS
        seconds < 7 * 86_400 -> seconds / 86_400 to RelativeDateTimeFormatter.RelativeUnit.DAYS
        seconds < 30 * 86_400 -> seconds / (7 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.WEEKS
        seconds < 365 * 86_400 -> seconds / (30 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.MONTHS
        else -> seconds / (365 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.YEARS
    }
    return formatter.format(amount.toDouble(), RelativeDateTimeFormatter.Direction.LAST, unit)
}

@Composable
fun AddButton(label: String, onClick: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.clip(androidx.compose.foundation.shape.CircleShape)
        .pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Add, null, tint = Palette.brandBlue, modifier = Modifier.size(26.dp))
    }
}
