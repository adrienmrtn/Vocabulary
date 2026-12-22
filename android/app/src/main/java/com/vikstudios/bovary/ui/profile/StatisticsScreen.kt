package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.WeekDay
import com.vikstudios.bovary.ui.components.WeekRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

// Stats

@Composable
fun StatisticsScreen() {
    val state = UserStore.state
    val saved = state.collections.flatMap { it.words }.toSet().size
    val counters = listOf(
        Triple("${state.history.size}", "Read", "iso_literature"),
        Triple("${state.favorites.size}", "Favorited", "iso_favorites"),
        Triple("$saved", "Saved", "iso_collections"),
    )
    TabColumn {
        ScreenHeader("Word stats", eyebrow = null)
        Row(
            Modifier.rise(0.04).fillMaxWidth().heightIn(min = 76.dp).card()
                .pressable { Nav.push(Screen.Game(GameMode.SHUFFLE.id, GameMode.SHUFFLE.title)) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FitImage("iso_perfection", Modifier.size(56.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("Take a test"), style = serif(20), color = Palette.ink)
                Text(tr(GameMode.SHUFFLE.rule), style = sans(14), color = Palette.muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
        }
        Row(Modifier.rise(0.08).fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FitImage("iso_flame", Modifier.size(72.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Your streak"), style = serif(20), color = Palette.ink)
                WeekRow(UserStore.week.map { WeekDay(it.first, it.second) }, Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.rise(0.12), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            counters.forEach { (value, label, art) ->
                Column(Modifier.weight(1f).card().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(value, style = serif(24), color = Palette.ink, maxLines = 1, modifier = Modifier.weight(1f))
                        FitImage(art, Modifier.size(34.dp))
                    }
                    // Two lines for the long languages; every card keeps the same height.
                    Text(tr(label), style = sans(14), color = Palette.muted, maxLines = 2, minLines = 2)
                }
            }
        }
    }
}
