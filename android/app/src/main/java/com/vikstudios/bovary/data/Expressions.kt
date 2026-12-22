package com.vikstudios.bovary.data

import androidx.compose.runtime.mutableStateOf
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
        mutableStateOf(Prefs.list(READ_KEY).toSet())
    }

    val read: Set<String> get() = readState.value

    val quizzesRight: Int get() = Prefs.int(QUIZ_KEY, 0)

    fun markRead(id: String) {
        val ids = read
        if (id in ids) return
        val updated = ids + id
        readState.value = updated
        Prefs.putList(READ_KEY, updated)
        League.add(30)
        Rewards.check()
    }

    fun quizAnswered(right: Boolean) {
        if (!right) return
        Prefs.putInt(QUIZ_KEY, quizzesRight + 1)
        League.add(15)
        Rewards.check()
    }

    /** Forget it all, with the rest of the member's data. */
    fun reset() {
        readState.value = emptySet()
        Prefs.remove(READ_KEY)
        Prefs.remove(QUIZ_KEY)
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
