package com.vikstudios.bovary.billing

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * When the free trial ends, as the home page says it: the day before, then on
 * its last day. Nothing earlier, nothing once it is over. As TrialNotice on iOS.
 */
enum class TrialNotice {
    TOMORROW,
    TODAY;

    companion object {
        fun at(end: Long?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): TrialNotice? {
            if (end == null || end <= now) return null
            val days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
                Instant.ofEpochMilli(end).atZone(zone).toLocalDate())
            return when (days) {
                0L -> TODAY
                1L -> TOMORROW
                else -> null
            }
        }
    }
}
