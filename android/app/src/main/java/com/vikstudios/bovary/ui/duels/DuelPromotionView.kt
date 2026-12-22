package com.vikstudios.bovary.ui.duels

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.ConfettiOnce
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBackdrop
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelTheme
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked

/** Grows over the status and navigation bars, whose place a full-screen page leaves free. */
@Composable
private fun Modifier.underSystemBars(): Modifier {
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    val bottom = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight + top + bottom))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, -top) }
    }
}

/** A new league: its ground over the page, its name settling, confetti. */
@Composable
fun DuelPromotionView(league: DuelLeague, onContinue: () -> Unit) {
    BackHandler(onBack = onContinue)
    val shown = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(1_300, easing = FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) {}) {
        Box(Modifier.underSystemBars().fillMaxSize().clipToBounds()) {
            DuelLeagueBackdrop(league, Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.25f - 0.25f * shown.value
                scaleY = scaleX
            })
        }
        Box(Modifier.underSystemBars().fillMaxSize().background(Brush.verticalGradient(
            listOf(Color.Transparent, DuelTheme.scrim.copy(alpha = 0.35f), DuelTheme.scrim.copy(alpha = 0.92f)))))
        ConfettiOnce(colors = DuelPalette.confetti, count = 160, origin = Offset(0.5f, 0.45f))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 28.dp)
            .graphicsLayer { alpha = shown.value }, Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(14.dp),
                Alignment.CenterHorizontally) {
                Text(duelText("duel.promotion.title").capitals(), style = sans(13, FontWeight.Bold).tracked(1.6),
                    color = DuelPalette.saffron, textAlign = TextAlign.Center)
                FitText(DuelFormat.leagueName(league), sans(40, FontWeight.Bold), Color.White, Modifier.graphicsLayer {
                    scaleX = 0.5f + 0.5f * shown.value
                    scaleY = scaleX
                }, minScale = 0.6f, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(duelText("duel.league.position", league.position), style = sans(15, FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.85f))
                    Text("·", style = sans(15), color = Color.White.copy(alpha = 0.5f))
                    DuelTrophyCount(league.minTrophies, size = 15, color = Color.White)
                }
            }
            DSPrimaryButton(duelText("duel.promotion.continue"), Modifier.padding(top = 4.dp)) {
                DuelHaptics.tap()
                onContinue()
            }
        }
    }
}
