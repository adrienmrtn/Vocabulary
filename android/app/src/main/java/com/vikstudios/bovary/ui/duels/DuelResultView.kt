package com.vikstudios.bovary.ui.duels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelAdvice
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelResult
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.ui.SystemBarIcons
import com.vikstudios.bovary.ui.components.ConfettiOnce
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCountUp
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.DuelCrown
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTheme
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The end of a game (`DuelResultView.swift`). The right answers of both
 * players count up, slower and slower, then the outcome shows: the title, the
 * crown, the confetti of a victory. The trophies roll to their new total once
 * the server has answered, the league's gauge follows, and a new league is
 * announced when a threshold falls. "Review the questions" opens the game again.
 */
@Composable
fun DuelResultView(
    summary: DuelSummary,
    player: DuelPlayerIdentity,
    home: DuelHome?,
    result: DuelResult?,
    resultFailed: Boolean,
    onRetrySend: () -> Unit,
    onPlayAgain: () -> Unit,
    onDone: () -> Unit,
) {
    val won = result?.won ?: summary.won
    val opponent = summary.match.opponent
    // Kept through a rotation: the outcome is only told once.
    var revealed by rememberSaveable { mutableStateOf(false) }
    var shownMine by remember { mutableIntStateOf(if (revealed) summary.playerScore else 0) }
    var shownTheirs by remember { mutableIntStateOf(if (revealed) summary.opponentScore else 0) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var promoted by remember { mutableStateOf<DuelLeague?>(null) }
    val burst = remember { !revealed }

    LaunchedEffect(Unit) {
        if (revealed) return@LaunchedEffect
        if (!reducedMotion) {
            delay(550)
            val steps = max(summary.playerScore, summary.opponentScore)
            for (step in 1..steps) {
                val progress = step.toFloat() / steps
                shownMine = min(step, summary.playerScore)
                shownTheirs = min(step, summary.opponentScore)
                DuelHaptics.tick()
                // From 55 ms at first to 330 ms on the last points.
                delay(55 + (275 * progress * progress).toLong())
            }
            delay(250)
        }
        shownMine = summary.playerScore
        shownTheirs = summary.opponentScore
        revealed = true
        if (won) DuelHaptics.victory() else if (!summary.draw) DuelHaptics.defeat()
    }

    val appear by animateFloatAsState(if (revealed) 1f else 0f, spring(0.74f, 160f), label = "reveal")
    // Until the outcome shows, the rest can neither be tapped nor read.
    val hidden = if (revealed) Modifier else Modifier.clearAndSetSemantics {}
    val rising = Modifier.graphicsLayer {
        alpha = appear.coerceIn(0f, 1f)
        translationY = (1 - appear) * 40.dp.toPx()
    }.then(hidden)
    Box(Modifier.fillMaxSize().background(DS.canvas)) {
        val covered = promoted != null || showReview
        Column(Modifier.fillMaxSize().then(if (covered) Modifier.clearAndSetSemantics {} else Modifier)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
                Headline(summary, won, Modifier.graphicsLayer {
                    alpha = appear.coerceIn(0f, 1f)
                    // A victory comes from further away than a defeat or a draw.
                    val from = if (won) 0.55f else 0.9f
                    scaleX = from + (1 - from) * appear
                    scaleY = scaleX
                }.then(hidden))
                val decided = revealed && !summary.draw
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Face(player.avatarId, player.initial, "@${player.handle}", decided && won, decided && !won)
                        Text("$shownMine – $shownTheirs", style = slab(34).copy(fontFeatureSettings = "tnum"), color = DS.ink, maxLines = 1,
                            modifier = Modifier.semantics { contentDescription = "${summary.playerScore} – ${summary.opponentScore}" })
                        Face(opponent.avatarId, opponent.initial, "@${opponent.handle} ${opponent.flag}".trim(), decided && !won, decided && won)
                    }
                }
                Column(rising.dsCard(padding = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    when {
                        summary.friendly -> Note(Icons.Filled.Group, duelText("duel.friend.noTrophies"))
                        result != null -> Trophies(result, home, won, revealed) { promoted = it }
                        resultFailed -> SyncFailed(onRetrySend)
                        else -> CircularProgressIndicator(Modifier.padding(vertical = 28.dp).size(28.dp), DS.accent, 3.dp)
                    }
                }
                if (summary.review.isNotEmpty()) {
                    // Only once shown: the card records its own appearance.
                    if (revealed) DuelAdviceCard(remember(summary) { DuelAdvice(summary.review) }, "result", rising, limit = 3)
                    ReviewButton(rising, revealed) { showReview = true }
                }
            }
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
                DSPrimaryButton(duelText(if (summary.friendly) "duel.friend.rematch" else "duel.result.again"), icon = Icons.Filled.Bolt) {
                    DuelHaptics.countdown(final = false)
                    onPlayAgain()
                }
                DSSecondaryButton(duelText("duel.result.done"), onClick = onDone)
            }
        }
        if (won && revealed && burst) ConfettiOnce(colors = DuelTheme.confetti, count = 120, origin = Offset(0.5f, 0.22f))
        SystemBarIcons(darkContent = promoted == null, darkNavigation = promoted == null)
        AnimatedVisibility(promoted != null, enter = fadeIn(tween(450)), exit = fadeOut(tween(350))) {
            // Kept while it fades out.
            val league = remember { promoted }
            league?.let { DuelPromotionView(it) { promoted = null } }
        }
        AnimatedVisibility(showReview, enter = slideInVertically(tween(300)) { it } + fadeIn(), exit = slideOutVertically(tween(300)) { it } + fadeOut()) {
            DuelReviewView(summary.review, summary.match.questionCount, player, opponent) { showReview = false }
        }
    }
}

