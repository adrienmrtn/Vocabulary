package com.vikstudios.bovary

import com.revenuecat.purchases.models.Period
import com.vikstudios.bovary.billing.Trial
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
}
