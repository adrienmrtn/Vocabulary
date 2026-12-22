package com.vikstudios.bovary

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.CuriosityCatalog
import com.vikstudios.bovary.data.CuriosityProgress
import com.vikstudios.bovary.data.DailyChallenge
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.FreeAllowance
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelQuestions
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.MissedWords
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.StreakFreeze
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserState
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** What a member earns and keeps on the device: points, medals, league, levels, lives, the day's allowance. */
class HabitTest {
    private fun word(index: Int, level: Int = 1 + index % 3) = Word("mot$index", level, "noun", meaning = "sens $index",
        example = "Voici mot$index dans une phrase.", synonyms = listOf("syn$index", "autre$index"))

    @Before fun fresh() {
        Prefs.clearMemory()
        Catalog.use((0 until 60).map { word(it) })
        UserStore.wipe()
        UserStore.loadAll()
    }

    @Test fun pointsAddUpToTheDaysGoal() {
        Progression.chooseGoal(50)
        UserStore.markSeen("mot1")
        assertEquals(10, Progression.todayPoints)
        Progression.add(39, "test")
        assertFalse(Progression.goalReachedToday)
        Progression.add(1, "test")
        assertTrue(Progression.goalReachedToday)
        assertEquals(listOf(Days.today().toString()), Progression.goalDays)
        assertEquals(50, Progression.totalPoints)
        Progression.load()
        assertEquals("kept on the device", 50, Progression.totalPoints)
        assertEquals("Novice", Progression.rank.name)
        assertEquals(0.25f, Progression.rankFraction, 0.001f)
    }

    @Test fun aFreezeCoversAMissedDay() {
        val today = Days.today()
        val days = listOf(today.minusDays(3), today.minusDays(2), today).map { it.toString() }
        UserStore.adopt(UserState(activityDays = days))
        assertEquals(4, UserStore.streak)
        assertTrue(UserStore.wasActive(today.minusDays(1)))
        assertEquals(0, StreakFreeze.available)
    }

    @Test fun twoMissedDaysNeedTwoFreezes() {
        val today = Days.today()
        UserStore.adopt(UserState(activityDays = listOf(today.minusDays(3), today).map { it.toString() }))
        assertEquals(1, UserStore.streak)
        assertEquals(1, StreakFreeze.available)
    }

    @Test fun theChallengeIsTheSameAllDay() {
        val five = DailyChallenge.pick(Catalog.all, "2026-12-22")
        assertEquals(5, five.toSet().size)
        assertTrue(five.all { it.level >= 2 })
        assertEquals(five, DailyChallenge.pick(Catalog.all.reversed(), "2026-12-22"))
        assertNotEquals(five, DailyChallenge.pick(Catalog.all, "2026-12-23"))
        assertFalse(DailyChallenge.doneToday)
        DailyChallenge.markDone()
        DailyChallenge.markDone()
        assertTrue(DailyChallenge.doneToday)
        assertEquals(1, DailyChallenge.days)
    }

    @Test fun medalsAlreadyDeservedAreGivenQuietly() {
        Rewards.check(hour = 12)
        UserStore.toggleFavorite("mot1")
        assertTrue("favorite" in Rewards.earned)
        while (Rewards.announcing != null) Rewards.dismiss()
        UserStore.markSeen("mot1")
        Rewards.check(hour = 12)
        assertEquals("first_word", Rewards.announcing?.id)
        Rewards.dismiss()
        assertNull(Rewards.announcing)
        assertEquals(21, Rewards.medals.size)
    }

    @Test fun aLeagueWeekAlwaysShowsTheSameReaders() {
        val rivals = League.rivals("2026-52", 1)
        assertEquals(19, rivals.map { it.name }.toSet().size)
        assertEquals(rivals, League.rivals("2026-52", 1))
        assertNotEquals(rivals, League.rivals("2026-51", 1))
        assertTrue(rivals.all { it.total in 490 * 0.25..490 * 2.36 })
        assertEquals("2026-1", League.weekKey(LocalDate.of(2026, 1, 1)))
        assertEquals("2025-1", League.weekKey(LocalDate.of(2024, 12, 30)))
        assertEquals(20, League.standings.size)
    }

    @Test fun aNewWeekSettlesTheOneThatEnded() {
        League.outcome = null
        League.load()
        Prefs.putString("leagueWeek", "2020-1")
        Prefs.putInt("leagueSnapshot", 100_000)
        League.refresh()
        assertEquals(League.Outcome(1, 0, 1), League.outcome)
        assertEquals(1, League.tier)
        assertTrue(League.promotedOnce)
        League.outcome = null
        League.refresh()
        assertNull(League.outcome)
    }

    @Test fun aLevelOpensTheNextAndKeepsItsBestStars() {
        LevelStore.complete(1, 2)
        LevelStore.complete(1, 1)
        assertEquals(2, LevelStore.current)
        assertEquals(2, LevelStore.stars(1))
        LevelStore.load()
        assertEquals(2, LevelStore.totalStars)
        assertEquals(listOf(3, 2, 2, 1), listOf(0, 1, 2, 3).map { LevelStore.starsFor(it) })
        assertEquals("First steps", LevelStore.stage(5).name)
        assertEquals("Mastery", LevelStore.stage(80).name)
        assertEquals(listOf(1), LevelStore.wordLevels(1))
        assertEquals(listOf(2, 3), LevelStore.wordLevels(25))
    }

