package com.vikstudios.bovary.ui.practice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.LevelQuestion
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word

/**
 * A level being played (`LevelPlayView` in `Levels.swift`): a question, then
 * always its answer in full, then the next question. A wrong answer costs a
 * life; with none left, the level waits.
 */
class LevelSession {
    var level by mutableIntStateOf(1)
        private set
    var questions by mutableStateOf<List<LevelQuestion>>(emptyList())
        private set
    private var index by mutableIntStateOf(0)
    var results by mutableStateOf<List<Boolean>>(emptyList())
        private set
    private var picked by mutableStateOf<String?>(null)
    private var revealed by mutableStateOf(false)
    var finished by mutableStateOf(false)
        private set
    var outOfLives by mutableStateOf(false)
        private set
    var earned by mutableIntStateOf(0)
        private set

    /** A level finished before, played again: it opens nothing and earns no points. */
    var replay by mutableStateOf(false)
        private set

    private var startedAt = 0L
    private var askedAt = 0L

    val question: LevelQuestion? get() = questions.getOrNull(index)
    private val answered: Boolean get() = results.size > index
    val stars: Int get() = LevelStore.starsFor(results.count { !it })
    val fraction: Float get() = if (questions.isEmpty()) 0f else results.size.toFloat() / questions.size

    /** The words asked about, each with whether it was answered right. */
    val words: List<Pair<Word, Boolean>>
        get() = questions.zip(results).mapNotNull { (question, right) -> question.word?.let { it to right } }

    val turn: QuizTurn?
        get() = question?.let { QuizTurn(it, picked, revealed, right = results.getOrNull(index) ?: true, number = index) }

    fun start(number: Int) {
        level = number
        replay = number < LevelStore.current
        questions = LevelStore.makeQuestions(number)
        index = 0
        results = emptyList()
        picked = null
        revealed = false
        earned = 0
        finished = false
        startedAt = System.currentTimeMillis()
        askedAt = startedAt
        Lives.refresh()
        outOfLives = Lives.isEmpty
        Analytics.track("level_started", mapOf("level" to number, "stage" to LevelStore.stage(number).name,
            "best_level" to LevelStore.current, "lives" to Lives.count))
    }

    fun choose(option: String) {
        val current = question ?: return
        if (picked != null || answered) return
        picked = option
        record(option == current.answer, current)
    }

    /** The matching board is done; `clean` when no pair was ever wrong. */
    fun matched(clean: Boolean) {
        val current = question ?: return
        if (answered) return
        picked = if (clean) current.answer else "-"
        record(clean, current)
    }

    private fun record(right: Boolean, question: LevelQuestion) {
        results = results + right
        (listOfNotNull(question.word) + question.pairs).distinct().forEach { ReviewStore.record(it.text, right) }
        Analytics.track("level_answer", mapOf("level" to level, "kind" to question.kind.id, "lemma" to question.subject,
            "correct" to right, "ms" to System.currentTimeMillis() - askedAt, "number" to results.size,
            "word_level" to question.word?.level))
        if (!right) Lives.lose()
    }

    /** A moment after the answer: it shows in full. */
    fun reveal() {
        if (answered) revealed = true
    }

    /** Counts once per answer: the page sliding away still shows its button. */
    fun next() {
        if (!answered || finished) return
        when {
            index + 1 >= questions.size -> finish()
            Lives.isEmpty -> outOfLives = true
            else -> {
                picked = null
                revealed = false
                index += 1
                askedAt = System.currentTimeMillis()
            }
        }
    }

    /** A life came back: the level goes on where it stopped. */
    fun refilled() {
        if (!outOfLives) return
        outOfLives = false
        if (answered) next()
    }

    private fun finish() {
        val right = results.count { it }
        val won = stars
        earned = if (replay) 0 else right * 5 + 20 + won * 10
        LevelStore.complete(level, won)
        if (earned > 0) {
            League.add(earned)
            Progression.add(earned, "level")
        }
        UserStore.markActive()
        Rewards.check()
        Analytics.track("level_finished", mapOf("level" to level, "passed" to true, "stars" to won,
            "correct_count" to right, "asked" to results.size,
            "seconds" to ((System.currentTimeMillis() - startedAt) / 1000).toInt(), "points" to earned, "replay" to replay))
        finished = true
    }

    /** Left before its end. */
    fun leave() {
        if (finished || questions.isEmpty()) return
        Analytics.track("level_abandoned", mapOf("level" to level, "asked" to results.size,
            "correct_count" to results.count { it }, "lives" to Lives.count))
    }
}
