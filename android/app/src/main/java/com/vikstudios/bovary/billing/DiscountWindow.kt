package com.vikstudios.bovary.billing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.data.Prefs

/**
 * The 24 hours during which the lower price stays within reach, from the
 * crown on the home page. They start the first time the offer is closed
 * without subscribing, and never again. As `DiscountWindow` on iOS.
 */
object DiscountWindow {
    const val KEY = "discountUntil"
    const val LENGTH_MILLIS = 24L * 3600 * 1000

    /** When the window ends, in milliseconds since 1970; 0 before it has started. */
    var end by mutableLongStateOf(0L)
        private set

    fun load() {
        end = Prefs.long(KEY, 0L)
    }

    /** Starts the 24 hours, the first time only. */
    fun start(now: Long = System.currentTimeMillis()) {
        val next = startedEnd(end, now)
        if (next != end) {
            end = next
            Prefs.putLong(KEY, next)
        }
    }

    fun remaining(now: Long = System.currentTimeMillis()): Long = remaining(end, now)

    // Pure parts, tested on their own.

    fun startedEnd(currentEnd: Long, now: Long): Long = if (currentEnd > 0) currentEnd else now + LENGTH_MILLIS

    fun remaining(end: Long, now: Long): Long = if (end <= 0) 0 else maxOf(0, end - now)

    /** "23:59:07". */
    fun clock(millis: Long): String {
        val total = millis / 1000
        return "%02d:%02d:%02d".format(java.util.Locale.ROOT, total / 3600, total / 60 % 60, total % 60)
    }
}
