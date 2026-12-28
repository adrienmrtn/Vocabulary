package com.vikstudios.bovary.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** The whole league: tiers, countdown and the table, with the zones that climb and those that fall. */
@Composable
fun LeagueView() {
    val shown = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        League.refresh()
        Analytics.track("league_opened", mapOf("tier" to League.tier, "rank" to League.myRank))
        shown.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 110f))
    }
    val current = League.tier
    ScreenFrame("League") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 30.dp),
            Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TierEmblem(current, 120.dp, Modifier.graphicsLayer {
                    scaleX = 0.6f + 0.4f * shown.value
                    scaleY = scaleX
                    rotationZ = -8f * (1f - shown.value)
                })
                Text(tr(League.tiers[current].name), style = serif(36), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HourglassBottom, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                    Text(tr("Ends in %@ days", "${League.daysLeft}"), style = sans(15, FontWeight.Medium), color = Palette.muted)
                }
                TierLadder(current, Modifier.padding(top = 6.dp))
            }
            Row(Modifier.clip(CircleShape).semantics { role = Role.Button }.pressable(haptic = true) { Nav.present(Sheet.LeagueRules) }
                .heightIn(min = 48.dp).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
                Text(tr("How to climb"), style = sans(15, FontWeight.SemiBold), color = Palette.brandBlue)
            }
            Standings(League.standings, current)
        }
    }
}

@Composable
private fun Standings(readers: List<League.Reader>, tier: Int) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.5.dp, Palette.line, shape)) {
        readers.forEachIndexed { index, reader ->
            if (index == League.MOVERS && tier < League.tiers.size - 1) ZoneLine("Promotion zone", climbs, Icons.Filled.ArrowUpward)
            if (index == League.SIZE - League.MOVERS && tier > 0) ZoneLine("Demotion zone", falls, Icons.Filled.ArrowDownward)
            ReaderRow(reader, index + 1, Modifier.rise(index * 0.03))
        }
    }
}

@Composable
private fun ZoneLine(title: String, color: Color, icon: ImageVector) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(color.copy(alpha = 0.5f)))
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(tr(title), style = sans(12, FontWeight.Bold), color = color)
        Box(Modifier.weight(1f).height(1.dp).background(color.copy(alpha = 0.5f)))
    }
}

private val rankMedals = listOf("reward_gold", "reward_silver", "reward_bronze")
private val hues = listOf(0xFF4FA3D9, 0xFFF04E37, 0xFF2BB3A3, 0xFFF5A623, 0xFF7B3F98, 0xFF3C8D5A).map { Color(it) }

@Composable
private fun ReaderRow(reader: League.Reader, rank: Int, modifier: Modifier = Modifier) {
    val streak = tr("Streak flame, day %@", "${reader.streak}")
    Row(modifier.fillMaxWidth().background(if (reader.isMe) Palette.blueTint else Color.Transparent)
        .semantics(mergeDescendants = true) {}.heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.widthIn(min = 28.dp), contentAlignment = Alignment.Center) {
            // Gold, silver and bronze medals for the first three.
            val medal = rankMedals.getOrNull(rank - 1)
            if (medal != null) FitImage(medal, Modifier.width(26.dp).height(30.dp).semantics { contentDescription = "$rank" })
            else Text("$rank", style = sans(15, FontWeight.SemiBold), color = Palette.muted)
        }
        Box(Modifier.size(40.dp).background(if (reader.isMe) Palette.brandBlue else hues[reader.hue % hues.size], CircleShape)
            .border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Text(reader.name.take(1).capitals(), style = serif(18), color = Color.White, modifier = Modifier.clearAndSetSemantics {})
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(reader.name, style = sans(16, if (reader.isMe) FontWeight.Bold else FontWeight.Medium), color = Palette.ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Row(Modifier.clearAndSetSemantics { contentDescription = streak }, Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, null, tint = Palette.coral, modifier = Modifier.size(14.dp))
                Text("${reader.streak}", style = sans(12, FontWeight.SemiBold), color = Palette.muted)
            }
        }
        Text("${reader.points}", style = serif(20), color = Palette.ink)
        Text(tr("pts"), style = sans(12), color = Palette.muted)
    }
}
