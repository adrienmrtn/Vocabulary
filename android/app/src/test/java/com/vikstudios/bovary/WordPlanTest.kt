package com.vikstudios.bovary

import com.vikstudios.bovary.notify.WordPlan
import com.vikstudios.bovary.billing.TrialNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WordPlanTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(paris).toInstant().toEpochMilli()
    private fun clock(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(paris).toLocalDateTime().toString()

    @Test
    fun spreadsSlotsBetweenTheTwoTimes() {
        // 9:00 to 22:00 in five words: every 3 h 15, the last at 22:00.
        assertEquals(listOf(540, 735, 930, 1125, 1320), WordPlan.minutes(5, 540, 1320))
        assertEquals(listOf(540), WordPlan.minutes(1, 540, 1320))
        // An end before the start runs into the next day.
        assertEquals(listOf(1320, 1560), WordPlan.minutes(2, 1320, 120))
    }

    @Test
    fun nextWordIsTheFirstSlotAfterNow() {
        val next = WordPlan.next(at("2026-12-02T10:00"), paris, 5, 540, 1320)!!
        assertEquals("2026-12-02T12:15", clock(next.fireAt))
        assertEquals(1, next.slot)
        assertTrue(!next.sound)
        val morning = WordPlan.next(at("2026-12-02T23:00"), paris, 5, 540, 1320)!!
        assertEquals("2026-12-03T09:00", clock(morning.fireAt))
        assertTrue(morning.sound)
    }

    @Test
    fun overnightWindowPlansTheSmallHours() {
        // 22:00 to 2:00: at 0:30 the 1:00 word of yesterday's window is next.
        val next = WordPlan.next(at("2026-12-02T00:30"), paris, 5, 22 * 60, 2 * 60)!!
        assertEquals("2026-12-02T01:00", clock(next.fireAt))
        assertEquals(-1, next.day)
    }

    @Test
    fun neverTwoWordsInOneMinute() {
        val plan = WordPlan.plan(at("2026-12-02T08:00"), paris, 30, 540, 545)
        val today = plan.filter { it.day == 0 }
        assertEquals(6, today.size)
        assertEquals(today.size, today.map { it.fireAt }.toSet().size)
    }

    @Test
    fun keepsTheClockTimeAcrossDaylightSaving() {
        // Clocks go forward on 28 March 2027 in Paris: the word stays at 9:00.
        val plan = WordPlan.plan(at("2027-03-27T10:00"), paris, 1, 540, 1320)
        val after = plan.first { clock(it.fireAt).startsWith("2027-03-28") }
        assertEquals("2027-03-28T09:00", clock(after.fireAt))
    }

    @Test
    fun drawsWordsLikeIOS() {
        // iOS: ((dayNumber + day) * perDay + slot) * 37 % count, dayNumber counted from 1 January of year 1 (Julian).
        val next = WordPlan.next(at("2026-12-02T08:00"), paris, 10, 540, 1320)!!
        val dayNumber = java.time.LocalDate.parse("2026-12-02").toEpochDay() + 719_165
        assertEquals(dayNumber * 10, next.serial)
        assertEquals(((dayNumber * 10) * 37 % 500).toInt(), next.wordIndex(500))
        val tomorrow = WordPlan.plan(at("2026-12-02T08:00"), paris, 10, 540, 1320).first { it.day == 1 }
        assertEquals((dayNumber + 1) * 10, tomorrow.serial)
    }

    @Test
    fun theTrialCardShowsTheDayBeforeAndOnTheLastDay() {
        val zone = paris
        val end = at("2026-12-14T10:00")
        assertNull(TrialNotice.at(end, at("2026-12-12T23:00"), zone))
        assertEquals(TrialNotice.TOMORROW, TrialNotice.at(end, at("2026-12-13T00:30"), zone))
        assertEquals(TrialNotice.TODAY, TrialNotice.at(end, at("2026-12-14T08:00"), zone))
        assertNull(TrialNotice.at(end, at("2026-12-14T10:01"), zone))
        assertNull(TrialNotice.at(null, at("2026-12-14T08:00"), zone))
    }
}