    @Test fun everyQuestionHoldsItsAnswerOnce() {
        repeat(20) { round ->
            val questions = LevelStore.makeQuestions(1 + round * 2)
            assertEquals(8, questions.size)
            assertEquals(LevelKind.GUESS, questions.first().kind)
            questions.forEach { question ->
                if (question.kind == LevelKind.MATCH) assertEquals(4, question.pairs.toSet().size)
                else {
                    assertEquals(question.toString(), 1, question.options.count { it == question.answer })
                    assertEquals(question.options.size, question.options.toSet().size)
                }
            }
        }
        val better = LevelQuestions.make(LevelKind.SAY_BETTER, word(3), 3)
        assertTrue("syn3" in better.prompt && "mot3" !in better.prompt)
        assertEquals("Voici _______ dans une phrase.", LevelQuestions.blanked(word(3).example, word(3)))
        assertNull("part of a longer word", LevelQuestions.blanked("un trimot30", Word("mot3")))
        assertTrue(GameMode.playableExercises.none { it == GameMode.QUOTES })
    }

    @Test fun livesComeBackWithTime() {
        val start = System.currentTimeMillis()
        Lives.reset()
        repeat(2) { Lives.lose(start) }
        assertEquals(3, Lives.count)
        Lives.refresh(start + Lives.REFILL_MS + 1)
        assertEquals(4, Lives.count)
        assertEquals(Lives.REFILL_MS - 1, Lives.nextIn(start + Lives.REFILL_MS + 1))
        Lives.gain(source = "test")
        assertEquals(5, Lives.count)
        assertNull(Lives.nextIn())
    }

    @Test fun aMissedWordStaysUntilAnsweredRight() {
        ReviewStore.record("mot1", false)
        ReviewStore.record("mot2", false)
        assertEquals(listOf("mot2", "mot1"), MissedWords.lemmas)
        ReviewStore.record("mot1", true)
        assertEquals(listOf("mot2"), MissedWords.lemmas)
        MissedWords.noteDuel("mot5", null, correct = false)
        assertEquals(listOf("mot5", "mot2"), MissedWords.words.map { it.text })
    }

    @Test fun reviewWaitsForTheBoxToRest() {
        val today = Days.today()
        ReviewStore.record("mot1", true)
        ReviewStore.record("mot2", false)
        assertEquals(listOf("mot2"), ReviewStore.due(today).map { it.text })
        assertEquals(setOf("mot1", "mot2"), ReviewStore.due(today.plusDays(4)).map { it.text }.toSet())
    }

    @Test fun oneCourseTwoWordsAndFifteenPagesADay() {
        val course = FreeAllowance.Kind.COURSE
        val word = FreeAllowance.Kind.WORD
        assertTrue(FreeAllowance.open(course, "a", read = false))
        assertTrue("open again the same day", FreeAllowance.open(course, "a", read = false))
        assertFalse(FreeAllowance.open(course, "b", read = false))
        assertTrue("read before", FreeAllowance.open(course, "b", read = true))
        assertTrue(FreeAllowance.open(word, "a", read = false))
        assertTrue(FreeAllowance.open(word, "b", read = false))
        assertFalse(FreeAllowance.open(word, "c", read = false))
        val ids = (1..40).map { "p$it" }
        assertEquals(15, FreeAllowance.open(ids))
        ids.take(10).forEach { FreeAllowance.reached(it) }
        assertEquals(15, FreeAllowance.open(ids))
        assertEquals("pages of another feed count too", 5, FreeAllowance.open(ids.drop(20)))
        val evening = ZonedDateTime.of(2026, 12, 22, 20, 48, 0, 0, ZoneId.of("Europe/Paris"))
        assertEquals(192, FreeAllowance.minutesToMidnight(evening))
        assertEquals(1, FreeAllowance.minutesToMidnight(evening.withHour(23).withMinute(59).withSecond(50)))
    }

    @Test fun unreadQuestionsOfTheRightLevelComeFirst() {
        val answer = listOf(Idiom.Chapter("t", "x"))
        CuriosityCatalog.use(Translations.language.code, (1..6).map { Curiosity("c$it", "?", level = 1 + it % 3, answer = answer) })
        CuriosityProgress.markRead("c1")
        val order = CuriosityCatalog.today(6, level = 2, day = 3)
        assertEquals("c4", order.first().id)
        assertEquals("c1", order.last().id)
        assertEquals(6, order.size)
        val parsed = CuriosityCatalog.parse("""[{"id":"a","question":"?","answer":[{"title":"t","text":"x"}]},{"id":3},{"id":"b","question":"?","answer":[]}]""")
        assertEquals(listOf("a"), parsed.map { it.id })
    }

    @Test fun theBookmarkUsesOneCollection() {
        UserStore.toggleSaved("mot1")
        UserStore.toggleSaved("mot2")
        assertEquals(listOf("mot2", "mot1"), UserStore.state.collections.single().words)
        UserStore.toggleSaved("mot1")
        assertFalse(UserStore.isSaved("mot1"))
    }

    @Test fun erasingForgetsEverything() {
        LevelStore.complete(1, 3)
        Progression.add(20, "test")
        ReviewStore.record("mot1", false)
        CuriosityProgress.toggleLiked("c")
        UserStore.toggleFavorite("mot1")
        Rewards.check()
        Rewards.noteShare()
        League.add(50)
        DailyChallenge.markDone()
        assertTrue(Rewards.earned.isNotEmpty())
        UserStore.wipe()
        assertTrue(Rewards.earned.isEmpty())
        assertEquals(0, League.myPoints)
        assertEquals(0, DailyChallenge.days)
        assertEquals(1, StreakFreeze.available)
        assertEquals(1, LevelStore.current)
        assertEquals(0, Progression.totalPoints)
        assertTrue(MissedWords.lemmas.isEmpty())
        assertTrue(CuriosityProgress.liked.isEmpty())
    }
}
