package com.vikstudios.bovary.data

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.time.Duration
import java.time.ZonedDateTime

/**
 * What a member without Premium gets each day: one answer to a question of
 * the feed, and fifteen pages of the feed. Both come back at local midnight.
 * Kept on this device, as `FreeAllowance` on iOS.
 */
object FreeAllowance {
    /** Answers to questions a free member may discover each day. */
    const val STORIES_PER_DAY = 1

    /** Pages of the home feed a free member may reach each day. */
    const val PAGES_PER_DAY = 15

    private const val STORIES_KEY = "freeStoriesToday"
    private const val PAGES_KEY = "freePagesToday"
    private const val DAY_KEY = "freeAllowanceDay"

    /** The counts start again when the day changes. */
    private fun fresh() {
        val today = Days.todayOrdinal().toInt()
        if (Prefs.int(DAY_KEY, 0) == today) return
        Prefs.putInt(DAY_KEY, today)
        Prefs.remove(STORIES_KEY)
        Prefs.remove(PAGES_KEY)
    }

    /** The answers discovered today. */
    val storiesToday: List<String>
        get() {
            fresh()
            return Prefs.list(STORIES_KEY)
        }

    /** Whether this answer may be opened: always with Premium, and always for one already discovered. */
    fun mayOpenStory(id: String, premium: Boolean): Boolean {
        if (premium || id in CuriosityProgress.read) return true
        val opened = storiesToday
        return id in opened || opened.size < STORIES_PER_DAY
    }

    fun openStory(id: String) {
        val opened = storiesToday
        if (id !in opened) Prefs.putList(STORIES_KEY, opened + id)
    }

    /** The pages of the feed reached today. */
    val pagesToday: Set<String>
        get() {
            fresh()
            return Prefs.list(PAGES_KEY).toSet()
        }

    fun reached(page: String) {
        val pages = pagesToday
        if (page !in pages) Prefs.putList(PAGES_KEY, pages + page)
    }

    /**
     * How many of these pages, in order, a free member may still see: those
     * already reached today, and new ones until the day's count is spent.
     */
    fun open(ids: List<String>): Int {
        val reached = pagesToday
        var count = reached.size
        ids.forEachIndexed { index, id ->
            if (id in reached) return@forEachIndexed
            if (count >= PAGES_PER_DAY) return index
            count++
        }
        return ids.size
    }

    /** Forget it all, with the rest of the member's data. */
    fun reset() {
        Prefs.remove(STORIES_KEY)
        Prefs.remove(PAGES_KEY)
        Prefs.remove(DAY_KEY)
    }

    /** The minutes until local midnight, when everything comes back. Never less than one. */
    fun minutesToMidnight(from: ZonedDateTime = ZonedDateTime.now()): Int {
        val midnight = from.toLocalDate().plusDays(1).atStartOfDay(from.zone)
        return maxOf(1, Duration.between(from, midnight).toMinutes().toInt())
    }

    /** The same, as a text in the app's language: "3h 12m". */
    fun untilMidnight(from: ZonedDateTime = ZonedDateTime.now()): String {
        val minutes = minutesToMidnight(from)
        val format = MeasureFormat.getInstance(Translations.language.locale, MeasureFormat.FormatWidth.NARROW)
        val left = Measure(minutes % 60, MeasureUnit.MINUTE)
        return if (minutes >= 60) format.formatMeasures(Measure(minutes / 60, MeasureUnit.HOUR), left)
        else format.formatMeasures(left)
    }
}
