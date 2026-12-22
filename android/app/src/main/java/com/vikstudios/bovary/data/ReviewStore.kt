package com.vikstudios.bovary.data

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Spaced review, the simple way: each word sits in a box from 0 to 5. A right
 * answer moves it up, a wrong one sends it back to 0, and low boxes come back first.
 */
object ReviewStore {
    private const val KEY = "reviewBoxes"
    private val serializer = MapSerializer(String.serializer(), Int.serializer())
    private const val DATES_KEY = "reviewDates"
    private val dateSerializer = MapSerializer(String.serializer(), String.serializer())
    private var boxes: Map<String, Int> = emptyMap()

    /** The day each word was last asked, "yyyy-MM-dd". Kept on this device. */
    private var dates: Map<String, String> = emptyMap()

    fun load() {
        boxes = Prefs.string(KEY)?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() }
            ?: emptyMap()
        dates = Prefs.string(DATES_KEY)?.let { runCatching { Json.decodeFromString(dateSerializer, it) }.getOrNull() }
            ?: emptyMap()
    }

    private fun save() {
        Prefs.putString(KEY, Json.encodeToString(serializer, boxes))
        Prefs.putString(DATES_KEY, Json.encodeToString(dateSerializer, dates))
    }

    fun record(lemma: String, correct: Boolean) {
        boxes = boxes + (lemma to if (correct) minOf((boxes[lemma] ?: 0) + 1, 5) else 0)
        dates = dates + (lemma to Days.today().toString())
        save()
        MissedWords.note(lemma, correct)
        UserStore.reviewChanged()
    }

    val allBoxes: Map<String, Int> get() = boxes

    /** Take the boxes restored from the server. */
    fun replace(restored: Map<String, Int>) {
        boxes = restored
        if (restored.isEmpty()) dates = emptyMap()
        save()
    }

    /** Words to ask next: missed ones first, then today's words, then the rest. */
    fun pick(count: Int, pool: List<Word>? = null): List<Word> {
        val source = pool ?: Catalog.all
        val missed = source.filter { boxes[it.text] == 0 }.shuffled()
        val today = if (pool == null) Catalog.feed.shuffled() else emptyList()
        val rest = source.shuffled().sortedBy { boxes[it.text] ?: 1 }
        val picked = ArrayList<Word>()
        for (word in missed + today + rest) {
            if (word in picked) continue
            picked.add(word)
            if (picked.size == count) break
        }
        return picked
    }

    /** The days a word rests in each box before it is asked again. */
    private val intervals = listOf(0, 1, 3, 7, 14, 30)

    /**
     * The words to review today, the shakiest first: those asked in games,
     * read, liked or saved, once their box has rested long enough. A word in
     * the last box is known and is not asked again.
     */
    fun due(today: LocalDate = Days.today()): List<Word> {
        val state = UserStore.state
        val read = state.history.associate { it.lemma to localDay(it.seenAt) }
        val candidates = boxes.keys + read.keys + state.favorites + state.collections.flatMap { it.words }
        return candidates.mapNotNull { lemma ->
            val word = Catalog.word(lemma) ?: return@mapNotNull null
            val box = boxes[lemma]
            if (box == 5) return@mapNotNull null
            val last = dates[lemma]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: read[lemma]
            val wait = if (box == null) 1 else intervals[box.coerceIn(0, 5)]
            if (last != null && ChronoUnit.DAYS.between(last, today) < wait) null else word to (box ?: 1)
        }.sortedBy { it.second }.map { it.first }
    }

    /** The words well on their way to being known. */
    val anchored: Int get() = boxes.values.count { it >= 3 }

    fun best(mode: String): Int = Prefs.int("best_$mode", 0)

    fun saveBest(score: Int, mode: String) {
        if (score > best(mode)) Prefs.putInt("best_$mode", score)
    }
}
