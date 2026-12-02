package com.vikstudios.bovary.notify

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * When the word notifications fire, and which word each one carries: the
 * plan of `Notifications.wordRequests` on iOS. As many a day as the member
 * chose, spread between the two times they chose, never two in one minute.
 * Pure, so it is tested without a device.
 */
object WordPlan {
    /** One notification: when it fires, and the number its word is drawn from. */
    data class Entry(val day: Int, val slot: Int, val fireAt: Long, val serial: Long) {
        /** Only the first word of the day makes a sound. */
        val sound: Boolean get() = slot == 0
        val id: String get() = "word-$day-$slot"

        /** A different word for each notification, changing from day to day, as on iOS. */
        fun wordIndex(count: Int): Int = if (count <= 0) 0 else ((serial * 37) % count).toInt()
    }

    /** iOS keeps the next sixty; Android plans one at a time, but the horizon is the same. */
    const val DAYS = 14

    /**
     * The days of the era as iOS counts them (`ordinality(of: .day, in: .era)`):
     * the Gregorian calendar of Foundation is Julian before 1582, so 1 January
     * of year 1 is Julian day 1 721 424 and 1 January 1970 is day 719 165. The
     * same day then draws the same word on both apps.
     */
    private const val ERA_OFFSET = 719_165L

    fun minutes(perDay: Int, start: Int, chosenEnd: Int): List<Int> {
        val count = perDay.coerceIn(1, 30)
        // An end time before the start time means the small hours of the next day.
        val end = if (chosenEnd > start) chosenEnd else chosenEnd + 24 * 60
        val list = mutableListOf<Int>()
        for (slot in 0 until count) {
            list += if (count == 1) start else start + (end - start) * slot / (count - 1)
        }
        return list
    }

    /**
     * Every notification after [after], in order, over the next [DAYS] days.
     * Day −1 is included so the small hours of a window that crosses midnight
     * are planned too.
     */
    fun plan(now: Long, zone: ZoneId, perDay: Int, start: Int, end: Int, after: Long = now): List<Entry> {
        val count = perDay.coerceIn(1, 30)
        val today = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone).toLocalDate()
        val dayNumber = today.toEpochDay() + ERA_OFFSET
        val times = minutes(count, start, end)
        val entries = mutableListOf<Entry>()
        for (day in -1 until DAYS) {
            val midnight: LocalDate = today.plusDays(day.toLong())
            var lastMinute = -1
            for ((slot, minute) in times.withIndex()) {
                // Two words never share a minute, however short the span.
                if (minute == lastMinute) continue
                lastMinute = minute
                // By the clock, not by elapsed time: the hour holds when the clocks change.
                val fire = midnight.plusDays((minute / 1440).toLong())
                    .atTime(minute / 60 % 24, minute % 60)
                    .atZone(zone).toInstant().toEpochMilli()
                if (fire <= after) continue
                entries += Entry(day, slot, fire, (dayNumber + day) * count + slot)
            }
        }
        return entries.sortedBy { it.fireAt }
    }

    /** The next notification to set an alarm for, or none. */
    fun next(now: Long, zone: ZoneId, perDay: Int, start: Int, end: Int): Entry? =
        plan(now, zone, perDay, start, end).firstOrNull()

    /** When the trial reminder fires: the day before the trial ends, as on iOS. Null when there is none. */
    fun trialReminder(purchasedAt: Long, trialDays: Int): Long? =
        if (trialDays > 1) purchasedAt + (trialDays - 1) * 86_400_000L else null
}
