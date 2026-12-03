package com.vikstudios.bovary.billing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The link to RevenueCat. Completed in the subscription step. */
object Subscriptions {
    var isPremium by mutableStateOf(false)
        private set

    /** The free days of the offer the member would get now, or null when there are none. */
    var trialDays by mutableStateOf<Int?>(null)
        private set

    /** Whether the plans have been read from the store (a lapsed subscription is only judged then). */
    var plansKnown by mutableStateOf(false)
        private set

    /** Whether a lower price exists, for the crown's countdown and the offer shown on closing. */
    var hasDiscount by mutableStateOf(false)
        private set

    /** Looks for a subscription bought with this Google Account. True when one is active. */
    suspend fun restore(): Boolean = false

    /** Ties the purchases to the Supabase account, so they follow the member. */
    suspend fun logIn(userId: String?) = Unit

    /** Back to an anonymous RevenueCat user after signing out. */
    suspend fun logOut() = Unit
}
