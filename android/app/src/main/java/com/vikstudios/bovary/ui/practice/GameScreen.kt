package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.LocalInSheet
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.LockedTopicNotice
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlinx.coroutines.delay

private enum class GamePage { WAITING, EMPTY, PLAY, RESULT }

/** A game, an exercise, the challenge of the day or a review, from its first question to its result. */
@Composable
fun GameScreen(modeId: String, title: String, poolLemmas: List<String>?, topicSlug: String?) {
    val topic = topicSlug?.let { slug -> Topic.all.firstOrNull { it.slug == slug } }
    if (topic?.isLocked(Subscriptions.isPremium) == true) {
        // Nothing starts on a topic kept for subscribers; the game begins once they subscribe from here.
        ScreenFrame(title) { LockedTopicNotice() }
        return
    }
    val session = remember {
        GameSession(GameMode.of(modeId), title.takeIf { poolLemmas != null }, poolLemmas?.mapNotNull { Catalog.word(it) })
    }
    LaunchedEffect(Unit) { session.start() }
    DisposableEffect(Unit) { onDispose { session.leave() } }
    LaunchedEffect(session.finished) { if (session.finished) Haptics.success() }

    val turn = session.turn
    LaunchedEffect(turn?.question?.serial, turn?.picked) {
        if (turn?.picked == null) return@LaunchedEffect
        delay(session.pause)
        session.settle()
    }
    // The clock stops while an answer is read, and while the app is in the background.
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(session.ticking) {
        if (!session.ticking) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = System.nanoTime()
            while (true) {
                delay(100)
                val now = System.nanoTime()
                session.tick((now - last) / 1e9)
                last = now
            }
        }
    }

    val page = when {
        !session.started -> GamePage.WAITING
        !session.playable -> GamePage.EMPTY
        session.finished -> GamePage.RESULT
        else -> GamePage.PLAY
    }
    val top = if (LocalInSheet.current) Modifier else Modifier.statusBarsPadding()
    Crossfade(page, Modifier.fillMaxSize().background(Palette.cream).wideMargins().then(top), tween(300), label = "game") { shown ->
        when (shown) {
            GamePage.WAITING -> {}
            GamePage.EMPTY -> EmptyGame(session.mode)
            GamePage.RESULT -> GameResults(session, title)
            GamePage.PLAY -> Column {
                GameBar(session, title)
                if (turn != null) {
                    QuizPager(turn, emmaHeight = 96.dp, onChoose = session::choose, onMatched = session::matched,
                        onContinue = session::goOn)
                }
            }
        }
    }
}

/** Nothing to ask: no word due, none missed, or none at all. */
@Composable
private fun EmptyGame(mode: GameMode) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 8.dp)) { CloseCross { Nav.back() } }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            FitImage(EmmaPose.KIND.art, Modifier.size(170.dp))
            Text(tr(when (mode) {
                GameMode.REVIEW -> "Nothing to review"
                GameMode.MISSED -> "No missed words"
                else -> "Nothing here yet"
            }), style = slab(26), color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            val hint = when (mode) {
                GameMode.MISSED -> "Every word you miss in a game, a level or a duel waits for you here, until you get it right."
                GameMode.REVIEW -> "Read a few words and play a game: the ones you might forget will wait for you here."
                else -> null
            }
            if (hint != null) Text(tr(hint), style = sans(16), color = Palette.muted, textAlign = TextAlign.Center)
        }
    }
}

