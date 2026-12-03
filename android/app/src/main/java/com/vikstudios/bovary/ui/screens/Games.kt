package com.vikstudios.bovary.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** A mode is a set of rules laid over the same questions. */
enum class GameMode(val id: String, val title: String, val rule: String, val kinds: List<QuestionKind>,
                    /** The number of questions, for modes that end after a fixed count. */
                    val questionLimit: Int?,
                    /** The length in seconds, for modes played against the clock. */
                    val timeLimit: Double?) {
    SPRINT("sprint", "Sprint", "Ten questions, as fast as you can",
        listOf(QuestionKind.MEANING, QuestionKind.GAP, QuestionKind.SYNONYM), 10, null),
    RUSH("rush", "Rush", "As many right answers as you can in 60 seconds",
        listOf(QuestionKind.TRUE_FALSE, QuestionKind.MEANING), null, 60.0),
    PERFECTION("perfection", "Perfection", "Keep going until your first mistake",
        listOf(QuestionKind.MEANING, QuestionKind.GAP, QuestionKind.SYNONYM), null, null),
    SHUFFLE("shuffle", "Game shuffle", "Ten questions, a mix of all games",
        listOf(QuestionKind.MEANING, QuestionKind.GAP, QuestionKind.SYNONYM, QuestionKind.TRUE_FALSE, QuestionKind.LISTEN), 10, null);

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: SHUFFLE
    }
}

enum class QuestionKind {
    MEANING, GAP, SYNONYM, TRUE_FALSE, LISTEN;

    /** The name iOS gives the same kind, for the analytics. */
    val analyticsName: String
        get() = when (this) {
            MEANING -> "meaning"
            GAP -> "gap"
            SYNONYM -> "synonym"
            TRUE_FALSE -> "trueFalse"
            LISTEN -> "listen"
        }
}

data class Question(
    val kind: QuestionKind,
    val word: Word,
    val caption: String,
    val prompt: String,
    val options: List<String>,
    val answer: String,
    val serial: Long = System.nanoTime(),
)

/** Builds every question from the catalogue entry alone: no extra content needed. */
object QuestionFactory {
    fun make(kind: QuestionKind, word: Word, all: List<Word> = Catalog.all): Question {
        when (kind) {
            QuestionKind.GAP -> gap(word, all)?.let { return it }
            QuestionKind.SYNONYM -> synonym(word, all)?.let { return it }
            QuestionKind.TRUE_FALSE -> return trueFalse(word, all)
            QuestionKind.LISTEN -> return Question(QuestionKind.LISTEN, word, "Which word did you hear?", "",
                wordOptions(word, all), word.text)
            QuestionKind.MEANING -> Unit
        }
        return Question(QuestionKind.MEANING, word, "Which word means this?", word.meaning, wordOptions(word, all), word.text)
    }

    /** Wrong answers: same part of speech and a close level, never a synonym of the right one. */
    private fun distractors(word: Word, count: Int, all: List<Word>): List<Word> {
        val others = all.filter { it != word && it.text !in word.synonyms }
        val close = others.filter { it.partOfSpeech == word.partOfSpeech && kotlin.math.abs(it.level - word.level) <= 1 }
        val pool = if (close.size >= count) close else others
        return pool.shuffled().take(count)
    }

    private fun wordOptions(word: Word, all: List<Word>) =
        (distractors(word, 3, all).map { it.text } + word.text).shuffled()

    /** The example with the word blanked out, or null when the example does not hold it. */
    fun blank(word: Word): String? {
        var stem = word.text
        if (stem.length > 4 && (stem.endsWith("e") || stem.endsWith("y"))) stem = stem.dropLast(1)
        val pattern = Regex("\\b" + Regex.escape(stem) + "\\w*", RegexOption.IGNORE_CASE)
        val match = pattern.find(word.example) ?: return null
        return word.example.replaceRange(match.range, "_____")
    }

    private fun gap(word: Word, all: List<Word>): Question? {
        val blanked = blank(word) ?: return null
        return Question(QuestionKind.GAP, word, "Fill the gap", blanked, wordOptions(word, all), word.text)
    }

    private fun synonym(word: Word, all: List<Word>): Question? {
        val target = word.synonyms.firstOrNull() ?: return null
        val wrong = ArrayList<String>()
        for (other in all.shuffled()) {
            if (other == word) continue
            val candidate = other.synonyms.firstOrNull() ?: continue
            if (candidate != word.text && candidate !in word.synonyms && candidate !in wrong) wrong.add(candidate)
            if (wrong.size == 3) break
        }
        if (wrong.size != 3) return null
        return Question(QuestionKind.SYNONYM, word, "Closest in meaning to", word.text, (wrong + target).shuffled(), target)
    }

