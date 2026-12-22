package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.MedalBadge
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** The Profile tab: who the member is, what they won and read, their lists, their figures and the app's look. */
@Composable
fun ProfileView() {
    val state = UserStore.state
    TabColumn {
        ScreenHeader("Profile") {
            val label = tr("Settings")
            Box(Modifier.size(48.dp).semantics { contentDescription = label; role = Role.Button }.clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape).pressable { Nav.push(Screen.Settings) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, null, tint = Palette.ink, modifier = Modifier.size(22.dp))
            }
        }
        ProfileHeaderCard(Modifier.rise(0.02))
        // Without Premium: what is missing, and the way in.
        if (!Subscriptions.isPremium) PremiumUpsellCard(Modifier.rise(0.04))
        MedalsStrip(Modifier.rise(0.05))

        SectionTitle("Your Vocabulary", Modifier.rise(0.08))
        TestMeBanner(state.history.size, Modifier.rise(0.1)) { Nav.push(Screen.HistoryTest) }
        Column(Modifier.rise(0.12).fillMaxWidth().card()) {
            ProfileRow("iso_history", "History", value = state.history.size) { Nav.push(Screen.History) }
            RowLine()
            ProfileRow("iso_favorites", "Favorites", value = state.favorites.size) { Nav.push(Screen.Favorites) }
            RowLine()
            ProfileRow("iso_words", "Your words", value = state.customWords.size) { Nav.push(Screen.OwnWords) }
            RowLine()
            ProfileRow("iso_collections", "Collections", value = state.collections.size) { Nav.push(Screen.Collections) }
        }

        // The figures and the app's look, each behind a single row.
        SectionTitle("More", Modifier.rise(0.14))
        Column(Modifier.rise(0.16).fillMaxWidth().card()) {
            ProfileRow("bonus_trophy", "Statistics", detail = "XP, lessons, time spent and your week") { Nav.push(Screen.Statistics) }
            RowLine()
            ProfileRow("iso_themes", "Customize the app", detail = "Themes, reminders, voices, icon") { Nav.push(Screen.Customize) }
        }
    }
}

@Composable
private fun RowLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.line))

/** A row of Profile: a drawing, a title (and a line under it), how many it holds, a chevron. */
@Composable
private fun ProfileRow(image: String, title: String, detail: String? = null, value: Int? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { role = Role.Button }.pressable(onClick = onClick)
        .heightIn(min = 64.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        FitImage(image, Modifier.size(48.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(tr(title), style = sans(16, FontWeight.SemiBold), color = Palette.ink, maxLines = 2)
            if (detail != null) Text(tr(detail), style = sans(13), color = Palette.muted, maxLines = 2)
        }
        if (value != null) Text("$value", style = sans(17, FontWeight.Bold), color = Palette.brandBlue)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(22.dp))
    }
}

/** The medals in one row: the ones won first, then a few still to win. */
@Composable
private fun MedalsStrip(modifier: Modifier = Modifier) {
    val shown = Rewards.medals.sortedByDescending { it.id in Rewards.earned }.take(5)
    Column(modifier.fillMaxWidth().card().semantics(mergeDescendants = true) { role = Role.Button }
        .pressable { Nav.push(Screen.Medals) }.padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Medals"), style = serif(22), color = Palette.ink)
            Text("${Rewards.earned.size}/${Rewards.medals.size}", style = sans(14, FontWeight.SemiBold), color = Palette.muted)
            Text(tr("See all"), style = sans(14, FontWeight.SemiBold), color = Palette.brandBlue, textAlign = TextAlign.End,
                modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
        }
        Row {
            shown.forEach { medal ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { MedalBadge(medal, size = 50.dp, locked = medal.id !in Rewards.earned) }
            }
        }
    }
}

/** "Test me": the words already read come back one by one, a tap shows the meaning. */
@Composable
private fun TestMeBanner(count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(blueGround)
        .semantics(mergeDescendants = true) { role = Role.Button }.pressable(onClick = onClick).padding(16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        FitImage("obj_lorgnette", Modifier.size(54.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Text(tr("Test me"), style = sans(19, FontWeight.Bold), color = Color.White)
            Text(if (count == 0) tr("Read a few words first, then test yourself here.") else tr("%@ words to test yourself on", "$count"),
                style = sans(14), color = Color.White.copy(alpha = 0.85f))
        }
        Box(Modifier.size(32.dp).background(Color.White.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