/** The cross, the way done or the time left, the count, and the name of the game. */
@Composable
private fun GameBar(session: GameSession, title: String) {
    val mode = session.mode
    val hurry = mode.timeLimit != null && session.progress < 0.25f
    Column(Modifier.padding(start = 8.dp, end = 16.dp, top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CloseCross { Nav.back() }
            Box(Modifier.weight(1f).padding(start = 4.dp, end = 12.dp)) {
                RoundBar(session.progress, SolidColor(if (hurry) Palette.coral else Palette.brandBlue))
            }
            Text(status(session), style = sans(15, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Palette.brandBlue,
                maxLines = 1, modifier = Modifier.clip(CircleShape).background(Palette.blueTint)
                    .padding(horizontal = 10.dp, vertical = 5.dp))
        }
        Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FitImage(mode.art, Modifier.size(18.dp))
            Text(trCapitals(title), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.brandBlue, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What is left or done: the time and the slips forgiven, the questions, or the right answers in a row. */
private fun status(session: GameSession): String {
    val time = session.mode.timeLimit
    val limit = session.questionLimit
    val left = time?.let { ceil((it - session.elapsed).coerceAtLeast(0.0)).toInt() }
    return when {
        left != null && session.mode == GameMode.WARMUP ->
            clock(left * 1000L) + " · " + "♥".repeat((GameMode.WARMUP_SLIPS - session.slips).coerceAtLeast(0))
        left != null -> "$left s"
        limit != null -> "${minOf(session.asked + if (session.turn?.picked == null) 1 else 0, limit)}/$limit"
        else -> "🔥 ${session.correct}"
    }
}

@Composable
private fun GameResults(session: GameSession, title: String) {
    val mode = session.mode
    // Read once: "Play again" empties the session while this page fades.
    val correct = remember { session.correct }
    val asked = remember { session.asked }
    val line = remember {
        when (mode) {
            GameMode.SPRINT -> tr("right out of %@, in %@ seconds", "$asked", oneDecimal(session.elapsed, Translations.language.locale))
            GameMode.RUSH -> tr("right answers in 60 seconds")
            GameMode.PERFECTION -> tr("in a row before your first mistake")
            GameMode.WARMUP -> tr("right answers, %@ slips", "${session.slips}")
            else -> tr("right out of %@", "$asked")
        }
    }
    val earned = remember { session.earned }
    val best = remember { session.best }
    val newBest = remember { session.newBest }
    val lifeWon = remember { session.lifeWon }
    val missed = remember { session.missed }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterEnd)) { CloseCross { Nav.back() } }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EmmaOnDisc(if (correct > 0) EmmaPose.CHEER else EmmaPose.KIND, 190.dp, Palette.blueTint)
            Column(Modifier.rise(0.1), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(trCapitals(title), style = sans(13, FontWeight.Bold).tracked(1.6), color = Palette.brandBlue,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$correct", style = slab(72), color = Palette.ink)
                    Text(line, style = sans(17, FontWeight.Medium), color = Palette.muted, textAlign = TextAlign.Center)
                }
                if (newBest) TagPill(tr("New record!"), Modifier.padding(top = 4.dp))
                if (lifeWon) {
                    Row(Modifier.padding(top = 4.dp).background(Palette.coral.copy(alpha = 0.1f), CircleShape).heightIn(min = 34.dp)
                        .padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FitImage("bonus_heart", Modifier.size(18.dp))
                        Text(tr("+1 life for this review"), style = sans(15, FontWeight.Bold), color = Palette.ink)
                    }
                }
            }
            Row(Modifier.rise(0.18), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultStat("+$earned", "XP", Icons.Filled.Bolt, Palette.brandBlue, Modifier.weight(1f))
                if (!mode.keepsOrder) ResultStat("$best", tr("Best"), Icons.Filled.EmojiEvents, Palette.amber, Modifier.weight(1f))
                ResultStat("${UserStore.streak}", tr("Day streak"), Icons.Filled.LocalFireDepartment, Palette.coral, Modifier.weight(1f))
            }
            if (missed.isNotEmpty()) {
                Column(Modifier.rise(0.24).fillMaxWidth().card(20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(trCapitals("To review"), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.muted)
                    missed.forEach { word ->
                        Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(word.text, style = sans(17, FontWeight.Bold), color = Palette.ink)
                            Text(word.meaning, style = sans(14), color = Palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(tr("They'll come back in your reviews."), style = sans(13, FontWeight.Medium), color = Palette.brandBlue)
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (mode == GameMode.DAILY) {
                PrimaryButton("Done") { Nav.back() }
                Text(tr("A new challenge tomorrow."), style = sans(14, FontWeight.Medium), color = Palette.muted,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
            } else {
                PrimaryButton("Play again") { session.start() }
                QuietButton("Done") { Nav.back() }
            }
        }
    }
}

private fun oneDecimal(value: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { minimumFractionDigits = 1; maximumFractionDigits = 1 }.format(value)
