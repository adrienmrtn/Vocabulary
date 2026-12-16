package com.vikstudios.bovary

import com.vikstudios.bovary.billing.PaywallVariant
import com.vikstudios.bovary.billing.PaywallVariant.Row
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallVariantTest {
    private val default = Row("default", 100, "default", "discount")
    private val pricier = Row("annual_2999_trial", 0, "annual_2999_trial", "discount")
    private val weekly = Row("weekly", 0, "annual_1999_trial_weekly", null)

    @Test
    fun everyoneGetsTheOnlyWeightAboveZero() {
        val rows = listOf(default, pricier, weekly)
        for (roll in listOf(0.0, 0.25, 0.5, 0.999999)) {
            assertEquals("default", PaywallVariant.draw(rows, roll)?.id)
        }
    }

    @Test
    fun weightsSplitTheRolls() {
        // 70 / 30, in the order of the ids: annual_2999_trial first, then default.
        val rows = listOf(default.copy(weight = 30), pricier.copy(weight = 70), weekly)
        assertEquals("annual_2999_trial", PaywallVariant.draw(rows, 0.0)?.id)
        assertEquals("annual_2999_trial", PaywallVariant.draw(rows, 0.69)?.id)
        assertEquals("default", PaywallVariant.draw(rows, 0.70)?.id)
        assertEquals("default", PaywallVariant.draw(rows, 0.999999)?.id)
        val counts = (0 until 1000).groupingBy { PaywallVariant.draw(rows, it / 1000.0)!!.id }.eachCount()
        assertEquals(700, counts["annual_2999_trial"])
        assertEquals(300, counts["default"])
    }

    @Test
    fun noWeightMeansTheCurrentOffering() {
        assertNull(PaywallVariant.draw(listOf(default.copy(weight = 0), pricier), 0.4))
        assertNull(PaywallVariant.draw(emptyList(), 0.4))
    }

    @Test
    fun aDrawnVersionIsKeptEvenAtWeightZero() {
        val rows = listOf(default, pricier)
        val kept = PaywallVariant.choose(rows, pricier.copy(offering = "old"), 0.1)
        // Kept, with its offering as the table says now.
        assertEquals(pricier, kept)
    }

    @Test
    fun aDeletedVersionIsDrawnAgain() {
        val kept = PaywallVariant.choose(listOf(default), weekly, 0.1)
        assertEquals("default", kept?.id)
    }

    @Test
    fun readsTheTableAsSupabaseSendsIt() {
        val text = """[{"id":"default","weight":100,"offering":"default","discount_offering":"discount"},
            {"id":"default_no_discount","weight":0,"offering":"default","discount_offering":null}]"""
        val rows = Json.decodeFromString<List<Row>>(text)
        assertEquals(default, rows[0])
        assertNull(rows[1].discountOffering)
    }

    @Test
    fun paywallAndPurchaseEventsCarryTheVersion() {
        for (name in listOf("paywall_viewed", "purchase_completed", "restore_started", "onboarding_trial_step",
                            "trial_gift_opened", "premium_status_changed")) {
            assertTrue(name, PaywallVariant.concerns(name))
        }
        assertTrue(!PaywallVariant.concerns("word_viewed"))
    }

    @Test
    fun anOfferingChosenByRevenueCatIsRecordedInTheLettersTheDatabaseKeeps() {
        assertEquals("rc_annual_2999_trial", PaywallVariant.revenueCatId("annual_2999_trial"))
        assertEquals("rc_promo_2027", PaywallVariant.revenueCatId("Promo-2027"))
        val long = PaywallVariant.revenueCatId("a".repeat(60))
        assertEquals(40, long.length)
        assertTrue(Regex("^[a-z0-9_]{1,40}$").matches(long))
    }
}