@Composable
private fun Headline(summary: DuelSummary, won: Boolean, modifier: Modifier) {
    val opponent = summary.match.opponent
    val title = duelText(when {
        summary.abandoned -> "duel.result.abandoned"
        summary.draw -> "duel.result.draw"
        won -> "duel.result.victory"
        else -> "duel.result.defeat"
    })
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally) {
        // Emma takes the news with the player.
        FitImage(if (won) "mascot_cheer" else if (summary.draw) "mascot_wave" else "mascot_think", Modifier.size(96.dp))
        Text(title, style = slab(34), color = DS.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        val detail = when {
            summary.forfeit -> duelText("duel.friend.left", opponent.handle)
            summary.tiebreak && !summary.abandoned -> duelText("duel.result.suddenDeath")
            else -> null
        }
        if (detail != null) {
            Text(detail, style = sans(15, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
        }
    }
}

/** A player: the winner wears the crown and a yellow ring, the loser turns grey. */
@Composable
private fun RowScope.Face(avatarId: String?, initial: String, name: String, crowned: Boolean, faded: Boolean) {
    val scale by animateFloatAsState(if (crowned) 1.06f else 1f, spring(0.6f, 200f), label = "winner")
    val colour by animateFloatAsState(if (faded) 0f else 1f, tween(400), label = "colour")
    Column(Modifier.weight(1f).padding(top = 20.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Box(Modifier.scale(scale), Alignment.TopCenter) {
            DuelAvatar(avatarId, initial, Modifier.saturation(colour).alpha(0.7f + 0.3f * colour), size = 76.dp,
                ring = if (crowned) DuelPalette.saffron else DS.hairline, ringWidth = if (crowned) 3.dp else 1.5.dp)
            if (crowned) DuelCrown(Modifier.offset(y = (-20).dp).dsPopIn().size(26.dp))
        }
        FitText(name, sans(13, FontWeight.Bold), DS.ink, minScale = 0.6f)
    }
}

/** From grey (0) to its own colours (1). */
private fun Modifier.saturation(amount: Float): Modifier = if (amount >= 1f) this else drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(amount) }) }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), paint)
        drawContent()
        canvas.restore()
    }
}

