package com.vikstudios.bovary

import com.vikstudios.bovary.ui.ReviewPrompt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {
    private val day = 86_400_000L

    @Test
    fun twiceAtMost() {
        assertFalse(ReviewPrompt.shouldAsk(0, 0, 0, 0))
        assertFalse(ReviewPrompt.shouldAsk(0, 2, 0, 0))
        assertTrue(ReviewPrompt.shouldAsk(0, 3, 0, 0))
        assertTrue(ReviewPrompt.shouldAsk(1, 7, 7 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(1, 6, 30 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(1, 9, 6 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(2, 99, 99 * day, 0))
    }

    @Test
    fun lessonAsksAtTheLastContinueButOne() {
        assertFalse(ReviewPrompt.isLessonMoment(8, 10))
        assertTrue(ReviewPrompt.isLessonMoment(9, 10))
        // A question brings two passages at once: the moment is not missed.
        assertTrue(ReviewPrompt.isLessonMoment(10, 10))
    }
}
