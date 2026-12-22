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

        /**
         * When the notification of the end of the trial comes: a little more
         * than a day before, so there is still time to cancel, and never at
         * night. Null once it is too late. As TrialReminder on iOS.
         */
        fun moment(end: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long? {
            val fire = Instant.ofEpochMilli(end).atZone(zone).minusHours(25)
            val chosen = when {
                // The evening before, rather than in the middle of the night.
                fire.hour < 9 -> fire.toLocalDate().minusDays(1).atTime(20, 0).atZone(zone)
                fire.hour >= 21 -> fire.toLocalDate().atTime(20, 30).atZone(zone)
                else -> fire
            }.toInstant().toEpochMilli()
            return chosen.takeIf { it > now + 60_000 }
        }
    }
}
