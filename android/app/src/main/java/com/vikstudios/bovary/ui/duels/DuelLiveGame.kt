package com.vikstudios.bovary.ui.duels

import com.vikstudios.bovary.data.duels.DuelAnswer
import com.vikstudios.bovary.data.duels.DuelBotAnswer
import com.vikstudios.bovary.data.duels.DuelFriendState
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.DuelReviewEntry
import com.vikstudios.bovary.data.duels.DuelRoundKind
import com.vikstudios.bovary.data.duels.DuelRoundPlan
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.min

/** What a game between friends asks the server. */
interface DuelLiveCalls {
    suspend fun state(matchId: String): DuelFriendState
    suspend fun answer(matchId: String, index: Int, answer: DuelAnswer): DuelFriendState
    suspend fun pick(matchId: String, round: Int, subject: String): DuelFriendState

    object Server : DuelLiveCalls {
        override suspend fun state(matchId: String) = DuelLiveService.state(matchId)
        override suspend fun answer(matchId: String, index: Int, answer: DuelAnswer) =
            DuelLiveService.answer(matchId, index, answer)
        override suspend fun pick(matchId: String, round: Int, subject: String) = DuelLiveService.pick(matchId, round, subject)
    }
}

/**
 * A game between friends: no script, both answer at the same time and the
 * server keeps the clock. The model sends it each answer, asks it for news
 * several times a second and follows what it says: the friend has answered,
 * the question is closed (with their answer and the points of each), the next
 * one starts in so many milliseconds.
 */
