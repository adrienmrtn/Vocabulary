package com.vikstudios.bovary

import com.vikstudios.bovary.widget.DayWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class DayWordTest {
    @Test
    fun sameRuleAsTheIOSWidget() {
        val day = LocalDate.parse("2026-12-03")
        val ordinal = day.toEpochDay() + 719_165
        assertEquals(((ordinal * 20) % 997).toInt(), DayWord.index(day, 997))
        assertNotEquals(DayWord.index(day, 997), DayWord.index(day.plusDays(1), 997))
        assertEquals(0, DayWord.index(day, 0))
    }
}
