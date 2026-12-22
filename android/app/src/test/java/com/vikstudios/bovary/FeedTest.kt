package com.vikstudios.bovary

import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Dice
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.FeedQuiz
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

    @Test fun aLessonStandsForItsWordAndAGreatSpeechComesAfterTheThird() {
        val words = catalogue(8)
        val told = mapOf("word1" to Lesson("word1"), "word5" to Lesson("word5"))
        val stories = listOf(Lesson("speech-a", kind = "speech"), Lesson("speech-b", kind = "speech"))
        val items = FeedItem.lessons(words, stories) { told[it] }
        val keys = items.map { it.key }
        assertEquals(listOf("word0", "lesson:word1", "word2", "lesson:speech-a", "word3", "word4", "lesson:word5",
            "word6", "word7"), keys)
        // Never after the last word.
        assertEquals("lesson:speech-a", FeedItem.lessons(words.take(4), stories) { null }[3].key)
        assertEquals(3, FeedItem.lessons(words.take(3), stories) { null }.size)
    }

    @Test fun somethingToPlayWithComesAfterEverySecondWord() {
        Catalog.use(catalogue(60))
        val words = Catalog.all.take(8)
        val idioms = listOf(idiom("a"), idiom("b"))
        val items = FeedItem.layout(words, idioms, history = emptySet())
        val kinds = items.map {
            when (it) {
                is FeedItem.OfWord -> "w"
                is FeedItem.OfIdiom -> "e"
                is FeedItem.OfQuiz -> if (it.quiz.kind == FeedQuiz.Kind.GUESS) "g" else "r"
                is FeedItem.OfLesson -> "l"
                is FeedItem.OfCuriosity -> "c"
                is FeedItem.Again -> "+"
            }
        }
        assertEquals(listOf("w", "w", "g", "w", "w", "e", "w", "w", "r", "w", "w"), kinds)
        // The question asks back a word just seen; the word to guess is a new one.
        assertEquals(words[4], (items[8] as FeedItem.OfQuiz).quiz.word)
        assertTrue((items[2] as FeedItem.OfQuiz).quiz.word !in words)
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    @Test fun aQuestionAlwaysHasTheSameThreeChoicesWithTheAnswerAmongThem() {
        Catalog.use(catalogue(60))
        val word = Catalog.all[7]
        for (kind in FeedQuiz.Kind.entries) {
            val quiz = FeedQuiz(3, word, kind)
            assertEquals(3, quiz.options.size)
            assertEquals(3, quiz.options.toSet().size)
            assertTrue(quiz.answer in quiz.options)
            assertEquals(quiz.options, FeedQuiz(3, word, kind).options)
        }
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
