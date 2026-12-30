package com.vikstudios.bovary

import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Streak
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.WordPicker
import com.vikstudios.bovary.data.fillTemplate
import com.vikstudios.bovary.data.tr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.Locale

class FoundationsTest {
    @Test fun templatesFillInOrderByPositionAndKeepPercentSigns() {
        assertEquals("Free for 3 days, then 19,99 € per year",
            fillTemplate("Free for %@ days, then %@ per %@", listOf("3", "19,99 €", "year")))
        assertEquals("-25%", fillTemplate("-%@%%", listOf("25")))
        assertEquals("b a", fillTemplate("%2\$@ %1\$@", listOf("a", "b")))
        assertEquals("100%", fillTemplate("%@%%", listOf("100")))
    }

    @Test fun trUsesTheTableAndFallsBackToEnglish() {
        Translations.use(AppLanguage.FRENCH, mapOf("%@ a day" to "%@ par jour"))
        assertEquals("10 par jour", tr("%@ a day", "10"))
        assertEquals("Untranslated", tr("Untranslated"))
        Translations.use(AppLanguage.ENGLISH, emptyMap())
    }

    @Test fun everyTranslationFileKeepsThePlaceholdersOfItsKey() {
        val folder = File("../../Bovary")
        val files = folder.listFiles { file -> file.name.startsWith("strings_") }.orEmpty()
        assertEquals("every language but English, the key itself", AppLanguage.entries.size - 1, files.size)
        for (file in files) {
            val table = Translations.parse(file.readText())
            for ((key, value) in table) {
                val wanted = Regex("%@").findAll(key).count()
                val found = Regex("%@|%[0-9]\\$@").findAll(value).count()
                assertEquals("${file.name}: $key", wanted, found)
            }
        }
    }

    @Test fun deviceLanguageFollowsTheIosRules() {
        assertEquals(AppLanguage.PORTUGUESE_PORTUGAL, AppLanguage.device(Locale.forLanguageTag("pt-PT")))
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, AppLanguage.device(Locale.forLanguageTag("pt")))
        assertEquals(AppLanguage.NORWEGIAN, AppLanguage.device(Locale.forLanguageTag("nn-NO")))
        assertEquals(AppLanguage.HEBREW, AppLanguage.device(Locale("iw")))
        assertEquals(AppLanguage.CHINESE, AppLanguage.device(Locale.forLanguageTag("zh-CN")))
        assertEquals(AppLanguage.CHINESE, AppLanguage.device(Locale.forLanguageTag("zh")))
        assertEquals(AppLanguage.CHINESE, AppLanguage.device(Locale.forLanguageTag("zh-Hans-HK")))
        assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.device(Locale.forLanguageTag("zh-TW")))
        assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.device(Locale.forLanguageTag("zh-HK")))
        assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.device(Locale.forLanguageTag("zh-MO")))
        assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.device(Locale.forLanguageTag("zh-Hant-US")))
        assertEquals(AppLanguage.KOREAN, AppLanguage.device(Locale.forLanguageTag("ko-KR")))
        assertEquals(AppLanguage.SPANISH, AppLanguage.device(Locale.forLanguageTag("es-ES")))
        assertEquals(AppLanguage.SPANISH_LATAM, AppLanguage.device(Locale.forLanguageTag("es-MX")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.device(Locale.forLanguageTag("th-TH")))
        assertTrue(AppLanguage.ARABIC.isRightToLeft)
        assertFalse(AppLanguage.FRENCH.isRightToLeft)
    }

    @Test fun dayNumbersMatchTheIosCalendar() {
        // 1 January 1970 is day 719 163, as `DayNumber` counts it on iOS.
        assertEquals(719_163L, Days.ordinal(LocalDate.of(1970, 1, 1)))
        assertEquals(Days.ordinal(LocalDate.of(2026, 12, 2)) + 1, Days.ordinal(LocalDate.of(2026, 12, 3)))
    }

    @Test fun theFeedHasTwentyDifferentWordsThatChangeEachDay() {
        val all = (0 until 404).toList()
        val today = WordPicker.feed(all, 739_954)
        assertEquals(20, today.size)
        assertEquals(20, today.toSet().size)
        assertEquals(WordPicker.wordOfTheDay(all, 739_954), today.first())
        assertTrue(today != WordPicker.feed(all, 739_955))
        // 37 shares a factor with 74 words: the step moves on to 39.
        assertEquals(20, WordPicker.feed((0 until 74).toList(), 5).toSet().size)
        assertEquals(listOf(0, 1, 2), WordPicker.feed(listOf(0, 1, 2), 0).sorted())
    }

    @Test fun aDownloadedCatalogueFollowsTheBundledOrder() {
        fun word(text: String) = Word(text)
        val bundled = listOf(word("c"), word("a"), word("b"))
        val downloaded = listOf(word("z"), word("a"), word("b"), word("y"), word("c"))
        assertEquals(listOf("c", "a", "b", "y", "z"), WordPicker.orderLike(downloaded, bundled).map { it.text })
        assertEquals("a shipped word missing online is kept", listOf("c", "a", "b", "z"),
            WordPicker.orderLike(listOf(word("z"), word("b")), bundled).map { it.text })
    }

    @Test fun nineTopicsOutOfTenAreForSubscribers() {
        assertEquals(10, Topic.all.size)
        assertEquals(listOf("emotions"), Topic.all.filter { !it.isLocked(premium = false) }.map { it.slug })
        assertTrue(Topic.all.none { it.isLocked(premium = true) })
        val filters = FeedFilter.topics
        assertEquals(9, filters.count { it.isLocked(premium = false) })
        assertTrue(filters.none { it.isLocked(premium = true) })
        assertTrue((FeedFilter.levels + FeedFilter.personal + FeedFilter.everything).none { it.locked })
    }

    @Test fun theFeedStartsWithTheMembersTopicsThenTheirLevel() {
        val words = listOf(
            Word("plain", level = 1, topics = listOf("science")),
            Word("level", level = 2, topics = listOf("science")),
            Word("topic", level = 1, topics = listOf("nature")),
            Word("both", level = 2, topics = listOf("nature")),
        )
        assertEquals(listOf("both", "topic", "level", "plain"),
            FeedFilter.rankForMember(words, level = 2, topics = setOf("nature")).map { it.text })
    }

    @Test fun theStreakCountsBackFromTodayOrYesterday() {
        val today = LocalDate.of(2026, 12, 2)
        assertEquals(3, Streak.count(setOf("2026-11-30", "2026-12-01", "2026-12-02"), today))
        assertEquals(2, Streak.count(setOf("2026-11-30", "2026-12-01"), today))
        assertEquals(0, Streak.count(setOf("2026-11-30"), today))
    }
}
