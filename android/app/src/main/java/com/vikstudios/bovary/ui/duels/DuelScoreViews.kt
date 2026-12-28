package com.vikstudios.bovary.ui.duels

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelTheme
import com.vikstudios.bovary.ui.duels.social.atHandle
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

/**
 * The two players, the dial between them, then the strips of the points of
 * each round. The member stays on the left in every language.
 */
@Composable
fun DuelScoreBlock(model: DuelGameModel, player: DuelPlayerIdentity, modifier: Modifier = Modifier, tight: Boolean = false) {
    val opponent = model.match.opponent
    val spoken = "${duelText("duel.you")} ${model.playerScore}, @${opponent.handle} ${model.opponentScore}"
    val answering = model.phase == DuelPhase.ANSWERING
    val point = model.lastPoint.takeIf { model.phase == DuelPhase.REVEAL }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }
            .background(DuelTheme.scoreBlock, RoundedCornerShape(20.dp)).padding(start = 14.dp, end = 14.dp, top = if (tight) 8.dp else 14.dp, bottom = if (tight) 8.dp else 12.dp),
            Arrangement.spacedBy(if (tight) 8.dp else 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ScoreSide(player.avatarId, player.initial, duelText("duel.you"), model.playerScore, DS.accent, isPlayer = true,
                    answered = model.playerLocked && answering, scored = point?.player)
                TimerRing(model)
                ScoreSide(opponent.avatarId, opponent.initial, atHandle(opponent.handle), model.opponentScore, DuelPalette.saffron,
                    isPlayer = false, answered = model.opponentAnswered && answering, scored = point?.opponent)
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(DuelTheme.scoreRule))
            ScoreBoard(model, opponent.handle)
        }
    }
}

/**
 * A side: the ringed avatar, the score in large and the name under it. The
 * score bounces as it climbs; the ring turns green or red while the answers show.
 */
@Composable
private fun RowScope.ScoreSide(avatarId: String?, initial: String, name: String, score: Int, tint: Color, isPlayer: Boolean,
                               answered: Boolean, scored: Boolean?) {
    val ring by animateColorAsState(if (scored == null) tint else if (scored) DuelTheme.stripRight else DuelTheme.stripWrong, label = "ring")
    val bump = remember { Animatable(1f) }
    var shown by remember { mutableIntStateOf(score) }
    LaunchedEffect(score) {
        val climbs = score > shown
        shown = score
        if (!climbs || reducedMotion) return@LaunchedEffect
        bump.snapTo(1.3f)
        bump.animateTo(1f, spring(0.5f, 260f))
    }
    val avatar = @Composable {
        Box {
            DuelAvatar(avatarId, initial, size = 48.dp, ring = ring, ringWidth = if (scored == null) 3.dp else 4.dp)
            androidx.compose.animation.AnimatedVisibility(answered, Modifier.align(if (isPlayer) Alignment.BottomEnd else Alignment.BottomStart)
                .offset(if (isPlayer) 4.dp else (-4).dp, 4.dp), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Box(Modifier.size(20.dp).background(DS.accent, CircleShape).border(2.dp, DuelTheme.scoreBlock, CircleShape), Alignment.Center) {
                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
    Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (isPlayer) avatar()
        Column(Modifier.weight(1f), horizontalAlignment = if (isPlayer) Alignment.Start else Alignment.End) {
            Text("$score", style = sans(34, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), maxLines = 1,
                color = if (isPlayer) DS.accent else DS.inkTertiary,
                modifier = Modifier.graphicsLayer {
                    scaleX = bump.value
                    scaleY = bump.value
                    transformOrigin = TransformOrigin(if (isPlayer) 0f else 1f, 1f)
                })
            FitText(name, sans(12, if (isPlayer) FontWeight.Bold else FontWeight.SemiBold), if (isPlayer) DS.ink else DS.inkSecondary,
                minScale = 0.7f, textAlign = if (isPlayer) TextAlign.Start else TextAlign.End)
        }
        if (!isPlayer) avatar()
    }
}

/** The dial between the players: the seconds left, red and beating at the last three. */
@Composable
private fun TimerRing(model: DuelGameModel) {
    var now by remember { mutableLongStateOf(model.now()) }
    val running = model.phase == DuelPhase.ANSWERING
    LaunchedEffect(running, model.index) { while (running) withFrameMillis { now = model.now() } }
    val fraction = model.remainingFraction(now)
    val remaining = fraction * model.question.timeLimitMs / 1000f
    val urgent = running && remaining <= 3f
    val tint = if (urgent) DuelTheme.stripWrong else DS.accent
    val wave = if (urgent && !reducedMotion) sin(remaining * PI).toFloat() else 0f
    Box(Modifier.size(58.dp).scale(1 + 0.09f * wave * wave), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = 5.dp.toPx()
            val inset = line / 2
            val arc = Size(size.width - line, size.height - line)
            drawCircle(DS.surface)
            drawCircle(DuelTheme.timerTrack, radius = arc.width / 2, style = Stroke(line))
            drawArc(tint, -90f, 360f * fraction, useCenter = false, topLeft = Offset(inset, inset), size = arc,
                style = Stroke(line, cap = StrokeCap.Round))
        }
        // Inside a dial of a fixed size, the figure keeps its own.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
            Text("${ceil(remaining).toInt()}", style = sans(22, FontWeight.Bold).copy(fontFeatureSettings = "tnum"),
                color = if (urgent) DuelTheme.stripWrong else DS.ink, maxLines = 1)
        }
    }
}

/** The strips of both players: a cell per question, five to a round. */
@Composable
private fun ScoreBoard(model: DuelGameModel, opponentHandle: String) {
    val round = if (model.index < model.questionCount) model.roundNumber else 0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.width(LABEL))
            model.match.rounds.indices.forEach { position ->
                Text(duelText("duel.round.short", position + 1), style = sans(10, FontWeight.Bold).tracked(0.6), maxLines = 1,
                    color = if (position + 1 == round) DS.accent else DS.inkTertiary, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f))
            }
        }
        Strip(duelText("duel.you"), strong = true, model.playerMarks, model.index)
        Strip(opponentHandle, strong = false, model.opponentMarks, model.index)
    }
}

@Composable
private fun Strip(label: String, strong: Boolean, marks: List<Boolean?>, current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = sans(11, if (strong) FontWeight.Bold else FontWeight.SemiBold), maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = if (strong) DS.ink else DS.inkSecondary, modifier = Modifier.width(LABEL))
        marks.withIndex().chunked(DuelMatch.QUESTIONS_PER_ROUND).forEach { round ->
            Row(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                round.forEach { (index, mark) ->
                    val color by animateColorAsState(when (mark) {
                        true -> DuelTheme.stripRight
                        false -> DuelTheme.stripWrong
                        null -> if (index == current) DS.accent.copy(alpha = 0.45f) else DuelTheme.stripIdle
                    }, label = "cell")
                    Spacer(Modifier.weight(1f).height(7.dp).background(color, RoundedCornerShape(3.dp)))
                }
            }
        }
    }
}

private val LABEL = 52.dp
