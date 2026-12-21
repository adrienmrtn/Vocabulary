package com.vikstudios.bovary.data

import androidx.compose.runtime.mutableStateOf
import com.vikstudios.bovary.ui.lessons.Lesson
import kotlinx.serialization.Serializable

/**
 * An idiom of the chosen language with the true story of how it was born.
 * Written for each language from its own history, never translated: the
 * bundled `expressions_<code>.json`, as on iOS (`Expressions.swift`).
 */
@Serializable
data class Idiom(
    val id: String,
    val expression: String,
    val meaning: String,
    val level: Int = 1,
    val theme: String = "",
    val era: String = "",
    val hook: String = "",
    val story: List<Chapter> = emptyList(),
    val today: String = "",
    val examples: List<String> = emptyList(),
    val quiz: Quiz? = null,
) {
    @Serializable
    data class Chapter(val title: String, val text: String)

    @Serializable
    data class Quiz(val question: String, val choices: List<String>, val answer: Int)
}

object ExpressionCatalog {
    /** When off, the feed shows words and questions only. */
    const val ENABLED = true

    private var cache: Pair<String, List<Idiom>>? = null

    /** For tests. */
    fun use(code: String, items: List<Idiom>) {
        cache = code to items
    }

    val all: List<Idiom>
        get() {
            val code = Translations.language.code
            cache?.let { if (it.first == code) return it.second }
            val context = Catalog.appContext ?: return emptyList()
            val items = runCatching {
                val text = context.assets.open("expressions_$code.json").bufferedReader().use { it.readText() }
                Catalog.json.decodeFromString<List<Idiom>>(text)
            }.getOrDefault(emptyList())
            cache = code to items
            return items
        }

    /** Today's expressions: unread ones first, closest to the member's level, changing every day. */
    fun today(count: Int, level: Int, day: Long = Days.todayOrdinal(), read: Set<String> = ExpressionProgress.read): List<Idiom> {
        if (!ENABLED) return emptyList()
        val items = all
        if (items.isEmpty()) return emptyList()
        val size = items.size
        val shift = ((day * 3) % size).toInt()
        return items.withIndex().sortedWith(
            compareBy<IndexedValue<Idiom>> { if (it.value.id in read) 1 else 0 }
                .thenBy { if (level == 0) 0 else kotlin.math.abs(it.value.level - level) }
                .thenBy { (it.index + size - shift) % size }
        ).take(count).map { it.value }
    }

    /**
     * Three meanings to choose from for an expression: its own and two of
     * other expressions, always the same ones in the same order for it.
     */
    fun choices(item: Idiom): Pair<List<String>, Int> {
        val roll = Dice(item.id)
        val pool = all.filter { it.id != item.id && it.meaning != item.meaning }.map { it.meaning }.toMutableList()
        val options = mutableListOf<String>()
        while (options.size < 2 && pool.isNotEmpty()) {
            options.add(pool.removeAt(roll(pool.size)))
        }
        val answer = roll(options.size + 1)
        options.add(answer, item.meaning)
        return options to answer
    }
}

/** Which stories were opened and which quizzes were answered. Kept on this device, under the iOS keys. */
object ExpressionProgress {
    private const val READ_KEY = "expressionsRead"
    private const val QUIZ_KEY = "expressionQuizzesRight"

    /** A Compose state, so the feed's page says "Already read" once the story is closed. */
    private val readState by lazy {
        mutableStateOf(Prefs.string(READ_KEY)?.split('\n')?.filter { it.isNotEmpty() }?.toSet() ?: emptySet())
    }

    val read: Set<String> get() = readState.value

    val quizzesRight: Int get() = Prefs.int(QUIZ_KEY, 0)

    fun markRead(id: String) {
        val ids = read
        if (id in ids) return
        val updated = ids + id
        readState.value = updated
        Prefs.putString(READ_KEY, updated.joinToString("\n"))
    }

    fun quizAnswered(right: Boolean) {
        if (!right) return
        Prefs.putInt(QUIZ_KEY, quizzesRight + 1)
    }
}

/**
 * A small seeded generator, as the iOS app's: the same text always gives
 * the same rolls, so a question keeps its choices in the same order.
 */
class Dice(text: String) {
    private var seed: ULong = 5381uL

    init {
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            seed = seed * 33uL + (byte.toInt() and 0xFF).toULong()
        }
    }

    operator fun invoke(bound: Int): Int {
        seed = seed * 6364136223846793005uL + 1442695040888963407uL
        return ((seed shr 33) % maxOf(bound, 1).toULong()).toInt()
    }
}

