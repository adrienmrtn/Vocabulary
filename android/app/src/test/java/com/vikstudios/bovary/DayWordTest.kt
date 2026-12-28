package com.vikstudios.bovary

import com.vikstudios.bovary.data.WordPicker
import org.junit.Assert.assertEquals
import org.junit.Test

class DayWordTest {
    @Test fun everyWordComesBeforeOneReturns() {
        for (count in 1..460) {
            val list = (0 until count).toList()
            val shown = (739_000L until 739_000L + count).map { WordPicker.wordOfTheDay(list, it) }
            assertEquals("$count words", count, shown.toSet().size)
        }
    }
}