/** The trophies rolling to their new total, then the league's gauge; `onPromoted` when a threshold fell. */
@Composable
private fun Trophies(result: DuelResult, home: DuelHome?, won: Boolean, revealed: Boolean, onPromoted: (DuelLeague) -> Unit) {
    var told by rememberSaveable(result.matchId) { mutableStateOf(false) }
    var trophies by remember(result) { mutableIntStateOf(if (told) result.trophiesAfter else result.trophiesBefore) }
    var league by remember(result) { mutableStateOf(home?.leagueAt(if (told) result.leagueAfter else result.leagueBefore)) }
    var gauge by remember(result) {
        mutableFloatStateOf(home?.leagueProgress(if (told) result.trophiesAfter else result.trophiesBefore) ?: 0f)
    }
    var showDelta by remember(result) { mutableStateOf(told) }
    LaunchedEffect(result, revealed) {
        if (!revealed || told) return@LaunchedEffect
        delay(600)
        showDelta = true
        val steps = if (reducedMotion) 0 else min(abs(result.trophiesDelta), 28)
        for (step in 1..steps) {
            val progress = step.toFloat() / steps
            val eased = 1 - (1 - progress) * (1 - progress)
            trophies = result.trophiesBefore + (result.trophiesDelta * eased).roundToInt()
            DuelHaptics.tick()
            delay(26 + (46 * progress).toLong())
        }
        trophies = result.trophiesAfter
        told = true
        DuelHaptics.trophyLanded()
        gauge = if (result.promoted) 1f else home?.leagueProgress(result.trophiesAfter) ?: 0f
        val reached = home?.leagueAt(result.leagueAfter)
        if (!result.promoted || reached == null) return@LaunchedEffect
        delay(1_000)
        onPromoted(reached)
        DuelHaptics.promotion()
        // Under the announcement, the card moves on to the new league.
        league = reached
        gauge = home.leagueProgress(result.trophiesAfter)
    }

    val spoken = duelText("duel.trophies.count", result.trophiesAfter)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val cheer by animateFloatAsState(if (showDelta && won) 1f else 0f, spring(0.55f, 220f), label = "cheer")
        FitImage("obj_trophy", Modifier.size(56.dp).graphicsLayer {
            rotationZ = -4 * cheer
            scaleX = 1 + 0.06f * cheer
            scaleY = scaleX
        })
        Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(2.dp)) {
            Text(duelText("duel.trophies.title").capitals(), style = sans(12, FontWeight.Bold).tracked(0.8), color = DS.inkSecondary)
            Text(trophies.localized(), style = sans(26, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = DS.ink)
        }
        AnimatedVisibility(showDelta, enter = scaleIn(initialScale = 0.3f) + fadeIn()) {
            val delta = result.trophiesDelta
            DSCountUp(delta, Modifier.background(if (delta > 0) DS.successTint else if (delta < 0) DS.dangerTint else DS.accentTint,
                RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 5.dp), durationMs = 800, style = sans(15, FontWeight.Bold),
                color = if (delta > 0) DS.success else if (delta < 0) DS.danger else DS.inkTertiary,
                prefix = if (delta > 0) "+" else "", haptics = false)
        }
    }
    val next = home?.nextLeague(league)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(DuelFormat.leagueName(league), style = sans(13, FontWeight.Bold), color = DS.ink, modifier = Modifier.weight(1f))
            if (next != null) DuelTrophyCount(next.minTrophies, size = 13)
        }
        DuelProgressBar(gauge, tint = DuelPalette.saffron, track = DS.ink.copy(alpha = 0.12f), height = 8.dp)
        Text(if (next == null) duelText("duel.league.top")
            else duelText("duel.league.toNext", max(next.minTrophies - trophies, 0), DuelFormat.leagueName(next)),
            style = sans(13), color = DS.inkSecondary)
    }
}

@Composable
private fun Note(icon: ImageVector, text: String) {
    Icon(icon, null, tint = DS.accent, modifier = Modifier.size(52.dp).background(DS.accentTint, CircleShape).padding(13.dp))
    Text(text, style = sans(15, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
}

@Composable
private fun SyncFailed(onRetry: () -> Unit) {
    Icon(Icons.Filled.WifiOff, null, tint = DS.inkTertiary, modifier = Modifier.padding(top = 8.dp).size(28.dp))
    Text(duelText("duel.result.syncFailed"), style = sans(15, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
    Text(duelText("duel.match.retry"), style = sans(15, FontWeight.Bold), color = DS.accent, textAlign = TextAlign.Center,
        modifier = Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button) {
            DuelHaptics.tap()
            onRetry()
        }.heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 13.dp))
}

@Composable
private fun ReviewButton(modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(DS.radius)).clickable(enabled, role = Role.Button) {
        DuelHaptics.tap()
        onClick()
    }.dsCard(padding = 16.dp, lip = false), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.ListAlt, null, tint = DS.accent, modifier = Modifier.size(22.dp))
        Text(duelText("duel.review.open"), style = sans(15, FontWeight.Bold), color = DS.ink, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DS.inkTertiary, modifier = Modifier.size(20.dp))
    }
}