    private fun trueFalse(word: Word, all: List<Word>): Question {
        val other = distractors(word, 1, all).firstOrNull()
        val shown = (if (kotlin.random.Random.nextBoolean()) null else other) ?: word
        return Question(QuestionKind.TRUE_FALSE, word, "True or false?", tr("“%@” means: %@", word.text, shown.meaning),
            listOf("True", "False"), if (shown == word) "True" else "False")
    }
}

object Game {
    /**
     * Whether a game on these words can ask at least one question. The wrong
     * answers come from the whole catalogue, so one word is enough to play,
     * as long as the catalogue can fill the four options of a question.
     */
    fun canPlay(pool: List<Word>?): Boolean = Catalog.all.size >= 4 && pool?.isEmpty() != true
}

@Composable
fun GameScreen(modeId: String, title: String, poolLemmas: List<String>?, topicSlug: String?) {
    val mode = GameMode.of(modeId)
    val pool = remember(poolLemmas) { poolLemmas?.mapNotNull { Catalog.word(it) } }
    val topic = topicSlug?.let { slug -> Topic.all.firstOrNull { it.slug == slug } }
    val locked = topic?.isLocked(Subscriptions.isPremium) == true
    // The mode's number of questions, never more than there are words to ask.
    val questionLimit = mode.questionLimit?.let { min(it, (pool ?: Catalog.all).size) }
    val scope = rememberCoroutineScope()

    var question by remember { mutableStateOf<Question?>(null) }
    var queue by remember { mutableStateOf<List<Word>>(emptyList()) }
    var asked by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var elapsed by remember { mutableDoubleStateOf(0.0) }
    var finished by remember { mutableStateOf(false) }
    var best by remember { mutableIntStateOf(0) }
    // When the question on screen appeared, for the time taken to answer.
    var askedAt by remember { mutableLongStateOf(0L) }

    fun finish() {
        if (finished) return
        Analytics.track("game_finished", mapOf(
            "mode" to mode.id, "topic" to title, "asked" to asked, "correct_count" to correct,
            "seconds" to elapsed.toInt(), "best" to best, "new_best" to (correct > best),
        ))
        ReviewStore.saveBest(correct, mode.id)
        best = max(best, correct)
        finished = true
        Haptics.success()
    }

    fun next() {
        if (questionLimit != null && asked >= questionLimit) {
            finish()
            return
        }
        if (queue.isEmpty()) queue = ReviewStore.pick(40, pool)
        val word = queue.firstOrNull() ?: run { finish(); return }
        queue = queue.drop(1)
        val made = QuestionFactory.make(mode.kinds.random(), word)
        picked = null
        askedAt = System.currentTimeMillis()
        question = made
        if (made.kind == QuestionKind.LISTEN) Speaker.say(word.text)
    }

    fun start() {
        // Nothing starts on a locked topic, or without a question to ask.
        if (locked || !Game.canPlay(pool)) return
        asked = 0
        correct = 0
        elapsed = 0.0
        picked = null
        finished = false
        best = ReviewStore.best(mode.id)
        queue = ReviewStore.pick(40, pool)
        Analytics.track("game_started", mapOf("mode" to mode.id, "topic" to title, "pool" to pool?.size, "best" to best))
        next()
    }

    fun choose(option: String) {
        val current = question ?: return
        if (picked != null || finished) return
        picked = option
        asked++
        val right = option == current.answer
        ReviewStore.record(current.word.text, right)
        Analytics.track("game_answer", mapOf(
            "mode" to mode.id, "kind" to current.kind.analyticsName, "lemma" to current.word.text,
            "correct" to right, "ms" to (System.currentTimeMillis() - askedAt), "number" to asked,
            "level" to current.word.level,
        ))
        if (right) {
            correct++
            Haptics.success()
        } else {
            Haptics.error()
        }
        scope.launch {
            delay(if (mode == GameMode.RUSH) 350 else 700)
            if (finished) return@launch
            if (!right && mode == GameMode.PERFECTION) finish() else next()
        }
    }

    // Left in the middle of a game.
    DisposableEffect(Unit) {
        onDispose {
            if (!finished && question != null) {
                Analytics.track("game_abandoned", mapOf(
                    "mode" to mode.id, "topic" to title, "asked" to asked, "correct_count" to correct,
                    "seconds" to elapsed.toInt(),
                ))
            }
        }
    }
    // Started on arrival, or once the member subscribes from the locked screen.
    LaunchedEffect(locked) { if (question == null && !finished) start() }
    LaunchedEffect(question != null, finished, locked) {
        while (!locked && !finished && question != null) {
            delay(100)
            elapsed += 0.1
            if (mode.timeLimit != null && elapsed >= mode.timeLimit) finish()
        }
    }

    ScreenFrame(title) {
        when {
            locked -> LockedTopicNotice()
            !Game.canPlay(pool) -> Text(tr("Nothing here yet"), style = serif(20, bold = false), color = Palette.muted,
                textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp))
            finished -> Results(mode, correct, asked, elapsed, best, onAgain = { start() })
            else -> question?.let { current ->
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Status(mode, questionLimit, asked, correct, elapsed)
                    AnimatedContent(current, transitionSpec = {
                        (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 30 }) togetherWith fadeOut(tween(200))
                    }, label = "question") { shown ->
                        QuestionCard(shown, picked, ::choose)
                    }
                }
            }
        }
    }
}

