package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

@Composable
fun ProfileView() {
    val tiles = listOf(
        Triple("Reminders", "iso_reminders", Screen.Reminders),
        Triple("Voices", "iso_voices", Screen.Voices),
        Triple("Themes", "iso_themes", Screen.Themes),
    )
    val shortcuts = listOf(
        Triple("Favorites", "iso_favorites", Screen.Favorites),
        Triple("Your words", "iso_words", Screen.OwnWords),
        Triple("Collections", "iso_collections", Screen.Collections),
        Triple("History", "iso_history", Screen.History),
    )
    TabColumn {
        ScreenHeader("Profile") {
            val label = tr("Settings")
            Box(Modifier.size(48.dp).semantics { contentDescription = label }.clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape).pressable { Nav.push(Screen.Settings) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, null, tint = Palette.ink, modifier = Modifier.size(22.dp))
            }
        }
        SectionTitle("Customize the app", Modifier.rise(0.04))
        Column(Modifier.rise(0.08), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // A tile alone on its row takes the whole row, rather than leaving a hole.
                    pair.forEach { (title, image, screen) ->
                        Column(Modifier.weight(1f).card().pressable { Nav.push(screen) }) {
                            FitImage(image, Modifier.fillMaxWidth().padding(top = 10.dp).height(104.dp))
                            Text(tr(title), style = serif(18), color = Palette.ink, maxLines = 2,
                                minLines = if (pair.size == 1) 1 else 2,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
        SectionTitle("Your Vocabulary", Modifier.rise(0.12))
        Column(Modifier.rise(0.16), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shortcuts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (title, image, screen) ->
                        Row(Modifier.weight(1f).height(64.dp).card().pressable { Nav.push(screen) }
                            .padding(start = 8.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FitImage(image, Modifier.size(48.dp))
                            Text(tr(title), style = sans(16, FontWeight.Medium), color = Palette.ink, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