/** A word asked in the feed: either one seen a moment ago, or a new one to guess. */
data class FeedQuiz(val slot: Int, val word: Word, val kind: Kind) {
    enum class Kind(val id: String) {
        /** A word seen a moment ago: its meaning is given, the word is chosen. */
        RECALL("recall"),
        /** A word not met yet: the word is given, its meaning is guessed. */
        GUESS("guess"),
    }

    val answer: String get() = if (kind == Kind.RECALL) word.text else word.meaning

    /** The same question always has the same choices in the same order, so nothing here is random. */
    val options: List<String> = run {
        val roll = Dice("${kind.id}$slot${word.text}")
        val others = Catalog.all.filter {
            it.text != word.text && it.text !in word.synonyms && word.text !in it.synonyms && it.meaning != word.meaning
        }
        val close = others.filter { it.partOfSpeech == word.partOfSpeech }
        val source = if (close.size >= 2) close else others
        val pool = (if (kind == Kind.RECALL) source.map { it.text } else source.map { it.meaning })
            .toSet().sorted().toMutableList()
        val picked = mutableListOf<String>()
        while (picked.size < 2 && pool.isNotEmpty()) {
            picked.add(pool.removeAt(roll(pool.size)))
        }
        // The right answer goes to a place of its own.
        picked.add(roll(picked.size + 1), answer)
        picked
    }

    companion object {
        /** A word to guess: one the member has not met, from today's turn of the catalogue, at their level first. */
        fun fresh(slot: Int, excluding: Set<String>, day: Long = Days.todayOrdinal()): Word? {
            val roll = Dice("fresh$day$slot")
            val level = WordDifficulty.level
            val unseen = Catalog.all.filter { it.text !in excluding && it.meaning.isNotEmpty() }
            val fitting = unseen.filter { level == 0 || it.level == level }
            val pool = if (fitting.size >= 10) fitting else unseen
            if (pool.isEmpty()) return null
            return pool[roll(pool.size)]
        }
    }
}

/** One page of the home feed. */
sealed interface FeedItem {
    val key: String

    data class OfWord(val word: Word) : FeedItem {
        override val key: String get() = word.text
    }

    data class OfIdiom(val idiom: Idiom) : FeedItem {
        override val key: String get() = IDIOM_PREFIX + idiom.id
    }

    data class OfQuiz(val quiz: FeedQuiz) : FeedItem {
        override val key: String get() = QUIZ_PREFIX + quiz.slot
    }

    /** A word or a great speech told with pictures. */
    data class OfLesson(val lesson: Lesson) : FeedItem {
        override val key: String get() = LESSON_PREFIX + lesson.id
    }

    companion object {
        const val IDIOM_PREFIX = "idiom:"
        const val QUIZ_PREFIX = "quiz:"
        const val LESSON_PREFIX = "lesson:"

        /**
         * The feed of a language that has lessons, as on iOS: the words, each
         * as its illustrated lesson when it has one, and a great speech after
         * the third word, the ninth, the fifteenth. Never after the last word.
         */
        fun lessons(words: List<Word>, stories: List<Lesson>, told: (String) -> Lesson?): List<FeedItem> {
            val result = mutableListOf<FeedItem>()
            val pending = ArrayDeque(stories)
            words.forEachIndexed { index, word ->
                val lesson = told(word.text)
                result.add(if (lesson != null) OfLesson(lesson) else OfWord(word))
                val shown = index + 1
                if (shown >= words.size) return@forEachIndexed
                if (shown % 6 == 3) pending.removeFirstOrNull()?.let { result.add(OfLesson(it)) }
            }
            return result
        }

        /**
         * The words, and after every second one something to play with, in
         * turn: a new word to guess, an expression and its story, a question
         * on a word seen a moment ago, another expression. Never after the last word.
         */
        fun layout(words: List<Word>, idioms: List<Idiom>, history: Set<String>): List<FeedItem> {
            val result = mutableListOf<FeedItem>()
            val pending = ArrayDeque(idioms)
            val excluded = words.map { it.text }.toMutableSet().apply { addAll(history) }
            words.forEachIndexed { index, word ->
                result.add(OfWord(word))
                val shown = index + 1
                if (shown % 2 != 0 || shown >= words.size) return@forEachIndexed
                when ((shown / 2 - 1) % 4) {
                    0 -> FeedQuiz.fresh(index, excluded)?.let { fresh ->
                        excluded.add(fresh.text)
                        result.add(OfQuiz(FeedQuiz(index, fresh, FeedQuiz.Kind.GUESS)))
                    }
                    2 -> if (index >= 1) result.add(OfQuiz(FeedQuiz(index, words[index - 1], FeedQuiz.Kind.RECALL)))
                    else -> pending.removeFirstOrNull()?.let { result.add(OfIdiom(it)) }
                }
            }
            return result
        }
    }
}
