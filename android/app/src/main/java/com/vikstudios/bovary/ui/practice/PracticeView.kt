package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.ImageRow
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.openTopic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

// Practice

@Composable
fun PracticeView() {
    val challenges = listOf(GameMode.SPRINT to "iso_sprint", GameMode.RUSH to "iso_rush", GameMode.PERFECTION to "iso_perfection")
    TabColumn {
        ScreenHeader("Practice")
        Row(Modifier.rise(0.04).fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Quick quiz"), style = serif(20), color = Palette.ink)
                Text(tr("Ten questions, a mix of all games"), style = sans(14), color = Palette.muted)
                Text(tr("Start"), style = sans(14, FontWeight.SemiBold), color = Palette.deepTeal, maxLines = 1,
                    modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp).clip(CircleShape).background(Palette.blueTint)
                        .pressable { Nav.push(Screen.Game(GameMode.SHUFFLE.id, GameMode.SHUFFLE.title)) }
                        .padding(horizontal = 16.dp, vertical = 12.dp))
            }
            FitImage("iso_level", Modifier.size(92.dp))
        }
        SectionTitle("For you", Modifier.rise(0.08))
        ImageRow("Your history", "iso_history", Modifier.rise(0.08)) { Nav.push(Screen.History) }
        SectionTitle("Challenges", Modifier.rise(0.12))
        Row(Modifier.rise(0.12), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            challenges.forEach { (mode, image) ->
                Column(Modifier.weight(1f).card().pressable { Nav.push(Screen.Game(mode.id, mode.title)) }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FitImage(image, Modifier.fillMaxWidth().height(76.dp))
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
            FitImage("iso_shuffle", Modifier.size(width = 84.dp, height = 64.dp))
        }
        SectionTitle("Categories", Modifier.rise(0.2))
        Column(Modifier.rise(0.2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Topic.all.take(4).forEach { topic ->
                val words = topic.words
                // A topic with no word in this language has nothing to play.
                if (GameMode.canPlay(words)) {
                    ImageRow(topic.name, topic.art, locked = topic.isLocked(Subscriptions.isPremium)) {
                        openTopic(topic, Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
                    }
                }
            }
        }
    }
}
