package com.vikstudios.bovary.data

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Spaced review, the simple way: each word sits in a box from 0 to 5. A right
 * answer moves it up, a wrong one sends it back to 0, and low boxes come back first.
 */
object ReviewStore {
    private const val KEY = "reviewBoxes"
    private val serializer = MapSerializer(String.serializer(), Int.serializer())
    private var boxes: Map<String, Int> = emptyMap()

    fun load() {
        boxes = Prefs.string(KEY)?.let { runCatching { Json.decodeFromString(serializer, it) }.getOrNull() }
            ?: emptyMap()
    }

    private fun save() = Prefs.putString(KEY, Json.encodeToString(serializer, boxes))

    fun record(lemma: String, correct: Boolean) {
        boxes = boxes + (lemma to if (correct) minOf((boxes[lemma] ?: 0) + 1, 5) else 0)
        save()
        UserStore.reviewChanged()
    }

    val allBoxes: Map<String, Int> get() = boxes

    /** Take the boxes restored from the server. */
    fun replace(restored: Map<String, Int>) {
        boxes = restored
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

    fun best(mode: String): Int = Prefs.int("best_$mode", 0)

    fun saveBest(score: Int, mode: String) {
        if (score > best(mode)) Prefs.putInt("best_$mode", score)
    }
}
