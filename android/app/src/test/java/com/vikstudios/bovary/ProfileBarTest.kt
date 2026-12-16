package com.vikstudios.bovary

import com.vikstudios.bovary.ui.onboarding.TestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileBarTest {
    private fun at(score: Int) = TestResult.positionOf(score)

    @Test
    fun theMedianReaderSitsInTheMiddle() {
        assertEquals(0.5f, at(14), 0.001f)
        assertEquals(0.88f, at(21), 0.001f)
    }

    @Test
    fun staysOnTheBarAndOnlyMovesRight() {
        assertEquals(0.04f, at(0), 0.001f)
        assertEquals(0.96f, at(36), 0.001f)
        for (score in 1..36) assertTrue("score $score", at(score) >= at(score - 1))
    }

    @Test
    fun theTypicalAnswersAreNoLongerStuckOnTheLeft() {
        // All the everyday words, five literary ones, no rare one: 6 + 10.
        val result = TestResult.of(mapOf(
            "Beginner words" to listOf("Genuine", "Metal", "Squint", "Whisper", "Jumble", "Borrow"),
            "Intermediate words" to listOf("Morose", "Impeccable", "Squander", "Whet", "Pervasive"),
            "Advanced words" to listOf("None of these"),
        ))
        assertEquals(16, result.score)
        assertEquals(0.625f, result.position, 0.001f)
    }
}
