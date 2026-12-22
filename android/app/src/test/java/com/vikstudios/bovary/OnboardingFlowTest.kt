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
        // As on iOS: the thanks, the gift and the offer all live in TrialFlow.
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
    fun skippedPagesArePassedBothWays() {
        val test = setOf(OnboardingStep.Test, OnboardingStep.TestScore, OnboardingStep.Ranking)
        val before = flow.indexOf(OnboardingStep.Test) - 1
        val after = flow.indexOf(OnboardingStep.Ranking) + 1
        assertEquals(after, OnboardingStep.nextIndex(before, skip = { it in test }))
        assertEquals(before, OnboardingStep.previousIndex(after, skip = { it in test }))
        // Whatever is missing, there is always a first and a last page.
        assertEquals(flow.size - 1, OnboardingStep.nextIndex(0, skip = { true }))
        assertEquals(0, OnboardingStep.previousIndex(flow.size - 1, skip = { true }))
    }

    @Test
    fun everyPageHasItsOwnNameInTheAnalytics() {
        val names = flow.map { it.analyticsName }
        assertEquals(names.size, names.toSet().size)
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
