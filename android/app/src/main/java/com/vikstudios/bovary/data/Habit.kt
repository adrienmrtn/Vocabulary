package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// The daily habit (`Habit.swift`): points (XP) for what the member really does,
// a goal for the day, a streak that one missed day does not break and a
// challenge a day. Computed from what the app already records, kept on the device.

/** The day an instant written in the history falls on, here. */
internal fun localDay(stamp: String): LocalDate? =
    runCatching { Instant.parse(stamp).atZone(ZoneId.systemDefault()).toLocalDate() }.getOrNull()

/** The member's points: ten for each word read, more for lessons, levels, games and duels. */
object Progression {
    data class Goal(val points: Int, val name: String, val detail: String)

    /** The goals a member can choose, in points a day. */
    val goals = listOf(
        Goal(30, "Relaxed", "About 3 minutes a day"),
        Goal(50, "Regular", "About 5 minutes a day"),
        Goal(100, "Serious", "About 10 minutes a day"),
        Goal(150, "Intense", "15 minutes or more a day"),
    )

    const val PER_WORD_READ = 10

    private const val LEDGER_KEY = "xpLedger"
    private const val GOAL_KEY = "xpDailyGoal"
    private const val GOAL_DAYS_KEY = "xpGoalDays"

    /** Points earned each day outside reading words, which the history already counts. */
    private var ledger by mutableStateOf<Map<String, Int>>(emptyMap())
    var goal by mutableIntStateOf(50)
        private set

    /** The days the goal was reached. */
    var goalDays by mutableStateOf<List<String>>(emptyList())
        private set

    fun load() {
        ledger = Prefs.intMap(LEDGER_KEY)
        goal = Prefs.int(GOAL_KEY, 0).takeIf { it > 0 } ?: 50
        goalDays = Prefs.list(GOAL_DAYS_KEY)
    }

    private val today: String get() = Days.today().toString()

    /** Points for something done: a lesson, a level, a game, a duel. `source` is for the analytics. */
    fun add(points: Int, source: String) {
        if (points <= 0) return
        val before = todayPoints
        ledger = ledger + (today to (ledger[today] ?: 0) + points)
        Prefs.putIntMap(LEDGER_KEY, ledger)
        Analytics.track("xp_earned", mapOf("points" to points, "source" to source, "today" to todayPoints, "goal" to goal))
        if (before < goal && todayPoints >= goal) Analytics.track("daily_goal_reached", mapOf("goal" to goal))
        noteGoal()
        UserStore.markActive()
    }

    fun chooseGoal(points: Int) {
        goal = points
        Prefs.putInt(GOAL_KEY, points)
        Analytics.track("daily_goal_set", mapOf("goal" to points))
        noteGoal()
    }

    val todayPoints: Int get() = pointsOn(Days.today())

    private fun pointsOn(day: LocalDate): Int =
        (ledger[day.toString()] ?: 0) + UserStore.state.history.count { localDay(it.seenAt) == day } * PER_WORD_READ

    /** The points of each of the last [count] days, today's last. */
    fun lastDays(count: Int): List<Int> {
        val today = Days.today()
        return (count - 1 downTo 0).map { pointsOn(today.minusDays(it.toLong())) }
    }

    /** From 0 to 1. */
    val todayFraction: Float get() = (todayPoints.toFloat() / maxOf(goal, 1)).coerceAtMost(1f)

    val goalReachedToday: Boolean get() = todayPoints >= goal

    /** Every point ever earned: what the rank is read from. */
    val totalPoints: Int get() = ledger.values.sum() + UserStore.state.history.size * PER_WORD_READ

    /** Remembers that today's goal is reached: a word read can reach it too. */
    fun noteGoal() {
        val day = today
        if (!goalReachedToday || day in goalDays) return
        goalDays = goalDays + day
        Prefs.putList(GOAL_DAYS_KEY, goalDays)
        Rewards.check()
    }

    fun reset() {
        ledger = emptyMap()
        goalDays = emptyList()
        Prefs.remove(LEDGER_KEY)
        Prefs.remove(GOAL_DAYS_KEY)
    }

    data class Rank(val name: String, val floor: Int, val art: String)

    val ranks = listOf(
        Rank("Novice", 0, "rank_1"),
        Rank("Reader", 200, "rank_2"),
        Rank("Lettered", 1500, "rank_3"),
        Rank("Scholar", 3500, "rank_4"),
        Rank("Academician", 10_000, "rank_5"),
    )

    val rank: Rank get() = totalPoints.let { total -> ranks.last { it.floor <= total } }

    val nextRank: Rank? get() = totalPoints.let { total -> ranks.firstOrNull { it.floor > total } }

