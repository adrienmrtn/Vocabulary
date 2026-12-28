package com.vikstudios.bovary.ui.duels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.DuelBotAnswer
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelOpponent
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCheckBadge
import com.vikstudios.bovary.ui.duels.kit.DSOptionState
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.dsOptionCard
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.duels.kit.dsShake
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.duels.social.atHandle
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

/**
 * A question as it stands on screen. Taken from the game at each change, so
 * that a question on its way out keeps its last look while the next one comes.
 */
data class DuelQuestionState(
    val index: Int,
    /** The subject of the round, when it was picked. */
    val subject: String?,
    val sprint: Boolean,
    val question: DuelQuestion,
    val opponent: DuelOpponent,
    val revealed: Boolean,
    val locked: Boolean,
    val choice: Int?,
    val slider: Double,
    val opponentAnswer: DuelBotAnswer,
) {
    fun option(index: Int): DSOptionState = when {
        revealed && index == question.correctIndex -> DSOptionState.CORRECT
        // The opponent's wrong choice also reads in red, under their avatar.
        revealed && (index == choice || index == opponentAnswer.choice) -> DSOptionState.WRONG
        locked && !revealed && index == choice -> DSOptionState.SELECTED
        locked || revealed -> DSOptionState.DIMMED
        else -> DSOptionState.IDLE
    }

    companion object {
        fun of(model: DuelGameModel) = DuelQuestionState(model.index, model.currentSubject, model.isSprint, model.question,
            model.match.opponent, model.phase == DuelPhase.REVEAL, model.playerLocked, model.selectedChoice, model.sliderValue, model.opponentAnswer)
    }
}

/** The answers to pick from: a column, a grid of two under a picture, two large tiles for true or false. */
@Composable
fun DuelChoiceAnswers(state: DuelQuestionState, tight: Boolean = false, onChoose: (Int) -> Unit) {
    val options = state.question.shownOptions
    val twoColumns = state.question.kind != DuelQuestionKind.MCQ
    val trueFalse = state.question.kind == DuelQuestionKind.TRUE_FALSE
    val option: @Composable (Int, Modifier) -> Unit = { index, modifier ->
        val mistaken = state.revealed && state.choice == index && index != state.question.correctIndex
        OptionButton(state, index, options[index], twoColumns,
            icon = if (!trueFalse) null else if (index == 0) Icons.Filled.Check else Icons.Filled.Close,
            modifier.dsShake(if (mistaken) 1 else 0).dsStagger(index, step = 0.05f, base = 0.06f, lift = 10.dp)
                .heightIn(min = if (trueFalse) { if (tight) 64.dp else 84.dp } else if (twoColumns) { if (tight) 50.dp else 60.dp } else if (tight) 48.dp else 56.dp)) { onChoose(index) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 10.dp)) {
        if (!twoColumns) {
            options.indices.forEach { option(it, Modifier.fillMaxWidth()) }
        } else {
            options.indices.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(if (trueFalse) 12.dp else 10.dp)) {
                    pair.forEach { option(it, Modifier.weight(1f).fillMaxHeight()) }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * An answer as a card: white at rest, blue once picked, green with its check
 * when right, red when wrong. Once revealed, "You" marks the member's choice
 * and the opponent's avatar theirs.
 */
@Composable
private fun OptionButton(state: DuelQuestionState, index: Int, text: String, compact: Boolean, icon: ImageVector?,
                         modifier: Modifier, onClick: () -> Unit) {
    val card = state.option(index)
    val mine = state.choice == index
    val theirs = state.revealed && state.opponentAnswer.choice == index
    val ink = when (card) {
        DSOptionState.CORRECT -> DS.success
        DSOptionState.DIMMED -> DS.inkTertiary
        else -> DS.ink
    }
    val weight = when (card) {
        DSOptionState.IDLE, DSOptionState.WRONG -> FontWeight.SemiBold
        DSOptionState.DIMMED -> FontWeight.Medium
        else -> FontWeight.Bold
    }
    val tag = if (card == DSOptionState.CORRECT) DS.success else if (card == DSOptionState.WRONG) DS.danger else DS.inkSecondary
    val outcome = listOfNotNull(
        duelText("duel.game.correct").takeIf { card == DSOptionState.CORRECT },
        duelText("duel.you").takeIf { mine && state.revealed },
        atHandle(state.opponent.handle).takeIf { theirs },
    ).joinToString(", ")
    Row(modifier.dsOptionCard(card).clip(RoundedCornerShape(DS.radius))
        .clickable(enabled = card == DSOptionState.IDLE, role = Role.Button, onClick = onClick)
        .semantics { if (outcome.isNotEmpty()) stateDescription = outcome }
        .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp))
        Text(text, style = sans(16, weight), color = ink, maxLines = if (compact) 5 else 6, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        // The marks repeat what TalkBack already says of the answer's state.
        if (theirs) {
            Row(Modifier.dsPopIn().clearAndSetSemantics {}, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                if (!compact && !mine) {
                    Text(atHandle(state.opponent.handle), style = sans(12, FontWeight.Bold), color = tag, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 90.dp))
                }
                DuelAvatar(state.opponent.avatarId, state.opponent.initial, size = 26.dp, ring = DuelPalette.saffron, ringWidth = 2.dp)
            }
        }
        if (card == DSOptionState.CORRECT || (card == DSOptionState.WRONG && mine)) {
            Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                if (mine && !compact) Text(duelText("duel.you"), style = sans(12, FontWeight.Bold), color = tag, maxLines = 1)
                if (card == DSOptionState.CORRECT) DSCheckBadge() else DuelCross(Modifier.dsPopIn())
            }
        }
    }
}

