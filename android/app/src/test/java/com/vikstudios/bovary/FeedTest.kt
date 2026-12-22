package com.vikstudios.bovary

import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.Dice
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.Lesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FeedTest {
    private fun catalogue(count: Int, level: (Int) -> Int = { 1 + it % 3 }) = (0 until count).map {
        Word("word$it", level = level(it), partOfSpeech = if (it % 2 == 0) "n." else "adj.", meaning = "meaning $it",
            example = "An example with word$it.", topics = listOf(if (it % 5 == 0) "nature" else "science"))
    }

    @Test fun theUnfilteredFeedKeepsToTheDifficultyAndShowsNewWordsFirst() {
        val all = catalogue(90)
        val seen = setOf("word2", "word5", "word8")
        val feed = FeedFilter.everyday(all, day = 739_000, level = 3, topics = setOf("nature"), seen = seen, today = null)
        assertEquals(20, feed.size)
        assertTrue(feed.all { it.level == 3 })
        assertTrue(feed.none { it.text in seen })
        assertEquals(feed.size, feed.map { it.text }.toSet().size)
        // The words of the member's topics come before the others.
        val onTopic = feed.indexOfLast { it.topics!!.contains("nature") }
        val offTopic = feed.indexOfFirst { !it.topics!!.contains("nature") }
        assertTrue(onTopic < offTopic)
    }

    @Test fun todaysWordOpensTheFeedWhateverItsLevel() {
        val all = catalogue(90)
        val today = all[4]
        assertEquals(today, FeedFilter.everyday(all, 739_000, level = 0, topics = emptySet(), seen = emptySet(), today = today).first())
        val hard = FeedFilter.everyday(all, 739_000, level = 3, topics = emptySet(), seen = emptySet(), today = all[0])
        assertEquals("word0", hard.first().text)
        assertTrue(hard.drop(1).all { it.level == 3 })
        assertEquals(20, hard.size)
    }

    @Test fun aLevelWithTooFewWordsBorrowsFromTheOthers() {
        val all = catalogue(30) { if (it < 5) 3 else 1 }
        val feed = FeedFilter.everyday(all, 739_000, level = 3, topics = emptySet(), seen = emptySet(), today = null)
        assertEquals(20, feed.size)
    }

    private fun kinds(items: List<FeedItem>) = items.joinToString("") {
        when (it.base) {
            is FeedItem.OfWord -> "w"
            is FeedItem.OfLesson -> "l"
            is FeedItem.OfIdiom -> "e"
            is FeedItem.OfCuriosity -> "c"
            is FeedItem.Again -> "+"
        }
    }

    @Test fun storiesExpressionsAndQuestionsComeInAmongTheWords() {
        val words = catalogue(20)
        val told = mapOf("word1" to Lesson("word1"))
        val stories = List(5) { Lesson("speech-$it", kind = Lesson.SPEECH) }
        val idioms = List(5) { idiom("$it") }
        val questions = List(5) { Curiosity("$it", "Why $it?") }
        val items = FeedItem.layout(words, stories, idioms, questions) { told[it] }
        // Questions after the words 1, 7, 13, 19; stories after 3, 9, 15; expressions after 5, 10, 15.
        assertEquals("wclwlwwewwcwwlwewwwcwwlewwwwcw", kinds(items))
        assertEquals("lesson:word1", items[2].key)
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    @Test fun nothingComesAfterTheLastWordNorFromEmptyLists() {
        val stories = listOf(Lesson("speech", kind = Lesson.SPEECH))
        assertEquals(3, FeedItem.layout(catalogue(3), stories, listOf(idiom("a")), emptyList()) { null }.size)
        assertEquals("wwwwwwww", kinds(FeedItem.layout(catalogue(8), emptyList(), emptyList(), emptyList()) { null }))
    }

    @Test fun thePagesAddedBelowGoRoundEveryListAndKeepKeysOfTheirOwn() {
        val words = catalogue(4)
        val stories = List(2) { Lesson("speech-$it", kind = Lesson.SPEECH) }
        val idioms = List(3) { idiom("$it") }
        val questions = List(3) { Curiosity("$it", "Why $it?") }
        val tail = FeedItem.Tail(story = 1, idiom = 2, curiosity = 0)
        val first = tail.next(words, stories, idioms, questions) { null }
        assertEquals("wcwwlwwewwlcwwlwe".length, first.size)
        assertEquals("wcwwlwwewlwcwwlwe", kinds(first))
        assertEquals("lesson:speech-1#5", first[4].key)
        assertEquals("idiom:2#8", first[7].key)
        val both = first + tail.next(words, stories, idioms, questions) { null }
        assertEquals(both.size, both.map { it.key }.toSet().size)
        // The words go on where the first batch stopped.
        assertEquals("word2", (both[first.size].base as FeedItem.OfWord).word.text)
        assertTrue(tail.next(emptyList(), stories, idioms, questions) { null }.isEmpty())
    }

    @Test fun theDiceRollTheSameWayForTheSameText() {
        val first = Dice("fresh7394")
        val second = Dice("fresh7394")
        repeat(10) { assertEquals(first(17), second(17)) }
        val roll = Dice("x")
        repeat(100) { assertTrue(roll(5) in 0 until 5) }
    }

    @Test fun anExpressionOffersItsMeaningAmongTwoOthers() {
        ExpressionCatalog.use(Translations.language.code, listOf(idiom("a"), idiom("b"), idiom("c"), idiom("d")))
        val (options, answer) = ExpressionCatalog.choices(idiom("b"))
        assertEquals(3, options.size)
        assertEquals("meaning b", options[answer])
        assertEquals(options to answer, ExpressionCatalog.choices(idiom("b")))
        // Unread ones come first.
        val today = ExpressionCatalog.today(2, level = 0, day = 739_000, read = setOf("a", "b", "c"))
        assertEquals("d", today.first().id)
    }

    @Test fun everyBundledExpressionFileReads() {
        val files = File("../../Bovary").listFiles { file -> file.name.startsWith("expressions_") }.orEmpty()
        assertEquals(AppLanguage.entries.size, files.size)
        for (file in files) {
            val items = Catalog.json.decodeFromString<List<Idiom>>(file.readText())
            assertTrue(file.name, items.isNotEmpty())
            for (item in items) {
                assertTrue(item.id, item.story.isNotEmpty())
                item.quiz?.let { assertTrue(item.id, it.answer in it.choices.indices) }
            }
        }
    }

    private fun idiom(id: String) = Idiom(id = id, expression = "expression $id", meaning = "meaning $id",
        story = listOf(Idiom.Chapter("title", "text")))
}
