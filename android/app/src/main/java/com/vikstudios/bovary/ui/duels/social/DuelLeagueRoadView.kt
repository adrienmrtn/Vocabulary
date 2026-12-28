package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBadge
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private val gap = 12.dp

/** The time a marker waits before it fills: the leagues below first, the member's own last. */
private fun fillDelay(distance: Int): Long = 200L + (4 - distance.coerceIn(0, 4)) * 110L

/**
 * The thirty leagues, the highest on top. Those reached are in colour, the
 * member's own is larger with its gauge, the next ones are grey with a lock. The page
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
    val scroll = rememberScrollState()
    // Opens with the member's league in the middle, once its place is known.
    var mine by remember { mutableIntStateOf(-1) }
    var centred by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (centred) return@LaunchedEffect
        val middle = snapshotFlow { mine }.first { it >= 0 }
        scroll.scrollTo(middle - scroll.viewportSize / 2)
        centred = true
    }
    var arrived by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        if (arrived) return@LaunchedEffect
        delay(fillDelay(0) + 250)
        arrived = true
        Haptics.tap()
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).wideMargins().padding(horizontal = 24.dp).padding(top = gap, bottom = 28.dp),
        Arrangement.spacedBy(gap)) {
        leagues.forEach { league ->
            val place = if (league.position != current) Modifier
                else Modifier.onPlaced { mine = (it.positionInParent().y + it.size.height / 2f).toInt() }
            LeagueRow(league, home, current, arrived, place)
        }
    }
}

@Composable
private fun LeagueRow(league: DuelLeague, home: DuelHome, current: Int, arrived: Boolean, modifier: Modifier) {
    val distance = current - league.position
    val reached = distance >= 0
    Box(modifier.fillMaxWidth().dsStagger(min(abs(distance), 5), step = 0.05f, base = 0.02f, lift = 10.dp)) {
        // As tall as the card, whatever the length of its name.
        Box(Modifier.matchParentSize()) { Marker(reached, distance) }
        LeagueCard(league, home, reached, distance == 0, arrived, Modifier.padding(start = 18.dp))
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

/** A league: its object, its name and its trophies; the member's own is larger, with the gauge to the next one. */
@Composable
private fun LeagueCard(league: DuelLeague, home: DuelHome, reached: Boolean, mine: Boolean, arrived: Boolean, modifier: Modifier) {
    val ink = if (reached) DS.ink else DS.inkSecondary
    Column(modifier.clip(RoundedCornerShape(DS.radius)).semantics(mergeDescendants = true) { role = Role.Button }
        .pressable(haptic = true) { Nav.present(Sheet.DuelLeaguePreview(league, reached)) }.dsCard(padding = 14.dp, mine = mine),
        Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            DuelLeagueBadge(league.position, size = if (mine) 76.dp else 58.dp, locked = !reached)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                if (mine) TagPill(duelText("duel.league.here"), size = 12)
                FitText(DuelFormat.leagueName(league), slab(if (mine) 22 else 18), ink, minScale = 0.5f, maxLines = 2,
                    textAlign = TextAlign.Start)
                // The member's own trophies, not the league's threshold (0 for the first one).
                DuelTrophyCount(if (mine) home.profile.trophies else league.minTrophies, size = 14, color = ink)
            }
            Box(Modifier.sizeIn(minWidth = 28.dp, minHeight = 28.dp).background(Palette.mist, CircleShape).padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center) {
                Text(league.position.localized(), style = sans(13, FontWeight.Bold), color = DS.inkSecondary, maxLines = 1)
            }
        }
        if (mine) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                DuelProgressBar(if (arrived) home.leagueProgress(home.profile.trophies) else 0f, Modifier.weight(1f))
                home.nextLeague(league)?.let { DuelTrophyCount(it.minTrophies, size = 13, color = DS.inkSecondary) }
            }
        }
    }
}
