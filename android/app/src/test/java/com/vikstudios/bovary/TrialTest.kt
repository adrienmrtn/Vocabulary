package com.vikstudios.bovary

import com.revenuecat.purchases.models.Period
import com.vikstudios.bovary.billing.Trial
import com.vikstudios.bovary.billing.TrialNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrialTest {
    @Test
    fun freePhaseInDays() {
        assertEquals(3, Trial.days(Period.Unit.DAY, 3))
        assertEquals(7, Trial.days(Period.Unit.WEEK, 1))
        assertNull(Trial.days(Period.Unit.MONTH, 1))
    }

    @Test
    fun percentOffOnlyWhenCheaper() {
        // 29.99 against 59.99: 50 % off.
        assertEquals(50, Trial.percentOff(29_990_000, 59_990_000))
        assertNull(Trial.percentOff(59_990_000, 59_990_000))
        assertNull(Trial.percentOff(29_990_000, null))
    }

    private val paris = java.time.ZoneId.of("Europe/Paris")
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        java.time.LocalDateTime.of(2026, 12, day, hour, minute).atZone(paris).toInstant().toEpochMilli()

    @Test
    fun reminderComesTheDayBeforeNeverAtNight() {
        val now = at(1, 12)
        assertEquals(at(3, 13), TrialNotice.moment(at(4, 14), now, paris))
        // An hour that falls in the night: the evening before it.
        assertEquals(at(2, 20), TrialNotice.moment(at(4, 8), now, paris))
        assertEquals(at(3, 20, 30), TrialNotice.moment(at(4, 23), now, paris))
        // Too late to say it.
        assertNull(TrialNotice.moment(at(1, 18), now, paris))
    }
}
