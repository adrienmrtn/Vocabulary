package com.vikstudios.bovary

import com.vikstudios.bovary.ui.ReviewPrompt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {
    private val day = 86_400_000L

    @Test
    fun twiceAtMost() {
        assertTrue(ReviewPrompt.shouldAsk(0, 0, 0, 0))
        assertTrue(ReviewPrompt.shouldAsk(1, 4, 3 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(1, 3, 10 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(1, 9, 2 * day, 0))
        assertFalse(ReviewPrompt.shouldAsk(2, 99, 99 * day, 0))
    }
}
