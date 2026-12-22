package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBackdrop
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked

/** What the league card shows while a victory plays out on it. */
internal data class HeroGain(
    val trophies: Int,
    val league: DuelLeague?,
    val progress: Float,
    val delta: Int,
    val chip: Boolean = false,
    val pulse: Boolean = false,
)

/** The veil that keeps a white text readable on a league's colour. */
internal fun leagueScrim(vararg opacities: Float): Brush =
    Brush.verticalGradient(opacities.map { Palette.ink.copy(alpha = it) })

/** "12 trophies to reach the Homer League", or that there is none above. */
internal fun towardsNext(next: DuelLeague?, trophies: Int): String =
    if (next == null) duelText("duel.league.top")
    else duelText("duel.league.toNext", maxOf(next.minTrophies - trophies, 0), DuelFormat.leagueName(next))

/** The league card: its colour and object, its name, the trophies and the gauge to the next one. */
@Composable
internal fun LeagueHero(home: DuelHome, gain: HeroGain?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val trophies = gain?.trophies ?: home.profile.trophies
    val league = if (gain != null) gain.league else home.currentLeague
    val next = home.nextLeague(league)
    val pulse by animateFloatAsState(if (gain?.pulse == true) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 195f), label = "pulse")
    val shape = RoundedCornerShape(DS.radius)
    Box(modifier.fillMaxWidth().graphicsLayer {
        if (!reducedMotion) {
            scaleX = 1f + 0.03f * pulse
            scaleY = scaleX
        }
    }.clip(shape).semantics(mergeDescendants = true) { role = Role.Button }.pressable(haptic = true, onClick = onClick)
        .heightIn(min = 210.dp)) {
        DuelLeagueBackdrop(league, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(leagueScrim(0.32f, 0.5f, 0.82f)))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 14.dp),
            Arrangement.spacedBy(6.dp)) {
            Text(duelText("duel.league.position", league?.position ?: 1).capitals(), style = sans(12, FontWeight.Bold).tracked(0.8),
                color = Color.White)
            FitText(DuelFormat.leagueName(league), sans(24, FontWeight.Bold), Color.White, minScale = 0.6f, textAlign = TextAlign.Start)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                DuelTrophyCount(trophies, size = 14, color = Color.White)
                AnimatedVisibility(gain?.chip == true, enter = scaleIn(spring(0.55f, 250f), 0.3f) + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Text("+${gain?.delta ?: 0}", style = sans(13, FontWeight.Bold), color = DuelPalette.night,
                        modifier = Modifier.background(DuelPalette.saffron, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp))
                }
                Spacer(Modifier.weight(1f))
                if (next != null) DuelTrophyCount(next.minTrophies, size = 13, color = Color.White)
            }
            // A new league starts from an empty gauge rather than sliding back.
            key(league?.position) { DuelProgressBar(gain?.progress ?: home.leagueProgress(trophies), height = 8.dp) }
            Text(towardsNext(next, trophies), style = sans(13, FontWeight.Medium), color = DuelPalette.onArtSecondary, maxLines = 2)
        }
        Row(Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.White.copy(alpha = 0.2f), CircleShape)
            .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(duelText("duel.league.all"), style = sans(12, FontWeight.Bold), color = Color.White)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Box(Modifier.matchParentSize().graphicsLayer { alpha = pulse.coerceIn(0f, 1f) }.border(3.dp, DuelPalette.saffron, shape))
    }
}
