package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBackdrop
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueWords
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.LightBarIcons
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/** A league full screen: the sky and its object, its name and its threshold; for the member's own, their trophies and gauge. */
@Composable
fun DuelLeaguePreview(league: DuelLeague, reached: Boolean, onClose: () -> Unit) {
    var revealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { revealed = true }
    val shown by animateFloatAsState(if (revealed) 1f else 0f, tween(700, easing = FastOutSlowInEasing), label = "reveal")
    val home = DuelService.home?.takeIf { it.currentLeague?.position == league.position }
    LightBarIcons(navigation = true)
    Box(Modifier.fillMaxSize()) {
        DuelLeagueBackdrop(league, Modifier.graphicsLayer {
            scaleX = 1.12f - 0.12f * shown
            scaleY = scaleX
        })
        RoundIconButton(Icons.Filled.Close, duelText("common.close"), Modifier.align(Alignment.TopEnd).padding(16.dp), onClose)
        DuelLeagueWords(Modifier.graphicsLayer { alpha = shown }) {
            Text(duelText("duel.league.position", league.position).capitals(), style = sans(12, FontWeight.Bold).tracked(0.8),
                color = DuelPalette.saffron, textAlign = TextAlign.Center)
            FitText(DuelFormat.leagueName(league), slab(36), Color.White, Modifier.semantics { heading() },
                minScale = 0.6f, maxLines = 2)
            if (home != null) {
                val trophies = home.profile.trophies
                Caption("duel.league.yourTrophies")
                DuelTrophyCount(trophies, size = 26, color = Color.White)
                DuelProgressBar(if (revealed) home.leagueProgress(trophies) else 0f, track = Color.White.copy(alpha = 0.25f))
                Text(towardsNext(home.nextLeague(league), trophies), style = sans(13, FontWeight.Medium),
                    color = DuelPalette.onArtSecondary, textAlign = TextAlign.Center)
            } else {
                Caption("duel.league.required")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DuelTrophyCount(league.minTrophies, size = 18, color = Color.White)
                    if (!reached) Icon(Icons.Filled.Lock, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** What the number of trophies below counts. */
@Composable
private fun Caption(key: String) =
    Text(duelText(key), style = sans(13, FontWeight.Medium), color = DuelPalette.onArtSecondary, textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp))