@Composable
private fun Status(mode: GameMode, limit: Int?, asked: Int, correct: Int, elapsed: Double) {
    val left = when {
        limit != null -> "${min(asked + 1, limit)} / $limit"
        mode == GameMode.RUSH -> tr("%@ correct", "$correct")
        else -> tr("Streak %@", "$correct")
    }
    val right = when {
        mode.timeLimit != null -> "${ceil(max(mode.timeLimit - elapsed, 0.0)).toInt()} s"
        mode == GameMode.SPRINT -> tr("%@ s", "%.1f".format(java.util.Locale.ROOT, elapsed))
        else -> ""
    }
    val progress = when {
        mode.timeLimit != null -> (1 - elapsed / mode.timeLimit).coerceIn(0.0, 1.0)
        limit != null && limit > 0 -> min(asked.toDouble() / limit, 1.0)
        else -> (correct % 10) / 10.0
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text(tr(left), style = sans(15, FontWeight.SemiBold), color = Palette.ink)
            Spacer(Modifier.weight(1f))
            Text(tr(right), style = sans(15, FontWeight.SemiBold), color = Palette.muted)
        }
        LinearProgressIndicator(progress = { progress.toFloat() }, color = Palette.brandBlue, trackColor = Palette.line,
            drawStopIndicator = {}, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun QuestionCard(question: Question, picked: String?, choose: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CardLabel(question.caption, Modifier.padding(top = 12.dp))
        if (question.kind == QuestionKind.LISTEN) {
            val label = tr("Play the word again")
            Box(Modifier.padding(vertical = 12.dp).size(96.dp).clip(CircleShape).background(Palette.brandBlue)
                .semantics { contentDescription = label }
                .pressable { Haptics.tap(); Speaker.say(question.word.text) }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        } else {
            Text(tr(question.prompt), style = serif(if (question.kind == QuestionKind.SYNONYM) 40 else 26), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
        }
        question.options.forEach { option ->
            val isAnswer = option == question.answer
            val fill = when {
                picked == null -> Color.White
                isAnswer -> Color(0xFFDDF3EC)
                picked == option -> Color(0xFFFDE3E0)
                else -> Color.White
            }
            val stroke = when {
                picked == null -> Palette.line
                isAnswer -> Palette.good
                picked == option -> Palette.bad
                else -> Palette.line
            }
            ChoicePill(tr(option), Modifier.testTag("answer").pressable(enabled = picked == null) { choose(option) }, fill = fill, stroke = stroke) {
                if (picked != null && isAnswer) {
                    Icon(Icons.Filled.CheckCircle, null, tint = Palette.good)
                } else if (picked == option) {
                    Icon(Icons.Filled.Cancel, null, tint = Palette.bad)
                }
            }
        }
    }
}

@Composable
private fun Results(mode: GameMode, correct: Int, asked: Int, elapsed: Double, best: Int, onAgain: () -> Unit) {
    val seconds = "%.1f".format(java.util.Locale.ROOT, elapsed)
    val line = when (mode) {
        GameMode.SPRINT -> tr("right out of %@, in %@ seconds", "$asked", seconds)
        GameMode.RUSH -> tr("right answers in 60 seconds")
        GameMode.PERFECTION -> tr("in a row before your first mistake")
        GameMode.SHUFFLE -> tr("right out of %@", "$asked")
    }
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.weight(1f))
        Text("$correct", style = serif(84), color = Palette.ink)
        Text(line, style = serif(20, bold = false), color = Palette.ink, textAlign = TextAlign.Center)
        Text(tr("Best: %@", "$best"), style = sans(15, FontWeight.SemiBold), color = Palette.muted)
        Spacer(Modifier.weight(1f))
        PrimaryButton("Play again", onClick = onAgain)
        Box(Modifier.fillMaxWidth().height(48.dp).pressable { Nav.back() }, contentAlignment = Alignment.Center) {
            Text(tr("Done"), style = sans(16, FontWeight.SemiBold), color = Palette.ink)
        }
    }
}
