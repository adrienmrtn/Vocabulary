package com.vikstudios.bovary

import com.vikstudios.bovary.ui.onboarding.OnboardingStep
import com.vikstudios.bovary.ui.onboarding.TestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingFlowTest {
    private val flow = OnboardingStep.flow
    private val trial = flow.indexOf(OnboardingStep.Trial)

    @Test
    fun theTrialIsOneStepBeforeTheSplash() {
        // As on iOS: the gift, the reminder, the timeline and the offer all live in TrialFlow.
        assertTrue(trial > 0)
        assertEquals(1, flow.count { it == OnboardingStep.Trial })
        assertEquals(flow.size - 2, trial)
        assertEquals(trial + 1, OnboardingStep.nextIndex(trial))
        assertEquals(trial - 1, OnboardingStep.previousIndex(trial))
        assertEquals("trial", OnboardingStep.Trial.analyticsName)
    }

    @Test
    fun theBarShowsOnAllButTheFirstAndLastPages() {
        assertTrue(!OnboardingStep.showsBar(0))
        assertTrue(!OnboardingStep.showsBar(flow.size - 1))
        assertTrue((1 until flow.size - 1).all { OnboardingStep.showsBar(it) })
    }

    @Test
    fun backSkipsTheLoadingPage() {
        val loading = flow.indexOf(OnboardingStep.Loading)
        assertEquals(loading - 1, OnboardingStep.previousIndex(loading + 1))
    }

    @Test
    fun theFlowEndsAfterTheSplash() {
        assertEquals(flow.size, OnboardingStep.nextIndex(flow.size - 1))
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
