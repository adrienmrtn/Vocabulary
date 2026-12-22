package com.vikstudios.bovary

import com.vikstudios.bovary.ui.onboarding.OnboardingQuotes
import com.vikstudios.bovary.ui.onboarding.WordTest
import com.vikstudios.bovary.ui.onboarding.characters
import com.vikstudios.bovary.ui.onboarding.typingSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordTestTest {
    private fun card(word: String, level: Int, told: Boolean = true) = WordTest.Card(word, level = level,
        definition = "d", etymology = if (told) "e" else null, story = "s")

    private val cards = listOf(card("easy", 0), card("hard", 1), card("rare", 2), card("untold", 2, told = false), card("last", 2))

    @Test
    fun theRankingStaysNearTheMiddle() {
        assertEquals(62, WordTest.topPercent(0, 15))
        assertEquals(51, WordTest.topPercent(7, 15))
        assertEquals(38, WordTest.topPercent(15, 15))
        assertEquals(62, WordTest.topPercent(0, 0))
        for (score in 1..15) assertTrue(WordTest.topPercent(score, 15) <= WordTest.topPercent(score - 1, 15))
    }

    @Test
    fun theLessonIsOnTheRarestWordNotKnown() {
        assertEquals("rare" to true, WordTest.demoWord(cards, emptySet())?.let { it.first.word to it.second })
        assertEquals("last" to true, WordTest.demoWord(cards, setOf("rare"))?.let { it.first.word to it.second })
        assertEquals("hard" to true, WordTest.demoWord(cards, setOf("rare", "last"))?.let { it.first.word to it.second })
        val all = cards.map { it.word }.toSet()
        assertEquals("last" to false, WordTest.demoWord(cards, all)?.let { it.first.word to it.second })
        assertNull(WordTest.demoWord(emptyList(), emptySet()))
    }

    @Test
    fun answersAreKeptByLevel() {
        assertEquals(mapOf("Beginner words" to listOf("easy"), "Intermediate words" to listOf(WordTest.NONE),
            "Advanced words" to listOf("rare", "last")), WordTest.answersByLevel(cards, setOf("easy", "rare", "last")))
    }

    @Test
    fun bovaryPausesAfterASentence() {
        val times = typingSchedule(characters("Hi, I. A"))
        assertEquals(0f, times[0], 0.001f)
        assertEquals(0.1f, times[3] - times[2], 0.001f)
        assertEquals(0.2f, times[6] - times[5], 0.001f)
        // An accent written apart stays with its letter.
        assertEquals(listOf("e\u0301", "t"), characters("e\u0301t"))
    }

    @Test
    fun aMedallionShowsTheFirstAndLastNames() {
        fun initials(author: String) = OnboardingQuotes.Manifesto("id", author, "t", "s").initials
        assertEquals("VH", initials("Victor Hugo"))
        assertEquals("AS", initials("Antoine de Saint"))
        assertEquals("V", initials("Voltaire"))
    }
}