    /** The way done from this rank to the next, from 0 to 1. */
    val rankFraction: Float
        get() {
            val next = nextRank ?: return 1f
            val floor = rank.floor
            return ((totalPoints - floor).toFloat() / (next.floor - floor)).coerceIn(0f, 1f)
        }
}

/**
 * A missed day covered on its own, so the streak lives on. One to start with,
 * one more for every seven days in a row, two at most.
 */
object StreakFreeze {
    const val MOST = 2

    private const val COUNT_KEY = "freezeCount"
    private const val STARTED_KEY = "freezeStarted"
    private const val DAYS_KEY = "freezeDays"
    private const val REWARDED_KEY = "freezeRewardedStreak"

    val available: Int
        get() {
            if (!Prefs.bool(STARTED_KEY, false)) {
                Prefs.putBool(STARTED_KEY, true)
                Prefs.putInt(COUNT_KEY, 1)
            }
            return Prefs.int(COUNT_KEY, 0)
        }

    /** Back to the one freeze of a new member, when the member's data is erased. */
    fun reset() = listOf(COUNT_KEY, STARTED_KEY, DAYS_KEY, REWARDED_KEY).forEach { Prefs.remove(it) }

    /** The days a freeze kept in the streak. */
    val frozen: Set<String> get() = Prefs.list(DAYS_KEY).toSet()

    fun isFrozen(day: String): Boolean = day in frozen

    /** Covers the days just missed, when there is a streak to save and enough freezes to save it. */
    fun cover(today: LocalDate = Days.today()) {
        val active = UserStore.state.activityDays.toSet()
        val covered = frozen
        val missed = mutableListOf<String>()
        var day = today.minusDays(1)
        repeat(MOST + 1) {
            val key = day.toString()
            if (key in active || key in covered) return@repeat
            missed.add(key)
            day = day.minusDays(1)
        }
        val hadStreak = day.toString().let { it in active || it in covered }
        val stock = available
        if (missed.isEmpty() || !hadStreak || missed.size > stock) return
        Prefs.putList(DAYS_KEY, (covered + missed).sorted().takeLast(60))
        Prefs.putInt(COUNT_KEY, stock - missed.size)
        Analytics.track("streak_freeze_used", mapOf("days" to missed.size))
    }

    /** Called when the app comes to the front: covers what was missed, and gives a freeze for each full week. */
    fun refresh() {
        cover()
        val weeks = UserStore.streak / 7 * 7
        val rewarded = Prefs.int(REWARDED_KEY, 0)
        if (weeks < rewarded) {
            Prefs.putInt(REWARDED_KEY, weeks)
        } else if (weeks > rewarded) {
            val stock = minOf(MOST, available + 1)
            Prefs.putInt(REWARDED_KEY, weeks)
            Prefs.putInt(COUNT_KEY, stock)
            Analytics.track("streak_freeze_earned", mapOf("streak" to UserStore.streak))
        }
    }
}

/** Five rare words, the same for everyone who learns the language, once a day. */
object DailyChallenge {
    const val QUESTIONS = 5

    private val key: String get() = "dailyChallengeDone_${Translations.language.code}"
    private val daysKey: String get() = "dailyChallengeDays_${Translations.language.code}"

    val doneToday: Boolean get() = Prefs.string(key) == Days.today().toString()

    /** On how many days it was taken. */
    val days: Int get() = Prefs.list(daysKey).size

    fun markDone() {
        val today = Days.today().toString()
        Prefs.putString(key, today)
        val known = Prefs.list(daysKey)
        if (today !in known) Prefs.putList(daysKey, known + today)
    }

    /** Forgets the days it was taken, in every language, when the member's data is erased. */
    fun reset() {
        AppLanguage.entries.forEach {
            Prefs.remove("dailyChallengeDone_${it.code}")
            Prefs.remove("dailyChallengeDays_${it.code}")
        }
    }

    val words: List<Word> get() = pick(Catalog.all, Days.today().toString())

    fun pick(all: List<Word>, day: String): List<Word> {
        val hard = all.filter { it.level >= 2 }
        val pool = if (hard.size >= QUESTIONS * 4) hard else all
        return pool.sortedBy { it.text }.sortedBy { stir("$day|${it.text}") }.take(QUESTIONS)
    }

    /** A stable hash of the word and the day: the same five all day, new ones tomorrow. */
    private fun stir(text: String): ULong {
        var x = text.codePoints().toArray().fold(5381uL) { hash, code -> hash * 33uL + code.toULong() }
        // splitmix64's finish, so that one day's order says nothing of the next.
        x = (x xor (x shr 30)) * 0xBF58476D1CE4E5B9uL
        x = (x xor (x shr 27)) * 0x94D049BB133111EBuL
        return x xor (x shr 31)
    }
}
