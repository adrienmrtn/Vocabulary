package com.vikstudios.bovary.ui.practice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.DailyChallenge
import com.vikstudios.bovary.data.DrillQuestions
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelQuestion
import com.vikstudios.bovary.data.LevelQuestions
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.MissedWords
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.QuoteBank
import com.vikstudios.bovary.data.QuoteItem
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word

/** A game being played (`GameView` in `Games.swift`): the rules of its mode over the questions of the levels. */
class GameSession(
    val mode: GameMode,
    /** The topic's name, when the game stays on a topic; for the analytics. */
    private val topic: String?,
    /** Restricts the game to these words. Null means the whole catalogue. */
    private val pool: List<Word>?,
) {
    /** The words of this round, kept so a review is not worked out again as its words are answered. */
    private var source: List<Word>? = pool
    private var queue: List<Word> = emptyList()
    private var quotes: List<QuoteItem> = emptyList()
    private var idioms: List<Idiom> = emptyList()
    private var askedAt = 0L

    var started by mutableStateOf(false)
        private set

    /** Whether there was at least one question to ask. */
    var playable by mutableStateOf(true)
        private set
    var question by mutableStateOf<LevelQuestion?>(null)
        private set
    var asked by mutableIntStateOf(0)
        private set
    var correct by mutableIntStateOf(0)
        private set
    private var picked by mutableStateOf<String?>(null)
    private var lastRight by mutableStateOf(true)
    private var revealed by mutableStateOf(false)
    var elapsed by mutableDoubleStateOf(0.0)
        private set
    var finished by mutableStateOf(false)
        private set
    var best by mutableIntStateOf(0)
        private set
    var earned by mutableIntStateOf(0)
        private set

    /** Whether this game beat the best score of its mode. */
    var newBest by mutableStateOf(false)
        private set

    /** A life won back by a good review. */
    var lifeWon by mutableStateOf(false)
        private set

    /** The words answered wrong, shown at the end. */
    var missed by mutableStateOf<List<Word>>(emptyList())
        private set

    val slips: Int get() = asked - correct

    /**
     * The mode's number of questions, never more than there are words to ask:
     * a small topic asks each of its words once.
     */
    val questionLimit: Int? get() = mode.questionLimit?.let { minOf(it, (source ?: Catalog.all).size) }

    val turn: QuizTurn? get() = question?.let { QuizTurn(it, picked, revealed, lastRight, asked) }

    /** The clock stops while the answer is read. */
    val ticking: Boolean get() = !finished && question != null && !revealed && picked == null

    /** How far the bar is: the time left, the questions asked, or tens of right answers. */
    val progress: Float
        get() {
            val time = mode.timeLimit
            val limit = questionLimit
            return when {
                time != null -> (1 - elapsed / time).toFloat()
                limit != null && limit > 0 -> asked.toFloat() / limit
                else -> (correct % 10) / 10f
            }.coerceIn(0f, 1f)
        }

    fun start() {
        started = true
        source = when (mode) {
            GameMode.DAILY -> DailyChallenge.words
            GameMode.REVIEW -> pool ?: ReviewStore.due()
            GameMode.MISSED -> pool ?: MissedWords.words
            else -> pool
        }
        playable = GameMode.canPlay(source)
        if (!playable) return
        asked = 0
        correct = 0
        elapsed = 0.0
        picked = null
        revealed = false
        earned = 0
        newBest = false
        lifeWon = false
        missed = emptyList()
        finished = false
        best = ReviewStore.best(mode.id)
        // The challenge and the review keep their own order.
        queue = if (mode.keepsOrder) source.orEmpty() else ReviewStore.pick(ROUND, source)
        // A topic's game stays on its words; the others also ask about quotations.
        quotes = if (pool == null) QuoteBank.all.shuffled() else emptyList()
        idioms = if (pool == null) ExpressionCatalog.all.shuffled() else emptyList()
        Analytics.track("game_started", mapOf("mode" to mode.id, "topic" to topic, "pool" to source?.size, "best" to best))
        next()
    }

    private fun next() {
        val limit = questionLimit
        if (limit != null && asked >= limit) return finish()
        if (queue.isEmpty() && !mode.keepsOrder) queue = ReviewStore.pick(ROUND, source)
        if (queue.isEmpty()) return finish()
        val kind = mode.kinds.random()
        val made = when {
            kind.isQuote -> quotes.lastOrNull()?.let { quote ->
                quotes = quotes.dropLast(1)
                LevelQuestions.quote(kind, quote, CHOICES)
            }
            kind == LevelKind.IDIOM -> idioms.lastOrNull()?.let { idiom ->
                idioms = idioms.dropLast(1)
                DrillQuestions.idiom(idiom)
            }
            else -> null
        } ?: queue.first().let { word ->
            queue = queue.drop(1)
            LevelQuestions.make(if (kind.isQuote || kind == LevelKind.IDIOM) LevelKind.RIDDLE else kind, word, CHOICES)
        }
        picked = null
        revealed = false
        askedAt = System.currentTimeMillis()
        question = made
    }

    fun choose(option: String) {
        val current = question ?: return
        if (picked != null || finished) return
        picked = option
        record(option == current.answer, current)
    }

    /** The matching board is done; `clean` when no pair was ever wrong. */
    fun matched(clean: Boolean) {
        val current = question ?: return
        if (picked != null || finished) return
        picked = if (clean) current.answer else "-"
        record(clean, current)
    }

    private fun record(right: Boolean, current: LevelQuestion) {
        asked += 1
        lastRight = right
        val words = current.pairs.ifEmpty { listOfNotNull(current.word) }
        words.forEach { ReviewStore.record(it.text, right) }
        Analytics.track("game_answer", mapOf("mode" to mode.id, "kind" to current.kind.id, "lemma" to current.subject,
            "correct" to right, "ms" to System.currentTimeMillis() - askedAt, "number" to asked,
            "level" to current.word?.level))
        if (right) correct += 1 else missed = (missed + words).distinct()
    }

    private val lastSlip: Boolean get() = mode == GameMode.WARMUP && slips >= GameMode.WARMUP_SLIPS

    /** How long the answer stays marked before what comes next, in milliseconds. */
    val pause: Long
        get() = when {
            lastSlip -> 1100
            mode.isFast -> if (lastRight) 450 else 1100
            else -> if (lastRight) 500 else 800
        }

    /** After that pause: the answer in full; against the clock, the next question at once, so the minute goes on. */
    fun settle() {
        when {
            finished || picked == null -> return
            lastSlip -> finish()
            mode.isFast -> next()
            else -> revealed = true
        }
    }

    /** The answer was read. Counts once per answer: the page sliding away still shows its button. */
    fun goOn() {
        if (!revealed || finished) return
        if (!lastRight && mode == GameMode.PERFECTION) finish() else next()
    }

    fun tick(seconds: Double) {
        if (!ticking) return
        elapsed += seconds
        val limit = mode.timeLimit
        if (limit != null && elapsed >= limit) finish()
    }

    private fun finish() {
        if (finished) return
        Analytics.track("game_finished", mapOf("mode" to mode.id, "topic" to topic, "asked" to asked,
            "correct_count" to correct, "seconds" to elapsed.toInt(), "best" to best, "new_best" to (correct > best)))
        newBest = correct > best && best > 0 && !mode.keepsOrder
        ReviewStore.saveBest(correct, mode.id)
        // The challenge pays once a day; a second go is only for fun.
        earned = if (mode == GameMode.DAILY && DailyChallenge.doneToday) 0 else mode.points(correct, asked)
        if (mode == GameMode.DAILY) DailyChallenge.markDone()
        // A review well done gives a life back.
        if (mode == GameMode.REVIEW && asked >= 3 && correct.toDouble() / asked >= 0.6 &&
            Lives.count < Lives.CAPACITY && !Lives.unlimited) {
            Lives.gain(1, "review")
            lifeWon = true
        }
        if (earned > 0) {
            Progression.add(earned, mode.id)
            League.add(earned)
        } else {
            UserStore.markActive()
        }
        Rewards.check()
        best = maxOf(best, correct)
        finished = true
    }

    /** Left before its end. */
    fun leave() {
        if (finished || question == null) return
        Analytics.track("game_abandoned", mapOf("mode" to mode.id, "topic" to topic, "asked" to asked,
            "correct_count" to correct, "seconds" to elapsed.toInt()))
    }

    private companion object {
        /** Words drawn at a time, and answers offered. */
        const val ROUND = 40
        const val CHOICES = 4
    }
}