/** The white cross of a wrong answer, on red. */
@Composable
fun DuelCross(modifier: Modifier = Modifier) {
    Box(modifier.size(26.dp).background(DS.danger, CircleShape), Alignment.Center) {
        Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

/**
 * A value to estimate: the closest scores. The member slides, or adjusts by
 * one step with − and +, then locks in. Once revealed, the right value and the
 * opponent's land on the track.
 */
@Composable
fun DuelSliderAnswer(state: DuelQuestionState, onSlide: (Double) -> Unit, onNudge: (Int) -> Unit, onLock: () -> Unit) {
    val question = state.question
    val lower = question.sliderMin ?: 0.0
    val upper = question.sliderMax ?: 100.0
    val still = state.locked || state.revealed
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
        FitText(DuelFormat.sliderValue(state.slider, question.unit), sans(44, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), DS.accent)
        // A scale of numbers reads from left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StepButton(Icons.Filled.Remove, "−", !still) { onNudge(-1) }
                Track(state, lower, upper, still, onSlide, Modifier.weight(1f))
                StepButton(Icons.Filled.Add, "+", !still) { onNudge(1) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 56.dp), Arrangement.SpaceBetween) {
                listOf(lower, upper).forEach {
                    Text(DuelFormat.sliderValue(it, question.unit), style = sans(12, FontWeight.SemiBold), color = DS.inkTertiary)
                }
            }
        }
        if (state.revealed) {
            Column(Modifier.dsStagger(0).padding(vertical = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                question.correctValue?.let {
                    Text(duelText("duel.game.sliderAnswer", DuelFormat.sliderValue(it, question.unit)), style = slab(17),
                        color = DS.success, textAlign = TextAlign.Center)
                }
                state.opponentAnswer.value?.let {
                    Text(duelText("duel.game.sliderTheirs", state.opponent.handle, DuelFormat.sliderValue(it, question.unit)),
                        style = sans(15, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
                }
            }
        } else {
            DSPrimaryButton(duelText(if (state.locked) "duel.game.locked" else "duel.game.lock"),
                fill = if (state.locked) DS.accentTint else DS.accent, edge = if (state.locked) DS.hairline else Palette.blueDark,
                foreground = if (state.locked) DS.inkSecondary else Color.White, enabled = !state.locked, onClick = onLock)
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).alpha(if (enabled) 1f else 0.4f).semantics { contentDescription = label }.clip(CircleShape)
        .background(DS.surface).border(1.5.dp, DS.hairline, CircleShape).clickable(enabled, role = Role.Button, onClick = onClick),
        Alignment.Center) {
        Icon(icon, null, tint = DS.ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Track(state: DuelQuestionState, lower: Double, upper: Double, still: Boolean, onSlide: (Double) -> Unit, modifier: Modifier) {
    val slide by rememberUpdatedState(onSlide)
    val span = (upper - lower).takeIf { it > 0 } ?: 1.0
    fun fraction(value: Double) = ((value - lower) / span).coerceIn(0.0, 1.0).toFloat()
    val described = DuelFormat.sliderValue(state.slider, state.question.unit)
    BoxWithConstraints(modifier.height(96.dp)
        .semantics {
            stateDescription = described
            progressBarRangeInfo = ProgressBarRangeInfo(state.slider.toFloat(), lower.toFloat()..maxOf(upper, lower).toFloat())
            if (!still) setProgress { slide(it.toDouble()); true }
        }
        .pointerInput(lower, upper) {
            val thumb = 34.dp.toPx()
            fun set(x: Float) = slide(lower + ((x - thumb / 2) / (size.width - thumb).coerceAtLeast(1f)).coerceIn(0f, 1f) * (upper - lower))
            awaitEachGesture {
                val down = awaitFirstDown()
                set(down.position.x)
                horizontalDrag(down.id) { change ->
                    set(change.position.x)
                    change.consume()
                }
            }
        }, Alignment.CenterStart) {
        val usable = maxWidth - 34.dp
        val at = usable * fraction(state.slider)
        Box(Modifier.fillMaxWidth().height(12.dp).background(DS.accentTint, CircleShape))
        Box(Modifier.width(17.dp + at).height(12.dp).background(DS.accent, CircleShape))
        if (state.revealed) {
            state.question.correctValue?.let {
                DSCheckBadge(Modifier.offset(usable * fraction(it) + 4.dp, (-32).dp))
            }
            state.opponentAnswer.value?.let {
                DuelAvatar(state.opponent.avatarId, state.opponent.initial, Modifier.offset(usable * fraction(it) + 4.dp, 32.dp).dsPopIn(),
                    size = 26.dp, ring = DuelPalette.saffron, ringWidth = 2.dp)
            }
        }
        Box(Modifier.offset(x = at).size(34.dp).background(if (state.locked) DS.accent else DS.surface, CircleShape)
            .border(3.dp, DS.accent, CircleShape))
    }
}
