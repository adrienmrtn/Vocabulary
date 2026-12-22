package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBackdrop
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.delay

private val gap = 12.dp
private val rowHeight = 110.dp
private val currentHeight = 200.dp

/** The time a marker waits before it fills: the leagues below first, the member's own last. */
private fun fillDelay(distance: Int): Long = 200L + (4 - distance.coerceIn(0, 4)) * 110L

/**
 * The thirty leagues, the highest on top. Those reached are in colour, the
 * member's own is larger with its gauge, the next ones are grey. The page
 * opens on the member's league while the road fills up to it; a tap shows a
 * league full screen.
 */
@Composable
fun DuelLeagueRoadView() {
    val home = DuelService.home
    LaunchedEffect(Unit) { if (home == null) DuelService.refreshHome() }
    ScreenFrame(duelText("duel.league.road"), actions = {
        if (home != null) DuelTrophyCount(home.profile.trophies, Modifier.padding(end = 12.dp))
    }) {
        if (home == null) CircularProgressIndicator(Modifier.align(Alignment.Center), color = DS.accent) else Road(home)
    }
}

@Composable
private fun Road(home: DuelHome) {
    val current = home.currentLeague?.position ?: 1
    val leagues = remember(home) { home.leagues.sortedByDescending { it.position } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // Opens with the member's league in the middle.
        val scroll = rememberScrollState(with(density) {
            val above = leagues.indexOfFirst { it.position == current }.coerceAtLeast(0)
            ((rowHeight + gap) * above + gap + currentHeight / 2 - maxHeight / 2).roundToPx().coerceAtLeast(0)
        })
        var arrived by remember { mutableStateOf(reducedMotion) }
        LaunchedEffect(Unit) {
            if (arrived) return@LaunchedEffect
            delay(fillDelay(0) + 250)
            arrived = true
            Haptics.tap()
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 24.dp).padding(top = gap, bottom = 28.dp),
            Arrangement.spacedBy(gap)) {
            leagues.forEach { LeagueRow(it, home, current, arrived) }
        }
    }
}

@Composable
private fun LeagueRow(league: DuelLeague, home: DuelHome, current: Int, arrived: Boolean) {
    val distance = current - league.position
    val reached = distance >= 0
    Row(Modifier.fillMaxWidth().height(if (distance == 0) currentHeight else rowHeight)
        .dsStagger(min(abs(distance), 5), step = 0.05f, base = 0.02f, lift = 10.dp)) {
        Marker(reached, distance)
        Spacer(Modifier.width(12.dp))
        LeagueCard(league, home, reached, distance == 0, arrived)
    }
}

/** The road beside the card: grey, then saffron from the bottom once the league is reached. */
@Composable
private fun Marker(reached: Boolean, distance: Int) {
    val filled = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        delay(fillDelay(distance))
        filled.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 130f))
    }
    Box(Modifier.width(6.dp).fillMaxHeight().clip(CircleShape).background(DS.ink.copy(alpha = 0.14f))) {
        if (reached) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleY = filled.value.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }.background(DuelPalette.saffron, CircleShape))
        }
    }
}

private val greyPaint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

/** A league not reached yet has no colour. */
private fun Modifier.greyed(): Modifier = drawWithContent {
    drawIntoCanvas { canvas ->
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size), greyPaint)
        drawContent()
        canvas.restore()
    }
}

@Composable
private fun LeagueCard(league: DuelLeague, home: DuelHome, reached: Boolean, mine: Boolean, arrived: Boolean) {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(DS.radius)).semantics(mergeDescendants = true) { role = Role.Button }
        .pressable(haptic = true) { Nav.present(Sheet.DuelLeaguePreview(league, reached)) }) {
        DuelLeagueBackdrop(league, Modifier.fillMaxSize().then(if (reached) Modifier else Modifier.greyed()), thumb = true)
        Box(Modifier.fillMaxSize().background(if (reached) leagueScrim(0.18f, 0.74f) else leagueScrim(0.55f, 0.55f)))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 14.dp)
            .padding(bottom = if (mine) 14.dp else 12.dp), Arrangement.spacedBy(if (mine) 6.dp else 2.dp)) {
            FitText(DuelFormat.leagueName(league), sans(if (mine) 22 else 18, FontWeight.Bold), Color.White, minScale = 0.6f,
                textAlign = TextAlign.Start)
            if (mine) {
                // The member's own trophies, not the league's threshold (0 for the first one).
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    DuelTrophyCount(home.profile.trophies, size = 13, color = Color.White)
                    home.nextLeague(league)?.let { DuelTrophyCount(it.minTrophies, size = 13, color = Color.White) }
                }
                DuelProgressBar(if (arrived) home.leagueProgress(home.profile.trophies) else 0f, height = 8.dp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    DuelTrophyCount(league.minTrophies, size = 13, color = Color.White)
                    if (!reached) Icon(Icons.Filled.Lock, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
                }
            }
        }
        if (mine) {
            Text(duelText("duel.league.here").capitals(), style = sans(12, FontWeight.Bold).tracked(0.6), color = DuelPalette.night,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 60.dp).background(DuelPalette.saffron, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Box(Modifier.align(Alignment.TopEnd).padding(10.dp).sizeIn(minWidth = 28.dp, minHeight = 28.dp)
            .background(Color.White.copy(alpha = 0.25f), CircleShape).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text(league.position.localized(), style = sans(13, FontWeight.Bold), color = Color.White)
        }
    }
}