class DuelLiveGame(
    match: DuelMatch,
    /** When the first question starts for both players, on the game's clock. */
    private val startsAt: Long,
    private val server: DuelLiveCalls = DuelLiveCalls.Server,
    now: () -> Long = ::duelNow,
) : DuelGameModel(match, now) {
    private class Pending(val index: Int, val answer: DuelAnswer)
    private class PendingPick(val round: Int, val subject: String)

    /** The scope of the game while it is played, for what a tap sends at once. */
    private var scope: CoroutineScope? = null
    private var state: DuelFriendState? = null
    private var stateAt = 0L

    /** The friend's answers to the questions closed, as the screen shows them. */
    private val theirAnswers = mutableMapOf<Int, DuelBotAnswer>()

    /** What the server has not received yet. */
    private var unsent: Pending? = null
    private var unsentPick: PendingPick? = null
    private var refreshing = false

    /** Something came up during an exchange: another one follows at once. */
    private var refreshAgain = false

    override val isFriendly: Boolean get() = true

    override val opponentAnswer: DuelBotAnswer
        get() = theirAnswers[index] ?: DuelBotAnswer(false, timeMs = question.timeLimitMs)

    override fun pickSubject(subject: String): Boolean {
        val round = roundIntro?.number ?: return false
        if (!super.pickSubject(subject)) return false
        unsentPick = PendingPick(round, subject)
        refreshSoon()
        return true
    }

    override fun lockPlayer() {
        super.lockPlayer()
        sendAnswer()
    }

    private fun sendAnswer() {
        unsent = Pending(index, currentAnswer())
        refreshSoon()
    }

    private fun refreshSoon() {
        scope?.launch { refresh() }
    }

    /**
     * An exchange with the server: what it has not received, else the state of the game.
     * A failure (network) is simply tried again at the next turn.
     */
    private suspend fun refresh() {
        if (refreshing) {
            refreshAgain = true
            return
        }
        refreshing = true
        try {
            do {
                refreshAgain = false
                // Five seconds at most: a request that never returns must not freeze the game.
                state = withTimeoutOrNull(5_000) { exchange() } ?: break
                stateAt = now()
            } while (refreshAgain)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        } finally {
            refreshing = false
        }
    }

    private suspend fun exchange(): DuelFriendState {
        val pick = unsentPick
        if (pick != null) {
            return server.pick(match.matchId, pick.round, pick.subject).also {
                if (unsentPick === pick) unsentPick = null
            }
        }
        val answer = unsent ?: return server.state(match.matchId)
        return server.answer(match.matchId, answer.index, answer.answer).also { if (unsent === answer) unsent = null }
    }

    override suspend fun run() = coroutineScope {
        scope = this
        val poller = launch {
            while (true) {
                refresh()
                delay(700)
            }
        }
        try {
            playAll()
        } finally {
            scope = null
            poller.cancel()
        }
    }

    private suspend fun playAll() {
        var i = 0
        var start = startsAt
        while (true) {
            // A new round begins: its announcement fills the time before it.
            if (i in 1 until questionCount && i % DuelMatch.QUESTIONS_PER_ROUND == 0 && i >= playedQuestions.size) {
                start = announce(match.rounds[i / DuelMatch.QUESTIONS_PER_ROUND], i, start)
            }
            // The question starts at the same moment for both players.
            while (now() < start) delay(TICK)
            resolve(i)
            val closed = play(i, start)
            if (closed.finished) {
                playerWon = closed.won ?: false
                isDraw = closed.draw
                delay(if (question.kind == DuelQuestionKind.SLIDER) 3_000 else 2_200)
                phase = DuelPhase.FINISHED
                return
            }
            val next = max(closed.index, i + 1)
            start = stateAt + closed.questionStartsInMs
            if (next >= questionCount && !isSuddenDeath) {
                // Level after the last question: the announcement, then the deciding one.
                delay(2_400)
                announceSuddenDeath()
            }
            i = next
        }
    }

    /**
     * Announces a round until its first question starts. The one who picks has until 1.5 s
     * before; the other sees the subject as soon as the server knows it. Returns when the
     * round starts: sooner than planned when the server moves it forward once picked.
     */
    private suspend fun announce(plan: DuelRoundPlan, firstIndex: Int, plannedStart: Long): Long {
        // Late on the server (network lost): no announcement, the game catches up.
        if (plan.kind == DuelRoundKind.MIXED || plannedStart - now() <= 2_500) return plannedStart
        // The answers of the last question stay a moment.
        delay(2_000)
        var start = plannedStart
        val mine = plan.isMyPick
        val offered = if (mine) plan.options.orEmpty().map { it.subject } else emptyList()
        show(DuelRoundIntro(plan.number, plan.kind, mine, offered, opensAt = now(), deadline = if (mine) start - 1_500 else null))
        while (now() < start) {
            delay(TICK)
            if (plan.kind != DuelRoundKind.PICK) continue
            val intro = roundIntro ?: continue
            val latest = state
            val chosen = latest?.picks?.get(plan.number.toString())
            if (chosen != null && intro.chosen != chosen) {
                roundIntro = intro.copy(chosen = chosen)
                if (!mine) DuelHaptics.opponentAnswered()
            } else if (mine && intro.chosen == null && intro.deadline != null && now() >= intro.deadline) {
                // Not picked in time: the first subject offered, the one the server keeps.
                roundIntro = intro.copy(chosen = offered.firstOrNull())
            }
            if (chosen != null && latest.index == firstIndex) {
                val serverStart = stateAt + latest.questionStartsInMs
                // A second of margin: the difference between two measures is not an advance.
                if (serverStart < start - 1_000) start = serverStart
            }
        }
        return start
    }

    /**
     * Sets the questions of the rounds up to question `i` (several at once after the network
     * was lost). For a round to pick, waits for the server to give the subject.
     */
    private suspend fun resolve(i: Int) {
        while (i < questionCount && playedQuestions.size <= i) {
            val plan = match.rounds[min(playedQuestions.size / DuelMatch.QUESTIONS_PER_ROUND, match.rounds.lastIndex)]
            var questions = plan.questions.orEmpty()
            if (plan.kind == DuelRoundKind.PICK) {
                var subject = state?.picks?.get(plan.number.toString())
                while (subject == null) {
                    // Without a pick, the server only sets the subject as the round starts: it is
                    // asked at once rather than at the next turn.
                    refresh()
                    delay(TICK)
                    subject = state?.picks?.get(plan.number.toString())
                }
                val offered = plan.options.orEmpty()
                questions = (offered.firstOrNull { it.subject == subject } ?: offered.firstOrNull())?.questions.orEmpty()
                roundSubjects[plan.number] = subject
            }
            check(questions.isNotEmpty()) { "A round without questions" }
            playedQuestions += questions
        }
    }

    /** Plays a question until the server closes it; returns the state received then. */
    private suspend fun play(i: Int, startedAt: Long): DuelFriendState {
        open(i, startedAt)
        val current = question
        val limit = current.timeLimitMs
        var warned = Int.MAX_VALUE
        var closed: DuelFriendState? = null
        while (closed == null) {
            delay(TICK)
            val elapsed = now() - questionStart
            val latest = state
            if (latest != null) {
                opponentLeft = latest.opponentLeft
                if (latest.resolved > i || latest.finished) {
                    closed = latest
                    continue
                }
                if (latest.index == i && latest.opponentAnswered && !opponentAnswered) {
                    opponentAnswered = true
                    DuelHaptics.opponentAnswered()
                }
            }
            if (elapsed >= limit && !playerLocked) {
                // Time is up: the server is told, so the friend does not wait.
                playerLocked = true
                playerLockTime = limit.toLong()
                sendAnswer()
            }
            warned = warn(elapsed, limit, warned)
        }
        freezeClock()
        close(i, current, closed)
        return closed
    }

    /** The friend's answer and the points of each come from the server, which decides. */
    private fun close(i: Int, current: DuelQuestion, closed: DuelFriendState) {
        val mine = currentAnswer()
        answers += mine
        // The questions closed while the network was lost were not played here: they enter the
        // review without an answer from the member, with the friend's.
        while (review.size < min(i, playedQuestions.size)) review += entry(review.size, playedQuestions[review.size], null, closed)
        val entry = entry(i, current, mine, closed)
        review += entry
        entry.theirs?.let { theirAnswers[i] = it }
        if (i < questionCount) {
            playerScore = closed.myScore
            opponentScore = closed.opponentScore
            playerMarks = playerMarks.filled(closed.myPoints, closed.resolved)
            opponentMarks = opponentMarks.filled(closed.opponentPoints, closed.resolved)
        }
        reveal(current, mine, DuelPoint(entry.playerPoint, entry.opponentPoint))
    }

    private fun List<Boolean?>.filled(points: List<Boolean>, resolved: Int): List<Boolean?> =
        mapIndexed { k, mark -> if (k < resolved) points.getOrNull(k) ?: mark else mark }

    /** A closed question, as the server reports it. */
    private fun entry(k: Int, question: DuelQuestion, mine: DuelAnswer?, closed: DuelFriendState): DuelReviewEntry {
        val theirPoint = closed.opponentPoints.getOrElse(k) { false }
        val theirs = closed.opponentAnswers.getOrNull(k)?.let { DuelBotAnswer(theirPoint, it.c, it.v, it.t) }
        return DuelReviewEntry(k, question, mine, theirs, closed.myPoints.getOrElse(k) { false }, theirPoint, k >= questionCount)
    }
}
