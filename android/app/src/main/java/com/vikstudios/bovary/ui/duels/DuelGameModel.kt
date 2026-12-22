package com.vikstudios.bovary.ui.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.data.MissedWords
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.duels.DuelAnswer
import com.vikstudios.bovary.data.duels.DuelBotAnswer
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.DuelReviewEntry
import com.vikstudios.bovary.data.duels.DuelRoundKind
import com.vikstudios.bovary.data.duels.DuelRoundPlan
import com.vikstudios.bovary.data.duels.DuelScoring
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Who scored on a question. */
typealias DuelPoint = DuelScoring.Point

/** The member as shown facing the opponent. */
data class DuelPlayerIdentity(val handle: String, val avatarId: String?, val trophies: Int) {
    val initial: String get() = handle.take(1).uppercase(Translations.language.locale)
}

/** What the app knows of a game as soon as it ends, before the server's answer. */
data class DuelSummary(
    val match: DuelMatch,
    val playerScore: Int,
    val opponentScore: Int,
    val won: Boolean,
    val abandoned: Boolean,
    val tiebreak: Boolean,
    val answers: List<DuelAnswer>,
    /** Between friends: no trophies at stake, and a perfect draw is possible. */
    val friendly: Boolean = false,
    val draw: Boolean = false,
    /** The opponent disconnected during the game: won by forfeit. */
    val forfeit: Boolean = false,
    /** The subject the member picked for their round: the server needs it to recount the score. */
    val pick: String? = null,
    val review: List<DuelReviewEntry> = emptyList(),
)

/** What the announcement of a round shows. */
data class DuelRoundIntro(
    val number: Int,
    val kind: DuelRoundKind,
    /** A round to pick: it is the member's turn. */
    val mine: Boolean = false,
    /** The subjects offered, when the member picks. */
    val options: List<String> = emptyList(),
    /** The subject kept, once known. */
    val chosen: String? = null,
    /** The time left to pick: its start and its end, on the game's clock. */
    val opensAt: Long = 0,
    val deadline: Long? = null,
)

enum class DuelPhase {
    /** The clock is running. */
    ANSWERING,
    /** The answers are shown. */
    REVEAL,
    /** A round is announced: a subject to pick, the opponent's, or the sprint. */
    ROUND_INTRO,
    SUDDEN_DEATH_INTRO,
    FINISHED,
}

/**
 * A game as it unfolds (`DuelGameModel.swift`): twenty questions one after the
 * other, each on its clock, then a deciding question if the scores are level.
 * The opponent "answers" at the times written by the server, a little sooner
 * when the member already has. The score shown is recounted by the server at
 * the end, with the same rules (`DuelScoring`).
 *
 * `DuelLiveGame` plays the same game between friends, on the server's clock.
 * Called from the main thread only.
 */
open class DuelGameModel(val match: DuelMatch, val now: () -> Long = ::duelNow) {
    var index by mutableIntStateOf(0)
        protected set
    var phase by mutableStateOf(DuelPhase.ANSWERING)
        protected set
    var roundIntro by mutableStateOf<DuelRoundIntro?>(null)
        protected set
    var playerScore by mutableIntStateOf(0)
        protected set
    var opponentScore by mutableIntStateOf(0)
        protected set

    /** One per question: did this side score? Null until the question is played. */
    var playerMarks by mutableStateOf(List<Boolean?>(match.questionCount) { null })
        protected set
    var opponentMarks by mutableStateOf(List<Boolean?>(match.questionCount) { null })
        protected set

    // The question being played.
    var selectedChoice by mutableStateOf<Int?>(null)
        protected set
    var sliderValue by mutableDoubleStateOf(0.0)
        protected set
    var playerLocked by mutableStateOf(false)
        protected set
    var opponentAnswered by mutableStateOf(false)
        protected set
    protected var questionStart by mutableLongStateOf(0L)

    /** The share of time left, frozen when the answers show: the dial stops. */
    private var frozenFraction by mutableFloatStateOf(1f)
    var lastPoint by mutableStateOf<DuelPoint?>(null)
        protected set
    var isSuddenDeath by mutableStateOf(false)
        protected set

    /** The friend left the game: it goes on alone. */
    var opponentLeft by mutableStateOf(false)
        protected set

    /** Ranked: the opponent disconnected, the game stops on a victory. */
    var opponentForfeited by mutableStateOf(false)
        private set

