package com.vikstudios.bovary.ui.explore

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.LockBadge
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.openTopic
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import java.text.Normalizer

// Topics

/** Folds case and accents, so a search finds "Émotions" with "emo". */
private fun folded(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Translations.language.locale)

@Composable
fun TopicsView() {
    var query by remember { mutableStateOf("") }
    val shortcuts = listOf(
        Triple("Favorites", "iso_favorites", Screen.Favorites),
        Triple("Collections", "iso_collections", Screen.Collections),
        Triple("Your own words", "iso_words", Screen.OwnWords),
        Triple("History", "iso_history", Screen.History),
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
                    pair.forEach { (title, image, screen) ->
                        Row(
                            Modifier.weight(1f).height(64.dp).card().pressable { Nav.push(screen) }.padding(start = 8.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FitImage(image, Modifier.size(46.dp))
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


@Composable
fun TopicTile(topic: Topic, modifier: Modifier = Modifier) {
    Column(modifier.card().pressable { openTopic(topic, Screen.TopicWords(topic.slug)) }) {
        Box(Modifier.fillMaxWidth().height(124.dp)) {
            FitImage(topic.art, Modifier.fillMaxSize().padding(top = 10.dp, start = 12.dp, end = 12.dp))
            if (topic.isLocked(Subscriptions.isPremium)) LockBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        // Two lines kept for every name, so the tiles line up.
        Text(tr(topic.name), style = serif(18), color = Palette.ink, maxLines = 2, minLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
    }
}

