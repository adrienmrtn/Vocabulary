package com.vikstudios.bovary

import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.notify.WordPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordPoolTest {
    private fun words(level: Int, count: Int, topic: String? = null) =
        List(count) { Word("$topic-$level-$it", level = level, topics = topic?.let(::listOf)) }

    private fun choose(all: List<Word>, level: Int = 0, topics: Set<String> = emptySet(), seen: Set<String> = emptySet()) =
        WordPool.choose(all, level, topics, seen)

    @Test fun withoutATestTheWordsAreRefinedOrRare() {
        val all = words(1, 50) + words(2, 40) + words(3, 40)
        assertEquals(setOf(2, 3), choose(all).map { it.level }.toSet())
        assertEquals(setOf(3), choose(all, level = 3).map { it.level }.toSet())
    }

    @Test fun aSmallLevelTakesTheOneBelow() =
        assertEquals(setOf(2, 3), choose(words(1, 50) + words(2, 40) + words(3, 10), level = 3).map { it.level }.toSet())

    @Test fun theWordsSeenAreLeftOutWhileEnoughRemain() {
        val all = words(2, 60)
        assertEquals(35, choose(all, seen = all.take(25).map { it.text }.toSet()).size)
        assertEquals(60, choose(all, seen = all.take(35).map { it.text }.toSet()).size)
    }

    @Test fun twoWordsOfThreeComeFromTheChosenTopics() {
        val pool = choose(words(2, 30, "nature") + words(2, 40, "law"), topics = setOf("nature"))
        assertEquals(70, pool.toSet().size)
        assertEquals(listOf("nature", "nature", "law", "nature", "nature", "law"), pool.take(6).map { it.topics!!.first() })
        // Too few of them: the order of the catalogue is kept.
        val few = words(2, 40, "law") + words(2, 10, "nature")
        assertEquals(few, choose(few, topics = setOf("nature")))
    }

    @Test fun neverEmptyWhileThereAreWords() = assertTrue(choose(words(0, 3), level = 3).isNotEmpty())
}
