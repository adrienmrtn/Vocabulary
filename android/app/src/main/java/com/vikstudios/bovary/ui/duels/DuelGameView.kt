package com.vikstudios.bovary.ui.duels

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelTheme
import com.vikstudios.bovary.ui.duels.kit.DuelWaitingDots
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.duels.kit.dsShake
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min

/**
 * The play screen: the round and the question's number, the score block (both
 * players, the dial between them, the strips of points), the question with its
 * answers as cards, and the line that says who scored. The game itself runs in
 * the session, not here.
 */
@Composable
fun DuelGameView(model: DuelGameModel, player: DuelPlayerIdentity, onAbandon: () -> Unit) {
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    BackHandler { confirmQuit = true }
    val covered = model.phase == DuelPhase.ROUND_INTRO || model.phase == DuelPhase.SUDDEN_DEATH_INTRO
    BoxWithConstraints(Modifier.fillMaxSize().background(DS.canvas)) {
        // On a short screen everything tightens, so the four answers fit
        // without a scroll while the clock runs.
        val tight = maxHeight < 700.dp
        // Under an announcement, the question is neither read nor tapped.
        Column(Modifier.fillMaxSize().wideMargins().then(if (covered) Modifier.clearAndSetSemantics {} else Modifier)) {
            TopBar(model) { confirmQuit = true }
            DuelScoreBlock(model, player, Modifier.padding(horizontal = 24.dp).padding(top = if (tight) 6.dp else 14.dp), tight)
            QuestionArea(model, tight, Modifier.weight(1f))
            VerdictBanner(model, Modifier.padding(start = 24.dp, end = 24.dp, top = if (tight) 2.dp else 6.dp, bottom = if (tight) 4.dp else 10.dp))
        }
        Overlay(model.phase == DuelPhase.ROUND_INTRO) {
            // Kept while it fades out, once the round has begun.
            model.roundIntro?.let { DuelRoundIntroView(model, it, model.match.opponent.handle) { confirmQuit = true } }
        }
        Overlay(model.phase == DuelPhase.SUDDEN_DEATH_INTRO) {
            Box(Modifier.fillMaxSize().background(DS.canvas).verticalScroll(rememberScrollState()).padding(32.dp), Alignment.Center) {
                DuelAnnouncement(duelText("duel.suddenDeath.title"),
                    duelText("duel.suddenDeath.body", model.playerScore, model.opponentScore))
            }
        }
    }
    // The game may end on its own while the question is asked.
    if (confirmQuit && model.phase != DuelPhase.FINISHED) QuitDialog({ confirmQuit = false }, onAbandon)
}

@Composable
private fun Overlay(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.96f), exit = fadeOut(tween(250))) {
        // Catches the taps, so they do not reach the answers under it.
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) {}) { content() }
    }
}

@Composable
private fun QuitDialog(onStay: () -> Unit, onQuit: () -> Unit) {
    AlertDialog(onDismissRequest = onStay, containerColor = DS.surface,
        title = { Text(duelText("duel.quit.title"), style = sans(18, FontWeight.SemiBold), color = DS.ink) },
        text = { Text(duelText("duel.quit.body"), style = sans(15), color = DS.ink) },
        confirmButton = {
            TextButton(onQuit) { Text(duelText("duel.quit.confirm"), style = sans(15, FontWeight.SemiBold), color = DS.danger) }
        },
        dismissButton = {
            TextButton(onStay) { Text(duelText("duel.quit.stay"), style = sans(15, FontWeight.SemiBold), color = DS.accent) }
        })
}

/** The button to leave and, in the middle, "ROUND 2 OF 4" above "Question 7 / 20". */
@Composable
private fun TopBar(model: DuelGameModel, onQuit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        RoundIconButton(Icons.Filled.Close, duelText("duel.quit.title"), onClick = onQuit)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text((if (model.isSuddenDeath) duelText("duel.suddenDeath.title")
                else duelText("duel.round.of", model.roundNumber, model.match.rounds.size)).capitals(),
                style = sans(11, FontWeight.Bold).tracked(1), color = DS.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!model.isSuddenDeath) {
                // The total, from the slash on, is quieter.
                val full = duelText("duel.game.counter", min(model.index + 1, model.questionCount), model.questionCount)
                val slash = full.indexOf('/').let { if (it < 0) full.length else it }
                Text(buildAnnotatedString {
                    append(full.take(slash))
                    withStyle(SpanStyle(color = DS.inkTertiary, fontWeight = FontWeight.Medium)) { append(full.drop(slash)) }
                }, style = sans(15, FontWeight.Bold), color = DS.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.size(48.dp))
    }
}