    protected var playerWon = false
    protected var isDraw = false
    protected val answers = mutableListOf<DuelAnswer>()
    protected val review = mutableListOf<DuelReviewEntry>()

    /** The subjects of the rounds to pick already set, by round number. */
    protected val roundSubjects = mutableMapOf<Int, String>()

    /** The questions of the rounds already begun, in order, and the ranked opponent's answers to them. */
    protected val playedQuestions = mutableListOf<DuelQuestion>()
    private val playedBot = mutableListOf<DuelBotAnswer>()

    protected var sliderTouched = false
    /** How long after the question's start the member locked an answer in. */
    protected var playerLockTime: Long? = null
    private var opponentDelay = 1_000L
    private var lastSliderTick = 0L

    init {
        // The first round is known ahead: its first question is there from the first frame.
        match.rounds.firstOrNull()?.takeIf { it.kind != DuelRoundKind.PICK }?.let { first ->
            playedQuestions += first.questions.orEmpty()
            playedBot += first.bot.orEmpty().take(playedQuestions.size)
        }
    }

    protected open val isFriendly: Boolean get() = false

    val questionCount: Int get() = match.questionCount

    /** The question being played. A round's questions are only known when it begins. */
    val question: DuelQuestion
        get() = if (index >= questionCount) match.tiebreak
        else playedQuestions.getOrNull(index) ?: playedQuestions.lastOrNull() ?: match.tiebreak

    /** The round being played, from 1. */
    val roundNumber: Int get() = min(index / DuelMatch.QUESTIONS_PER_ROUND, max(match.rounds.size - 1, 0)) + 1

    /** The subject of the round being played, when it was picked. */
    val currentSubject: String? get() = if (index < questionCount) roundSubjects[roundNumber] else null

    val isSprint: Boolean
        get() = index < questionCount && match.rounds.getOrNull(roundNumber - 1)?.kind == DuelRoundKind.SPRINT

    /** The opponent's answer to the question being played: the server's script. */
    open val opponentAnswer: DuelBotAnswer
        get() {
            if (index >= questionCount) match.tiebreakBot?.let { return it }
            return playedBot.getOrNull(index) ?: DuelBotAnswer(false, timeMs = question.timeLimitMs / 2)
        }

    /** The share of time left (1 to 0) at a moment, for the dial. */
    fun remainingFraction(at: Long): Float {
        if (phase != DuelPhase.ANSWERING) return frozenFraction
        val limit = question.timeLimitMs
        return if (limit > 0) (1 - (at - questionStart).toFloat() / limit).coerceIn(0f, 1f) else 0f
    }

    protected fun freezeClock() {
        frozenFraction = remainingFraction(now())
    }

    /** The subject the member picked for their round. */
    val myPick: String? get() = match.rounds.firstOrNull { it.isMyPick }?.let { roundSubjects[it.number] }

    val summary: DuelSummary
        get() = DuelSummary(match, playerScore, opponentScore, playerWon, abandoned = false, tiebreak = isSuddenDeath,
            answers = answers.toList(), friendly = isFriendly, draw = isDraw, forfeit = opponentForfeited,
            pick = myPick, review = review.toList())

    /** Left in the middle of the game: a defeat, with what was played. */
    val abandonedSummary: DuelSummary
        get() = DuelSummary(match, playerScore, opponentScore, won = false, abandoned = true, tiebreak = false,
            answers = answers.toList(), friendly = isFriendly, pick = myPick, review = review.toList())

    // What the member does

    /** Picks the subject of the round announced, when it is the member's turn. False when it is too late. */
    open fun pickSubject(subject: String): Boolean {
        val intro = roundIntro ?: return false
        if (phase != DuelPhase.ROUND_INTRO || !intro.mine || intro.chosen != null || subject !in intro.options) return false
        // Past the delay, the choice would no longer reach the server in time.
        if (intro.deadline != null && now() >= intro.deadline) return false
        roundIntro = intro.copy(chosen = subject)
        DuelHaptics.lock()
        return true
    }

    fun choose(option: Int) {
        if (phase != DuelPhase.ANSWERING || playerLocked || question.kind == DuelQuestionKind.SLIDER) return
        selectedChoice = option
        lockPlayer()
    }

    fun setSlider(raw: Double) {
        if (phase != DuelPhase.ANSWERING || playerLocked || question.kind != DuelQuestionKind.SLIDER) return
        val snapped = snap(raw)
        if (snapped == sliderValue) return
        sliderValue = snapped
        sliderTouched = true
        if (now() - lastSliderTick > 45) {
            lastSliderTick = now()
            DuelHaptics.tick()
        }
    }

