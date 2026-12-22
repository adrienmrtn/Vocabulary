package com.vikstudios.bovary.ui.profile

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Light
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked

// The pieces of the weekly league: its emblems, their ladder and the card of the statistics.

/** The colours of the readers who go up on Monday, and of those who go down. */
internal val climbs = Color(0xFF3C8D5A)
internal val falls = Color(0xFFF04E37)

/** The tiers' symbols, for the sizes too small for their drawings, in the order of `League.tiers`. */
private val symbols = listOf(Icons.Filled.Create, Icons.Filled.WaterDrop, Icons.Filled.Light, Icons.Filled.Spa,
    Icons.Filled.MilitaryTech, Icons.Filled.AccountBalance)

/**
 * A tier's emblem: its drawing where there is room, and in the small sizes of
 * the ladder its symbol, white, on a disc of the tier's colour.
 */
@Composable
internal fun TierEmblem(tier: Int, size: Dp, modifier: Modifier = Modifier) {
    val item = League.tiers[tier]
    if (size >= 56.dp) {
        FitImage(item.art, modifier.size(size))
        return
    }
    Box(modifier.size(size).background(item.color, CircleShape).padding(size * 0.08f)
        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(symbols[tier], null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

/** The six tiers as a rising staircase of emblems; the member's tier is lit. */
@Composable
internal fun TierLadder(current: Int, modifier: Modifier = Modifier, compact: Boolean = false) {
    val label = tr("Tier %@ of %@", "${current + 1}", "${League.tiers.size}")
    Row(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        Arrangement.spacedBy(if (compact) 6.dp else 8.dp), Alignment.Bottom) {
        League.tiers.forEachIndexed { index, tier ->
            val reached = index <= current
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                TierEmblem(index, if (compact) 26.dp else 40.dp, Modifier.graphicsLayer {
                    alpha = if (reached) 1f else 0.35f
                    scaleX = if (index == current) 1.2f else 1f
                    scaleY = scaleX
                })
                Box(Modifier.fillMaxWidth().height((if (compact) 6 + index * 3 else 10 + index * 6).dp).background(
                    if (index == current) Palette.brandBlue else if (reached) tier.color.copy(alpha = 0.55f) else Palette.line,
                    RoundedCornerShape(3.dp)))
            }
        }
    }
}

/** The league as it appears among the statistics: tier, rank, points, and the way in. */
@Composable
internal fun LeagueCard(modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { League.refresh() }
    val current = League.tier
    val tier = League.tiers[current]
    val standings = League.standings
    val rank = standings.indexOfFirst { it.isMe } + 1
    Column(modifier.fillMaxWidth().card(22.dp).semantics(mergeDescendants = true) { role = Role.Button }
        .pressable(haptic = true) { Nav.push(Screen.League) }.padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(tr("Tier %@ of %@", "${current + 1}", "${League.tiers.size}").capitals(), style = sans(12, FontWeight.Bold).tracked(1.4),
                    color = tier.color)
                FitText(tr(tier.name), serif(30), Palette.ink, minScale = 0.7f, textAlign = TextAlign.Start)
                Text(tr("%@ days left", "${League.daysLeft}"), style = sans(14), color = Palette.muted)
            }
            Floating { TierEmblem(current, 84.dp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LeagueFigure("#$rank", "your rank")
            LeagueFigure("${standings.getOrNull(rank - 1)?.points ?: 0}", "points")
            LeagueFigure("${League.tiers.size - current - 1}", "tiers to go")
        }
        TierLadder(current, compact = true)
    }
}

/** Rises and falls a little, without end; still under reduced motion. */
@Composable
private fun Floating(content: @Composable () -> Unit) {
    val lift = if (reducedMotion) null else rememberInfiniteTransition(label = "float")
        .animateFloat(-4f, 4f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "lift")
    Box(Modifier.graphicsLayer { translationY = (lift?.value ?: 0f) * density }) { content() }
}

@Composable
private fun RowScope.LeagueFigure(value: String, label: String) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(value, style = serif(24), color = Palette.ink, maxLines = 1)
        Text(tr(label), style = sans(13), color = Palette.muted, maxLines = 2)
    }
}
