package com.vikstudios.bovary

import com.vikstudios.bovary.data.duels.DuelAdvice
import com.vikstudios.bovary.data.duels.DuelAnswer
import com.vikstudios.bovary.data.duels.DuelBotAnswer
import com.vikstudios.bovary.data.duels.DuelFriendState
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelOpponent
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.DuelReviewStore
import com.vikstudios.bovary.data.duels.DuelRoundKind
import com.vikstudios.bovary.data.duels.DuelRoundOption
import com.vikstudios.bovary.data.duels.DuelRoundPlan
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.PendingFinish
import com.vikstudios.bovary.ui.duels.DuelGameModel
import com.vikstudios.bovary.ui.duels.DuelLiveCalls
import com.vikstudios.bovary.ui.duels.DuelLiveGame
import com.vikstudios.bovary.ui.duels.DuelPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

/** Whole games played on a virtual clock, ranked and between friends. */
@OptIn(ExperimentalCoroutinesApi::class)
class DuelGameTest {
    private val rival = DuelOpponent("friend", "rival", "FR", null, 100, 1)

    private fun question(id: String, subject: String = "meanings") =
        DuelQuestion(id, DuelQuestionKind.MCQ, subject, question = id, options = listOf("a", "b", "c"), correctIndex = 1, timeLimitMs = 10_000)

    private fun five(id: String, subject: String = "meanings") = List(5) { question("$id$it", subject) }

    private fun bot(right: Int) = List(5) { DuelBotAnswer(it < right, choice = if (it < right) 1 else 0, timeMs = 3_000) }

    private val slider = DuelQuestion("last", DuelQuestionKind.SLIDER, question = "year", sliderMin = 1800.0, sliderMax = 1900.0,
        sliderStep = 1.0, correctValue = 1849.0, timeLimitMs = 20_000)

    private fun match(botRight: Int, live: Boolean = false, leavesAfter: Int? = null): DuelMatch {
        val script = bot(botRight).takeIf { !live }
        val options = listOf("quotes", "speeches").map { DuelRoundOption(it, five(it, it), script) }
        return DuelMatch("m-1", rival, listOf(
            DuelRoundPlan(1, DuelRoundKind.MIXED, questions = five("mixed"), bot = script),
            DuelRoundPlan(2, DuelRoundKind.PICK, "me", options = options),
            DuelRoundPlan(3, DuelRoundKind.PICK, "opponent", subject = "expressions".takeIf { !live },
                questions = five("theirs").takeIf { !live }, bot = script, options = options.takeIf { live }),
            DuelRoundPlan(4, DuelRoundKind.SPRINT, questions = five("sprint"), bot = script),
        ), slider, DuelBotAnswer(false, value = 1840.0, timeMs = 5_000).takeIf { !live }, 0, leavesAfter)
    }

    /** Answers as a member would: `right` tells which questions are answered well. */
    private suspend fun play(game: DuelGameModel, pick: String? = null, right: (Int) -> Boolean) {
        while (game.phase != DuelPhase.FINISHED) {
            if (game.phase == DuelPhase.ROUND_INTRO && pick != null) game.pickSubject(pick)
            if (game.phase == DuelPhase.ANSWERING && !game.playerLocked) {
                if (game.question.kind == DuelQuestionKind.SLIDER) {
                    game.setSlider(1848.6)
                    game.lockSlider()
                } else {
                    game.choose(if (right(game.index)) 1 else 0)
                }
            }
            delay(200)
        }
    }

    private fun TestScope.ranked(botRight: Int, leavesAfter: Int? = null) = DuelGameModel(match(botRight, leavesAfter = leavesAfter)) { currentTime }

    @Test fun aRankedGameWithTheSubjectPicked() = runTest {
        val game = ranked(botRight = 2)
        launch { game.run() }
        play(game, pick = "speeches") { it % 5 < 4 }
        val summary = game.summary
        assertEquals(16, summary.playerScore)
        assertEquals(8, summary.opponentScore)
        assertTrue(summary.won)
        assertFalse(summary.tiebreak)
        assertEquals("speeches", summary.pick)
        assertEquals(20, summary.answers.size)
        assertEquals("speeches", summary.review[5].question.subject)
        assertEquals(listOf(true, true, true, true, false), game.playerMarks.take(5))
    }

    @Test fun withoutAPickTheFirstSubjectIsKept() = runTest {
        val game = ranked(botRight = 5)
        launch { game.run() }
        play(game) { false }
        assertEquals("quotes", game.summary.pick)
        assertFalse(game.summary.won)
        assertEquals(20, game.summary.opponentScore)
    }

    @Test fun levelScoresAreDecidedByOneQuestion() = runTest {
        val game = ranked(botRight = 3)
        launch { game.run() }
        play(game) { it % 5 < 3 }
        val summary = game.summary
        assertEquals(summary.playerScore, summary.opponentScore)
        assertTrue(summary.tiebreak && summary.won)
        assertEquals(1849.0, summary.answers.last().v)
        assertEquals(21, summary.answers.size)
        assertTrue(summary.review.last().isTiebreak)
    }

