package com.vikstudios.bovary

import com.vikstudios.bovary.billing.DiscountWindow
import org.junit.Assert.assertEquals
import org.junit.Test

class DiscountWindowTest {
    private val day = DiscountWindow.LENGTH_MILLIS

    @Test
    fun startsOnceForTwentyFourHours() {
        val now = 1_700_000_000_000L
        val end = DiscountWindow.startedEnd(0, now)
        assertEquals(now + day, end)
        // Closing the offer again later does not give a new day.
        assertEquals(end, DiscountWindow.startedEnd(end, now + 5 * day))
    }

    @Test
    fun remainingCountsDownToZero() {
        val end = 10_000L + day
        assertEquals(0, DiscountWindow.remaining(0, 10_000L))
        assertEquals(day, DiscountWindow.remaining(end, 10_000L))
        assertEquals(1_000, DiscountWindow.remaining(end, end - 1_000))
        assertEquals(0, DiscountWindow.remaining(end, end + 1))
    }

    @Test
    fun clockShowsHoursMinutesSeconds() {
        assertEquals("23:59:07", DiscountWindow.clock((23 * 3600 + 59 * 60 + 7) * 1000L + 400))
        assertEquals("00:00:00", DiscountWindow.clock(0))
        assertEquals("24:00:00", DiscountWindow.clock(day))
    }
}
