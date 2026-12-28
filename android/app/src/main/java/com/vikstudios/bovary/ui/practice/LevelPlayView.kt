package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay

private enum class LevelPage { EMPTY, PLAY, OUT_OF_LIVES, RESULT }

/** A level: Emma on top, a question, then always its answer in full, then the next question, to its result. */
@Composable
fun LevelPlayView(level: Int, onClose: () -> Unit) {
    val session = remember { LevelSession() }
    LaunchedEffect(Unit) { session.start(level) }
    DisposableEffect(Unit) { onDispose { session.leave() } }
    LaunchedEffect(session.finished) { if (session.finished) Haptics.success() }

    val turn = session.turn
    // A moment to see the answer, then the answer in full.
    LaunchedEffect(turn?.question?.serial, turn?.picked) {
        if (turn?.picked == null) return@LaunchedEffect
        delay(if (turn.right) 600 else 900)
        session.reveal()
    }

    val page = when {
        session.outOfLives -> LevelPage.OUT_OF_LIVES
        session.finished -> LevelPage.RESULT
        turn == null -> LevelPage.EMPTY
        else -> LevelPage.PLAY
    }
    Crossfade(page, Modifier.fillMaxSize().background(Palette.cream).wideMargins(), tween(300), label = "level") { shown ->
        when (shown) {
            LevelPage.OUT_OF_LIVES -> OutOfLivesView(onRefilled = session::refilled, onClose = onClose)
            LevelPage.RESULT -> LevelResultView(session, onClose)
            LevelPage.PLAY -> Column {
                LevelHeader(session, onClose)
                if (turn != null) {
                    QuizPager(turn, onChoose = session::choose, onMatched = session::matched, onContinue = session::next)
                }
            }
            LevelPage.EMPTY -> if (Catalog.all.isEmpty()) NothingHere(onClose)
        }
    }
}

@Composable
private fun NothingHere(onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Text(tr("Nothing here yet"), style = slab(24), color = Palette.ink, textAlign = TextAlign.Center)
        PrimaryButton("Close", onClick = onClose)
    }
}

/** The cross, the way done, the lives, and which level this is. */
@Composable
private fun LevelHeader(session: LevelSession, onClose: () -> Unit) {
    val stage = LevelStore.stage(session.level)
    Column(Modifier.padding(start = 8.dp, end = 16.dp, top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CloseCross(onClose)
            Box(Modifier.weight(1f).padding(start = 4.dp, end = 12.dp)) {
                RoundBar(session.fraction, Brush.horizontalGradient(listOf(Palette.brandBlue, Palette.blueDark)), shine = true)
            }
            LivesPill()
        }
        FitText(tr("Level %@", "${session.level}").capitals() + " · " + trCapitals(stage.name),
            sans(12, FontWeight.Bold).tracked(1.4), stage.color, Modifier.padding(start = 8.dp), minScale = 0.7f)
    }
}