/** The question and its answers; the next one pushes it aside, in the direction of the language. */
@Composable
private fun QuestionArea(model: DuelGameModel, tight: Boolean, modifier: Modifier) {
    AnimatedContent(DuelQuestionState.of(model), modifier.fillMaxWidth(), contentKey = { it.index }, transitionSpec = {
        if (reducedMotion) fadeIn() togetherWith fadeOut()
        else (slideIntoContainer(SlideDirection.Start, tween(350)) + fadeIn(tween(350))) togetherWith
            (slideOutOfContainer(SlideDirection.Start, tween(350)) + fadeOut(tween(250)))
    }, label = "question") { state ->
        val question = state.question
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = if (tight) 10.dp else 20.dp, bottom = if (tight) 4.dp else 12.dp),
            Arrangement.spacedBy(if (tight) 8.dp else 12.dp), Alignment.CenterHorizontally) {
            QuestionEyebrow(state)
            if (question.kind == DuelQuestionKind.PORTRAIT) {
                DuelQuestionPicture(question.imageUrl, Modifier.widthIn(max = 280.dp).height(if (tight) 160.dp else 230.dp))
            }
            if (question.instruction.isNotEmpty()) {
                Text(question.instruction, style = sans(15, FontWeight.SemiBold), color = DS.inkSecondary, textAlign = TextAlign.Center)
            }
            val shown = question.shownQuestion
            if (shown.isNotEmpty()) {
                val small = question.kind == DuelQuestionKind.PORTRAIT || shown.length > 90
                Text(shown, style = slab(if (small) 22 else 28), color = DS.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
            }
            question.detail?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = sans(16, FontWeight.SemiBold), color = DS.accent, textAlign = TextAlign.Center,
                    modifier = Modifier.background(DS.accentTint, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp))
            }
            if (!tight) Spacer(Modifier.height(4.dp))
            // A question on its way out no longer takes an answer.
            val live = state.index == model.index
            if (question.kind == DuelQuestionKind.SLIDER) {
                DuelSliderAnswer(state, { if (live) model.setSlider(it) }, { if (live) model.nudgeSlider(it) }, { if (live) model.lockSlider() })
            } else {
                DuelChoiceAnswers(state, tight) { if (live) model.choose(it) }
            }
        }
    }
}

/** Above the question: the subject of the round picked, or "Final sprint". */
@Composable
private fun QuestionEyebrow(state: DuelQuestionState) {
    if (state.subject == null && !state.sprint) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        val subject = state.subject?.let(DuelSubject::of)
        if (subject != null) {
            FitImage(subject.art, Modifier.size(22.dp))
        } else {
            Icon(Icons.Filled.Bolt, null, tint = DS.accent, modifier = Modifier.size(16.dp))
        }
        Text((subject?.name ?: duelText("duel.round.sprint.title")).capitals(), style = sans(12, FontWeight.Bold).tracked(0.8),
            color = DS.accent)
    }
}

/** Under the answers: who has answered, then who scored and where the score stands. */
@Composable
private fun VerdictBanner(model: DuelGameModel, modifier: Modifier) {
    val text = statusText(model)
    val point = model.lastPoint.takeIf { model.phase == DuelPhase.REVEAL && !model.opponentForfeited }
    val color = if (point == null) DS.inkSecondary else if (point.player) DS.success else DS.danger
    val fill by animateColorAsState(if (point == null) DuelTheme.scoreBlock else if (point.player) DS.successTint else DS.dangerTint,
        label = "verdict")
    // Without a card of the member's to shake (time up, slider), the line itself does.
    var shake by remember { mutableIntStateOf(0) }
    LaunchedEffect(point) {
        if (point != null && !point.player && (model.question.kind == DuelQuestionKind.SLIDER || model.selectedChoice == null)) shake++
    }
    Row(modifier.fillMaxWidth().alpha(if (text.isEmpty()) 0f else 1f).dsShake(shake)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        .background(fill, RoundedCornerShape(DS.radius)).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(text, style = sans(16, FontWeight.Bold), color = color, maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        if (point != null && !model.isSuddenDeath) {
            Text(standing(model, point.player), style = sans(13, FontWeight.Bold), color = color, textAlign = TextAlign.End, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        } else if (model.phase == DuelPhase.ANSWERING && !model.opponentLeft && model.playerLocked && !model.opponentAnswered) {
            DuelWaitingDots(color = DS.inkSecondary)
        }
    }
}

private fun statusText(model: DuelGameModel): String {
    val handle = model.match.opponent.handle
    // The opponent has just disconnected: the victory follows.
    if (model.opponentForfeited) return duelText("duel.friend.left", handle)
    if (model.phase == DuelPhase.ANSWERING) {
        return when {
            model.opponentLeft -> duelText("duel.friend.left", handle)
            model.playerLocked && !model.opponentAnswered -> duelText("duel.game.waiting", handle)
            model.opponentAnswered && !model.playerLocked -> duelText("duel.game.theyAnswered", handle)
            else -> ""
        }
    }
    val point = model.lastPoint.takeIf { model.phase == DuelPhase.REVEAL } ?: return ""
    return when {
        model.question.kind == DuelQuestionKind.SLIDER ->
            if (point.player && point.opponent) duelText("duel.game.sliderTie")
            else if (point.player) duelText("duel.game.sliderYou") else duelText("duel.game.sliderThem", handle)
        point.player -> duelText("duel.game.correct")
        else -> duelText(if (model.selectedChoice == null) "duel.game.timeUp" else "duel.game.wrong")
    }
}

/** "+1 point · you lead 4 to 3". */
private fun standing(model: DuelGameModel, scored: Boolean): String {
    val mine = model.playerScore
    val theirs = model.opponentScore
    val score = when {
        mine > theirs -> duelText("duel.verdict.leading", mine, theirs)
        theirs > mine -> duelText("duel.verdict.trailing", model.match.opponent.handle, theirs, mine)
        else -> duelText("duel.verdict.tied", mine)
    }
    return if (scored) duelText("duel.verdict.point") + " · " + score else score
}