    fun nudgeSlider(steps: Int) = setSlider(sliderValue + steps * (question.sliderStep ?: 1.0))

    fun lockSlider() {
        if (phase != DuelPhase.ANSWERING || playerLocked || question.kind != DuelQuestionKind.SLIDER) return
        sliderTouched = true
        lockPlayer()
    }

    protected open fun lockPlayer() {
        playerLocked = true
        playerLockTime = now() - questionStart
        opponentDelay = Random.nextLong(500, 1_400)
        DuelHaptics.lock()
    }

    private fun snap(raw: Double): Double {
        val lower = question.sliderMin ?: 0.0
        val upper = question.sliderMax ?: 100.0
        val step = max(question.sliderStep ?: 1.0, 0.000_001)
        return (lower + Math.round((raw - lower) / step) * step).coerceIn(lower, max(lower, upper))
    }

    // How it unfolds

    /** Plays the game to its end; `phase` is then FINISHED. Cancelled when the game is left. */
    open suspend fun run() {
        match.rounds.forEachIndexed { position, plan ->
            if (position > 0) announce(plan)
            // The first round is already in place (see `init`).
            val preloaded = position == 0 && playedQuestions.isNotEmpty()
            val first = if (preloaded) 0 else playedQuestions.size
            val count = if (preloaded) playedQuestions.size else resolve(plan)
            for (k in first until first + count) {
                play(k)
                // Very rarely, decided by the server: the time to read it, then the victory.
                if (match.opponentLeavesAfter == k + 1) return forfeitByOpponent()
            }
        }
        if (playerScore == opponentScore) {
            announceSuddenDeath()
            delay(2_400)
            play(questionCount)
        } else {
            playerWon = playerScore > opponentScore
        }
        phase = DuelPhase.FINISHED
    }

    protected fun announceSuddenDeath() {
        isSuddenDeath = true
        phase = DuelPhase.SUDDEN_DEATH_INTRO
        DuelHaptics.suddenDeath()
    }

    private suspend fun forfeitByOpponent() {
        // The last question stays on screen, answered: only the line under it changes.
        opponentForfeited = true
        DuelHaptics.suddenDeath()
        playerWon = true
        delay(2_800)
        phase = DuelPhase.FINISHED
    }

    /** Adds a round's questions (and the opponent's answers) after those played; returns how many. */
    private fun resolve(plan: DuelRoundPlan): Int {
        var questions = plan.questions.orEmpty()
        var bot = plan.bot.orEmpty()
        val offered = plan.options.orEmpty()
        if (plan.isMyPick && offered.isNotEmpty()) {
            val option = offered.firstOrNull { it.subject == roundSubjects[plan.number] } ?: offered.first()
            roundSubjects[plan.number] = option.subject
            questions = option.questions
            bot = option.bot.orEmpty()
        } else if (plan.kind == DuelRoundKind.PICK && plan.subject != null) {
            roundSubjects[plan.number] = plan.subject
        }
        while (playedBot.size < playedQuestions.size) playedBot += DuelBotAnswer(false, timeMs = 4_000)
        playedQuestions += questions
        playedBot += bot.take(questions.size)
        return questions.size
    }

    /**
     * Announces a round. To pick: eight seconds to choose among the subjects offered (the
     * first one past that), or the opponent "thinks" and their subject shows.
     */
    private suspend fun announce(plan: DuelRoundPlan) {
        when {
            plan.kind == DuelRoundKind.MIXED -> Unit
            plan.kind == DuelRoundKind.SPRINT -> {
                show(DuelRoundIntro(plan.number, plan.kind))
                delay(2_800)
            }
            plan.isMyPick -> {
                val subjects = plan.options.orEmpty().map { it.subject }
                val deadline = now() + 8_000
                show(DuelRoundIntro(plan.number, plan.kind, mine = true, options = subjects, opensAt = now(), deadline = deadline))
                while (roundIntro?.chosen == null && now() < deadline) delay(TICK)
                if (roundIntro?.chosen == null) roundIntro = roundIntro?.copy(chosen = subjects.firstOrNull())
                roundIntro?.chosen?.let { roundSubjects[plan.number] = it }
                delay(1_300)
            }
            else -> {
                show(DuelRoundIntro(plan.number, plan.kind))
                delay(2_400)
                roundIntro = roundIntro?.copy(chosen = plan.subject)
                DuelHaptics.opponentAnswered()
                delay(1_700)
            }
        }
    }

