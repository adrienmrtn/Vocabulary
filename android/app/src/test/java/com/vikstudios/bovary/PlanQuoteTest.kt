package com.vikstudios.bovary

import com.revenuecat.purchases.PackageType
import com.vikstudios.bovary.billing.Trial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class PlanQuoteTest {
    @Test
    fun monthsOfAPlan() {
        assertEquals(12, Trial.months(PackageType.ANNUAL))
        assertEquals(6, Trial.months(PackageType.SIX_MONTH))
        assertNull(Trial.months(PackageType.MONTHLY))
        assertNull(Trial.months(PackageType.WEEKLY))
    }

    @Test
    fun monthlyPriceRoundsLikeTheStore() {
        // 19.99 a year is 1.67 a month, as the App Store shows it.
        assertEquals(BigDecimal("1.67"), Trial.perMonth(19_990_000, 12).setScale(2, RoundingMode.HALF_EVEN))
        assertEquals(BigDecimal("1.25"), Trial.perMonth(14_990_000, 12).setScale(2, RoundingMode.HALF_EVEN))
    }
}
