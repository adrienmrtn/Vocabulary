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
}