    protected fun show(intro: DuelRoundIntro) {
        roundIntro = intro
        phase = DuelPhase.ROUND_INTRO
        DuelHaptics.opponentFound()
    }

    /** Puts a question on screen, its clock started at `startedAt`. */
    protected fun open(i: Int, startedAt: Long) {
        index = i
        selectedChoice = null
        playerLocked = false
        opponentAnswered = false
        lastPoint = null
        frozenFraction = 1f
        sliderTouched = false
        playerLockTime = null
        questionStart = startedAt
        val current = question
        if (current.kind == DuelQuestionKind.SLIDER) {
            sliderValue = snap(((current.sliderMin ?: 0.0) + (current.sliderMax ?: 100.0)) / 2)
        }
        phase = DuelPhase.ANSWERING
    }

    /** The seconds left, rounded up: warns once each at 3, 2 and 1 while the member has not answered. */
    protected fun warn(elapsed: Long, limit: Int, lastWarned: Int): Int {
        val remaining = ceil((limit - elapsed) / 1000.0).toInt()
        if (remaining !in 1..3 || remaining >= lastWarned || playerLocked) return lastWarned
        DuelHaptics.clock()
        return remaining
    }

    /** The member's answer to the question being played, as it is sent. */
    protected fun currentAnswer(): DuelAnswer {
        val current = question
        val time = min((playerLockTime ?: current.timeLimitMs.toLong()).toInt(), current.timeLimitMs)
        return if (current.kind == DuelQuestionKind.SLIDER) DuelAnswer(v = sliderValue.takeIf { sliderTouched }, t = time)
        else DuelAnswer(c = selectedChoice, t = time)
    }

    private suspend fun play(i: Int) {
        val isTiebreak = i >= questionCount
        open(i, now())
        val current = question
        val limit = current.timeLimitMs
        var opponentTime = opponentAnswer.timeMs.toLong()
        var warned = Int.MAX_VALUE
        while (true) {
            delay(TICK)
            val elapsed = now() - questionStart
            val lockedAt = playerLockTime
            if (lockedAt != null && !opponentAnswered) opponentTime = min(opponentTime, lockedAt + opponentDelay)
            if (!opponentAnswered && elapsed >= min(opponentTime, limit - 100L)) {
                opponentAnswered = true
                DuelHaptics.opponentAnswered()
            }
            if (playerLocked && opponentAnswered) {
                delay(350)
                break
            }
            if (elapsed >= limit) break
            warned = warn(elapsed, limit, warned)
        }
        freezeClock()

        val answer = currentAnswer()
        answers += answer
        val point = if (isTiebreak) {
            playerWon = DuelScoring.playerWinsTiebreak(current, answer, opponentAnswer)
            DuelPoint(playerWon, !playerWon)
        } else DuelScoring.round(current, answer, opponentAnswer)
        // The opponent's script is only known when the server gave it for this question.
        val scripted = if (isTiebreak) match.tiebreakBot else playedBot.getOrNull(i)
        review += DuelReviewEntry(i, current, answer, scripted, point.player, point.opponent, isTiebreak)
        if (!isTiebreak) {
            if (point.player) playerScore++
            if (point.opponent) opponentScore++
            playerMarks = playerMarks.with(i, point.player)
            opponentMarks = opponentMarks.with(i, point.opponent)
        }
        reveal(current, answer, point)
        delay(if (current.kind == DuelQuestionKind.SLIDER) 2_800 else 1_800)
    }

    protected fun reveal(current: DuelQuestion, answer: DuelAnswer, point: DuelPoint) {
        playerLocked = true
        opponentAnswered = true
        lastPoint = point
        phase = DuelPhase.REVEAL
        if (current.kind != DuelQuestionKind.SLIDER) {
            MissedWords.noteDuel(current.question, current.correctIndex?.let { current.options?.getOrNull(it) },
                answer.c != null && answer.c == current.correctIndex)
        }
        if (point.player) DuelHaptics.correct() else DuelHaptics.wrong()
    }

    protected companion object {
        const val TICK = 50L

        fun List<Boolean?>.with(position: Int, value: Boolean): List<Boolean?> =
            mapIndexed { k, mark -> if (k == position) value else mark }
    }
}
