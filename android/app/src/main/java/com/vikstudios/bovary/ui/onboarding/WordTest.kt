package com.vikstudios.bovary.ui.onboarding

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.UserStore
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * The fifteen words of the test, in the member's language, from
 * `testwords_<code>.json`: five fairly simple, five hard, five that almost
 * nobody knows but that are worth knowing. The result, the lesson to try and
 * the profile all read the same list.
 */
internal object WordTest {
    @Serializable
    data class Card(
        /** What is shown, in the member's language. */
        val word: String,
        /** How it reads, for a script where that helps (the kana of a Japanese word). */
        val reading: String? = null,
        /** 0 fairly simple, 1 hard, 2 rare. */
        val level: Int = 0,
        val definition: String = "",
        /** Where it comes from and a short story around it, for the lesson to try. */
        val etymology: String? = null,
        val story: String? = null,
        /** A sentence that uses the word. */
        val example: String? = null,
        /** Words close in meaning, and one that says the opposite. */
        val synonyms: List<String> = emptyList(),
        val antonym: String? = null,
        /** How to use it well: a nuance, a trap, a register. */
        val tip: String? = null,
    ) {
        /** Whether the lesson to try has a page on how to use the word. */
        val hasUsage: Boolean get() = synonyms.isNotEmpty() || antonym != null || tip != null

        /** Whether the lesson to try can be told on this word. */
        val hasDemo: Boolean get() = definition.isNotEmpty() && etymology != null && story != null

        /** The lesson of the catalogue that tells it, when there is one. */
        val lesson: Lesson?
            get() = LessonCatalog.word(word.lowercase())
                ?: LessonCatalog.all.firstOrNull { it.isWord && it.title.equals(word, ignoreCase = true) }
    }

    /** The keys the answers are saved under, one per level (read by the profile page). */
    val keys = listOf("Beginner words", "Intermediate words", "Advanced words")
    const val NONE = "None of these"

    private val source = PerLanguage { code ->
        assetText("testwords_$code.json")?.let { text ->
            runCatching { Catalog.json.decodeFromString<List<Card>>(text) }.getOrNull()
        }.orEmpty().map { it.copy(level = it.level.coerceIn(0, 2)) }
    }

    val cards: List<Card> get() = source.current

    /**
     * The words the member said they know. Read back from the saved answers, so
     * a member whose app the system closed finds their result again.
     */
    val known: Set<String>
        get() {
            val answers = UserStore.state.onboarding
            return keys.flatMap { answers[it].orEmpty() }.toSet() - NONE
        }

    /** The number of words known among those of the test. */
    val score: Int get() = known.let { words -> cards.count { it.word in words } }

    fun save(known: Set<String>) {
        answersByLevel(cards, known).forEach { (key, words) -> UserStore.setOnboarding(key, words) }
        Analytics.track("onboarding_answer", mapOf("question" to "Word test", "answer" to "${known.size}",
            "answers" to known.toList()))
    }

    fun answersByLevel(cards: List<Card>, known: Set<String>): Map<String, List<String>> =
        keys.withIndex().associate { (level, key) ->
            key to cards.filter { it.level == level && it.word in known }.map { it.word }.ifEmpty { listOf(NONE) }
        }

    /**
     * "Top X %" among Bovary's readers, from the test's score. Kept near the
     * middle on purpose (38 to 62): a believable place, with room to climb.
     * The same score always gives the same place.
     */
    fun topPercent(score: Int, total: Int): Int =
        (62 - (score.toDouble() / maxOf(total, 1) * 24).roundToInt()).coerceIn(38, 62)

    /**
     * The word the lesson to try is told on, and whether the member did not
     * know it: the first rare word they did not know, else the first hard one,
     * else a simple one; when they knew them all, the last one.
     */
    fun demoWord(cards: List<Card> = this.cards, known: Set<String> = this.known): Pair<Card, Boolean>? {
        val told = cards.filter { it.hasDemo }
        for (level in 2 downTo 0) {
            told.firstOrNull { it.level == level && it.word !in known }?.let { return it to true }
        }
        return told.lastOrNull()?.let { it to false }
    }
}