    @Test fun anOpponentWhoDisconnectsLosesByForfeit() = runTest {
        val game = ranked(botRight = 5, leavesAfter = 3)
        launch { game.run() }
        play(game) { false }
        assertTrue(game.summary.forfeit && game.summary.won)
        assertEquals(3, game.summary.answers.size)
    }

    @Test fun timeRunsOutWithoutAnAnswer() = runTest {
        val game = ranked(botRight = 0, leavesAfter = 1)
        game.run()
        assertEquals(DuelAnswer(t = 10_000), game.summary.answers.single())
        assertFalse(game.summary.review.single().iAnswered)
    }

    /** The server of a game between friends: the friend answers right after 2 s, and picks "speeches". */
    private inner class Server(private val clock: () -> Long, start: Long) : DuelLiveCalls {
        private var index = 0
        private var startedAt = start
        private var mine: DuelAnswer? = null
        private val myPoints = mutableListOf<Boolean>()
        private val picks = mutableMapOf<String, String>()
        var failures = 0

        private fun advance(): DuelFriendState {
            val elapsed = clock() - startedAt
            if (index < 20 && mine != null && elapsed >= 2_000) {
                myPoints += mine?.c == 1
                mine = null
                index++
                startedAt = clock() + if (index % 5 == 0) 12_000 else 2_000
                if (index == 10) picks["3"] = "speeches"
            }
            if (index == 5 && clock() >= startedAt) picks.putIfAbsent("2", "quotes")
            val done = index == 20
            return DuelFriendState("m-1", done, index, index, (startedAt - clock()).toInt(), myPoints.count { it }, index,
                mine != null, elapsed >= 2_000, List(index) { DuelAnswer(c = 1, t = 2_000) }, myPoints.toList(), List(index) { true },
                false, picks.toMap(), false, if (done) myPoints.all { it } else null, false)
        }

        private suspend fun <T> network(reply: () -> T): T {
            delay(80)
            // One exchange in seven is lost.
            if (++failures % 7 == 0) throw IOException("offline")
            return reply()
        }

        override suspend fun state(matchId: String) = network { advance() }

        override suspend fun answer(matchId: String, index: Int, answer: DuelAnswer) = network {
            if (index == this.index) mine = answer
            advance()
        }

        override suspend fun pick(matchId: String, round: Int, subject: String) = network {
            picks[round.toString()] = subject
            advance()
        }
    }

    @Test fun aGameBetweenFriendsFollowsTheServer() = runTest {
        val game = DuelLiveGame(match(0, live = true), startsAt = 3_000, server = Server({ currentTime }, 3_000)) { currentTime }
        launch { game.run() }
        play(game, pick = "quotes") { it % 4 != 0 }
        val summary = game.summary
        assertTrue(summary.friendly)
        assertFalse(summary.won)
        assertEquals(15, summary.playerScore)
        assertEquals(20, summary.opponentScore)
        assertEquals("quotes", summary.pick)
        assertEquals("speeches", summary.review[10].question.subject)
        assertEquals(20, summary.review.size)
        assertTrue(summary.review.all { it.theyAnswered && it.opponentPoint })
    }

    @Test fun theEndOfAGameIsSentWithoutAnEmptyPick() {
        val pending = PendingFinish("u", "m-1", listOf(DuelAnswer(c = 2, t = 900), DuelAnswer(t = 10_000)), abandoned = false)
        assertEquals("""{"p_match_id":"m-1","p_answers":[{"c":2,"t":900},{"t":10000}],"p_abandoned":false}""", pending.parameters.toString())
        assertTrue(pending.copy(pick = "quotes").parameters.toString().endsWith(""""p_pick":"quotes"}"""))
    }

    @Test fun onlyAMissingFunctionFallsBackToTheOlderOne() {
        assertTrue(DuelService.isUnknownFunction(IllegalStateException("Could not find the function public.duel_start_match_v3")))
        assertFalse(DuelService.isUnknownFunction(IOException("timeout")))
    }

    @Test fun theLastDuelsAreKeptAndSayWhatToStudy() = runTest {
        val folder = File.createTempFile("duels", "").also { it.delete() }
        DuelReviewStore.folderOverride = folder
        try {
            val game = ranked(botRight = 0)
            launch { game.run() }
            play(game, pick = "speeches") { it >= 5 }
            repeat(14) { DuelReviewStore.save("m-$it", game.summary.review) }
            assertEquals(12, folder.listFiles().orEmpty().size)
            DuelReviewStore.save("../m", game.summary.review)
            assertFalse(DuelReviewStore.has("../m"))
            DuelReviewStore.save("abc", game.summary.review)
            assertEquals(game.summary.review, DuelReviewStore.entries("abc"))
            val advice = DuelAdvice(DuelReviewStore.entries("abc"))
            assertEquals(listOf(DuelAdvice.Score("Words", 10, 15), DuelAdvice.Score("Speeches", 5, 5)), advice.scores)
            assertTrue(advice.items.isEmpty())
            DuelReviewStore.clear()
            assertFalse(DuelReviewStore.has("abc"))
        } finally {
            DuelReviewStore.folderOverride = null
            folder.deleteRecursively()
        }
        assertNull(DuelReviewStore.entries("abc").firstOrNull())
    }
}
