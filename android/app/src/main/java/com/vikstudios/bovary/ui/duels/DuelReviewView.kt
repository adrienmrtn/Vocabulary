package com.vikstudios.bovary.ui.duels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelAdvice
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelOpponent
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.DuelRecentMatch
import com.vikstudios.bovary.data.duels.DuelReviewEntry
import com.vikstudios.bovary.data.duels.DuelReviewStore
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.components.widePadding
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.duels.social.atHandle
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/** A past duel opened from the history: what to study first, then its questions. */
@Composable
fun DuelHistoryReview(match: DuelRecentMatch, onClose: () -> Unit) {
    val entries = remember(match.matchId) { DuelReviewStore.entries(match.matchId) }
    val home = DuelService.home
    DuelReviewView(entries, 4 * DuelMatch.QUESTIONS_PER_ROUND,
        DuelPlayerIdentity(home?.handle.orEmpty(), Avatars.mine, home?.profile?.trophies ?: 0), match.opponent, showsAdvice = true,
        onClose = onClose)
}

/**
 * "Review the questions": each question of the game, the right answer, what
 * the member answered and what the opponent did.
 */
@Composable
fun DuelReviewView(
    entries: List<DuelReviewEntry>,
    /** The number of questions of the game, without the deciding one. */
    questionCount: Int,
    player: DuelPlayerIdentity,
    opponent: DuelOpponent,
    /** Opened from the history: what to study comes first. The end of a duel has already said it. */
    showsAdvice: Boolean = false,
    onClose: () -> Unit,
) {
    // From the history, a page opened over this one closes first: the system back is the sheet's own.
    if (!showsAdvice) BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(DS.canvas)) {
        Row(Modifier.fillMaxWidth().wideMargins().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically) {
            Text(duelText("duel.review.open"), style = slab(20), color = DS.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() })
            RoundIconButton(Icons.Filled.Close, duelText("duel.result.done"), onClick = onClose)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = widePadding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showsAdvice) item { DuelAdviceCard(remember(entries) { DuelAdvice(entries) }, "history", limit = 6) }
            items(entries, key = { it.index }) { ReviewCard(it, questionCount, player, opponent) }
        }
    }
}

@Composable
private fun ReviewCard(entry: DuelReviewEntry, questionCount: Int, player: DuelPlayerIdentity, opponent: DuelOpponent) {
    val question = entry.question
    Column(Modifier.dsCard(padding = 16.dp, lip = false), Arrangement.spacedBy(10.dp)) {
        val counter = if (entry.isTiebreak) duelText("duel.suddenDeath.title")
            else duelText("duel.game.counter", entry.index + 1, questionCount)
        Text(counter.capitals(), style = sans(11, FontWeight.Bold).tracked(0.8),
            color = if (entry.isTiebreak) DS.accent else DS.inkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (question.kind == DuelQuestionKind.PORTRAIT) DuelQuestionPicture(question.imageUrl, Modifier.size(64.dp, 80.dp))
            Text(question.fullText, style = sans(16, FontWeight.Bold), color = DS.ink, modifier = Modifier.weight(1f))
        }
        correctText(question)?.let { correct ->
            val label = duelText("duel.game.correct")
            Row(Modifier.fillMaxWidth().background(DS.successTint, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
                Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, label, tint = DS.success, modifier = Modifier.padding(top = 2.dp).size(18.dp))
                Text(correct, style = sans(15, FontWeight.Bold), color = DS.success)
            }
        }
        question.explanation?.takeIf { it.isNotEmpty() }?.let { Text(it, style = sans(13), color = DS.inkSecondary) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnswerRow(player.avatarId, player.initial, duelText("duel.you"),
                answerText(question, entry.mine?.c, entry.mine?.v), entry.iAnswered, entry.playerPoint)
            AnswerRow(opponent.avatarId, opponent.initial, atHandle(opponent.handle),
                answerText(question, entry.theirs?.choice, entry.theirs?.value), entry.theyAnswered, entry.opponentPoint)
        }
    }
}

/** A player: their avatar, their name, what they answered, and whether they scored. */
@Composable
private fun AnswerRow(avatarId: String?, initial: String, name: String, text: String?, answered: Boolean, point: Boolean) {
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        DuelAvatar(avatarId, initial, size = 28.dp, ring = DS.hairline, ringWidth = 1.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text(name, style = sans(12, FontWeight.Bold), color = DS.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text ?: duelText("duel.review.noAnswer"), style = sans(15, if (answered) FontWeight.SemiBold else FontWeight.Medium),
                color = if (answered) DS.ink else DS.inkTertiary)
        }
        val mark = if (point) Icons.Filled.Check else if (answered) Icons.Filled.Close else Icons.Filled.Remove
        val ground = if (point) Modifier.background(DS.success, CircleShape) else if (answered) Modifier.background(DS.danger, CircleShape)
            else Modifier.border(1.5.dp, DS.hairline, CircleShape)
        val label = if (point) duelText("duel.game.correct") else if (answered) duelText("duel.game.wrong") else ""
        Box(Modifier.size(24.dp).then(ground).semantics { if (label.isNotEmpty()) contentDescription = label }, Alignment.Center) {
            Icon(mark, null, tint = if (point || answered) Color.White else DS.inkTertiary, modifier = Modifier.size(15.dp))
        }
    }
}

private fun correctText(question: DuelQuestion): String? = answerText(question, question.correctIndex, question.correctValue)

/** An answer in words; null without one, or when the app does not know it. */
private fun answerText(question: DuelQuestion, choice: Int?, value: Double?): String? =
    if (question.kind == DuelQuestionKind.SLIDER) value?.let { DuelFormat.sliderValue(it, question.unit) }
    else choice?.let { question.shownOptions.getOrNull(it) }
