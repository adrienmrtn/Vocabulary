package com.vikstudios.bovary

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.MissedWords
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.ui.practice.EmmaPose
import com.vikstudios.bovary.ui.practice.GameSession
import com.vikstudios.bovary.ui.practice.LevelSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A level and a game played from their first question to their result. */
class PracticeSessionTest {
    private fun word(index: Int) = Word("mot$index", 1 + index % 3, "noun", meaning = "sens $index",
        example = "Voici mot$index dans une phrase.", synonyms = listOf("syn$index", "autre$index"))

    @Before fun fresh() {
        Prefs.clearMemory()
        Catalog.use((0 until 60).map { word(it) })
        UserStore.wipe()
        UserStore.loadAll()
        Lives.reset()
    }

    private fun LevelSession.answer(right: Boolean) {
        val current = question!!
        if (current.kind == LevelKind.MATCH) matched(right)
        else choose(if (right) current.answer else current.options.first { it != current.answer })
        reveal()
    }

    private fun GameSession.answer(right: Boolean) {
        val current = question!!
        if (current.kind == LevelKind.MATCH) matched(right)
        else choose(if (right) current.answer else current.options.first { it != current.answer })
        settle()
    }

    @Test fun aPerfectLevelEarnsItsPointsOnce() {
        val session = LevelSession()
        session.start(1)
        repeat(8) {
            assertEquals(EmmaPose.THINK, session.turn!!.pose)
            session.answer(right = true)
            assertTrue(session.turn!!.revealed)
            session.next()
        }
        assertTrue(session.finished)
        assertEquals(3, session.stars)
        assertEquals(8 * 5 + 20 + 30, session.earned)
        assertEquals(2, LevelStore.current)
        assertEquals(session.earned, Progression.totalPoints)

        session.start(1)
        assertTrue(session.replay)
        repeat(8) { session.answer(right = true); session.next() }
        assertEquals(0, session.earned)
        assertEquals(2, LevelStore.current)
    }

    @Test fun anAnswerCountsOnlyOnce() {
        val session = LevelSession()
        session.start(1)
        session.answer(right = false)
        session.answer(right = true)
        assertEquals(listOf(false), session.results)
        assertEquals(Lives.CAPACITY - 1, Lives.count)
        assertEquals(EmmaPose.KIND, session.turn!!.pose)
    }

    @Test fun aSecondTapOnContinueSkipsNothing() {
        val level = LevelSession()
        level.start(1)
        level.answer(right = true)
        level.next()
        val waiting = level.question
        level.next()
        assertEquals(waiting, level.question)

        val game = GameSession(GameMode.SHUFFLE, null, null)
        game.start()
        game.answer(right = true)
        game.goOn()
        val asked = game.question
        game.goOn()
        assertEquals(asked, game.question)
    }

    @Test fun aLevelWaitsForALifeThenGoesOn() {
        val session = LevelSession()
        session.start(1)
        repeat(Lives.CAPACITY - 1) { session.answer(right = false); session.next() }
        assertFalse(session.outOfLives)
        session.answer(right = false)
        assertFalse("the answer is read first", session.outOfLives)
        session.next()
        assertTrue(session.outOfLives)
        Lives.gain(1, "lesson")
        session.refilled()
        assertFalse(session.outOfLives)
        assertEquals(Lives.CAPACITY, session.results.size)
        assertNull("the next question waits", session.turn!!.picked)
    }

    @Test fun aSprintEndsAfterItsQuestions() {
        val session = GameSession(GameMode.SPRINT, null, null)
        session.start()
        val limit = session.questionLimit!!
        repeat(limit) { index ->
            assertFalse(session.finished)
            session.answer(right = index > 0)
            session.goOn()
        }
        assertTrue(session.finished)
        assertEquals(limit - 1, session.correct)
        assertEquals(limit - 1, ReviewStore.best(GameMode.SPRINT.id))
        assertFalse("a first score is no record", session.newBest)
        assertTrue(session.missed.isNotEmpty())
    }

    @Test fun theClockStopsWhileAnAnswerIsRead() {
        val session = GameSession(GameMode.RUSH, null, null)
        session.start()
        session.tick(20.0)
        session.choose(session.question!!.answer)
        session.tick(20.0)
        assertEquals(20.0, session.elapsed, 0.001)
        session.settle()
        assertNull("the next question comes at once", session.turn!!.picked)
        session.tick(40.0)
        assertTrue(session.finished)
        assertEquals(1, session.correct)
    }

    @Test fun theWarmUpForgivesAFewSlips() {
        val session = GameSession(GameMode.WARMUP, null, null)
        session.start()
        repeat(GameMode.WARMUP_SLIPS) {
            assertFalse(session.finished)
            session.answer(right = false)
        }
        assertTrue(session.finished)
    }

    @Test fun aSmallTopicAsksEachOfItsWordsOnce() {
        val session = GameSession(GameMode.SHUFFLE, "Cuisine", (0 until 5).map { word(it) })
        session.start()
        assertTrue(session.playable)
        assertEquals(5, session.questionLimit)
    }

    @Test fun missedWordsLeaveTheirListAsTheyAreFound() {
        val empty = GameSession(GameMode.MISSED, null, null)
        empty.start()
        assertFalse(empty.playable)
        ReviewStore.record("mot1", false)
        val session = GameSession(GameMode.MISSED, null, null)
        session.start()
        assertTrue(session.playable)
        while (!session.finished) { session.answer(right = true); session.goOn() }
        assertTrue(MissedWords.lemmas.isEmpty())
    }

    @Test fun aLessonReadAgainStillCounts() {
        val before = LessonProgress.finishes
        LessonProgress.markRead("lesson")
        LessonProgress.markRead("lesson")
        assertEquals(before + 2, LessonProgress.finishes)
    }
}
