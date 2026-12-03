package com.vikstudios.bovary

import com.vikstudios.bovary.ui.onboarding.OnboardingStep
import com.vikstudios.bovary.ui.onboarding.TestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingFlowTest {
    private val flow = OnboardingStep.flow
    private val gift = flow.indexOf(OnboardingStep.Gift)
    private val reminder = flow.indexOf(OnboardingStep.Reminder)
    private val offer = flow.indexOf(OnboardingStep.Offer)

    @Test
    fun giftAndReminderShowOnlyWithAThreeDayTrial() {
        assertEquals(gift, OnboardingStep.nextIndex(gift - 1, 3))
        assertEquals(reminder, OnboardingStep.nextIndex(gift, 3))
        for (days in listOf(null, 0, 7, 14)) {
            assertEquals(offer, OnboardingStep.nextIndex(gift - 1, days))
            assertEquals(gift - 1, OnboardingStep.previousIndex(offer, days))
        }
        assertEquals(reminder, OnboardingStep.previousIndex(offer, 3))
    }

    @Test
    fun backSkipsTheLoadingPage() {
        val loading = flow.indexOf(OnboardingStep.Loading)
        assertEquals(loading - 1, OnboardingStep.previousIndex(loading + 1, 3))
    }

    @Test
    fun theFlowEndsAfterTheSplash() {
        assertEquals(flow.size, OnboardingStep.nextIndex(flow.size - 1, null))
        assertTrue(flow.last() == OnboardingStep.Splash)
    }

    @Test
    fun levelFollowsTheWeightedScore() {
        fun result(beginner: Int, intermediate: Int, advanced: Int) = TestResult.of(mapOf(
            "Beginner words" to List(beginner) { "w$it" },
            "Intermediate words" to List(intermediate) { "w$it" },
            "Advanced words" to List(advanced) { "w$it" },
        ))
        assertEquals(TestResult(0, 0), TestResult.of(mapOf("Beginner words" to listOf("None of these"))))
        assertEquals(0, result(6, 1, 0).level) // 8
        assertEquals(1, result(6, 2, 0).level) // 10
        assertEquals(1, result(6, 6, 1).level) // 21
        assertEquals(2, result(6, 5, 2).level) // 22
        assertEquals(TestResult(18, 36), result(6, 6, 6))
    }
}
