package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.MedalBadge
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** Every medal, on its own page: a tap says how each one is won. */
@Composable
fun MedalsScreen() {
    var picked by remember { mutableStateOf<Rewards.Medal?>(null) }
    SimpleScreen("Medals") {
        Column(Modifier.fillMaxWidth().card().padding(16.dp), Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(tr("Medals"), style = serif(22), color = Palette.ink, modifier = Modifier.weight(1f))
                Text("${Rewards.earned.size}/${Rewards.medals.size}", style = sans(14, FontWeight.SemiBold), color = Palette.muted)
            }
            Rewards.medals.chunked(3).forEachIndexed { row, medals ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    medals.forEachIndexed { column, medal ->
                        MedalCell(medal, medal.id in Rewards.earned, Modifier.weight(1f).rise((row * 3 + column) * 0.03)) {
                            Haptics.tap()
                            picked = medal
                        }
                    }
                }
            }
        }
    }
    picked?.let { InfoDialog(it.title, it.detail) { picked = null } }
}

@Composable
private fun MedalCell(medal: Rewards.Medal, won: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.semantics(mergeDescendants = true) { role = Role.Button }.pressable(onClick = onClick).padding(vertical = 4.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        MedalBadge(medal, size = 64.dp, locked = !won)
        Text(tr(medal.title), style = sans(11, FontWeight.Medium), color = if (won) Palette.ink else Palette.muted,
            textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
