package com.vikstudios.bovary.data

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.time.Duration
import java.time.ZonedDateTime

/** A limit of the day, reached: the offer opens with its own words. */
enum class DailyLimit(val source: String, val pitch: String, val art: List<String>) {
    FEED("limit_feed", "You've reached today's limit. Unlock everything!",
        listOf("iso_debate", "iso_unlock", "iso_words")),
    COURSE("limit_course", "You've read today's free lesson. Unlock every speech, quote and expression!",
        listOf("iso_debate", "obj_bubble", "iso_medal_expression")),
    WORD("limit_word", "You've read today's two free words. Unlock them all!",
        listOf("iso_words", "obj_openbook", "obj_quill")),
}

/**
 * What a member without Premium gets each day: one course (a speech, a
 * quotation, an expression or the answer to a question), two words, and
 * fifteen pages of the feed. All of it comes back at local midnight.
 * Kept on this device, as `FreeAllowance` on iOS.
 */
object FreeAllowance {
    /** What can be opened from a page: each kind has its count for the day, and the offer shown once it is spent. */
    enum class Kind(val perDay: Int, internal val key: String, val limit: DailyLimit) {
        COURSE(1, "freeStoriesToday", DailyLimit.COURSE),
        WORD(2, "freeWordsToday", DailyLimit.WORD),
    }

    /** Pages of the home feed a free member may reach each day. */
    const val PAGES_PER_DAY = 15

    private const val PAGES_KEY = "freePagesToday"
    private const val DAY_KEY = "freeAllowanceDay"

    /** The counts start again when the day changes. */
    private fun fresh() {
        val today = Days.todayOrdinal().toInt()
        if (Prefs.int(DAY_KEY, 0) == today) return
        Prefs.putInt(DAY_KEY, today)
        Kind.entries.forEach { Prefs.remove(it.key) }
        Prefs.remove(PAGES_KEY)
    }

    /** What was opened today, of one kind. */
    fun opened(kind: Kind): List<String> {
        fresh()
        return Prefs.list(kind.key)
    }

    /** Opens one more, or says no: what was opened today, or read before, stays open. */
    fun open(kind: Kind, id: String, read: Boolean): Boolean {
        val before = opened(kind)
        if (read || id in before) return true
        if (before.size >= kind.perDay) return false
        Prefs.putList(kind.key, before + id)
        return true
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
        Kind.entries.forEach { Prefs.remove(it.key) }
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
