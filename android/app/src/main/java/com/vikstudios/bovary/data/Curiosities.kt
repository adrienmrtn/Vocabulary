package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlin.math.abs

/**
 * A question about a word of the chosen language ("Why is a bad film a
 * turnip?") and its true answer, told in a few short chapters. Written for
 * each language about its own words, never translated: the bundled
 * `curiosities_<code>.json`, as on iOS (`Curiosities.swift`).
 */
@Serializable
data class Curiosity(
    val id: String,
    val question: String,
    val word: String = "",
    val theme: String = "",
    val level: Int = 1,
    val answer: List<Idiom.Chapter> = emptyList(),
    val takeaway: String = "",
    /** The lesson whose story answers the question, when there is one. */
    val lesson: String? = null,
) {
    /** The lesson that tells the answer, if the language has it. */
    val story: Lesson? get() = lesson?.takeIf { it.isNotEmpty() }?.let { id -> LessonCatalog.all.firstOrNull { it.id == id } }

    /** The word of the dictionary the question is about, if it is one. */
    val related: Word? get() = if (word.isEmpty()) null else Catalog.word(word)
}

object CuriosityCatalog {
    private var cache: Pair<String, List<Curiosity>>? = null

    /** For tests. */
    fun use(code: String, items: List<Curiosity>) {
        cache = code to items
    }

    val all: List<Curiosity>
        get() {
            val code = Translations.language.code
            cache?.let { if (it.first == code) return it.second }
            val context = Catalog.appContext ?: return emptyList()
            val items = runCatching {
                parse(context.assets.open("curiosities_$code.json").bufferedReader().use { it.readText() })
            }.getOrDefault(emptyList())
            cache = code to items
            return items
        }

    /** One broken entry does not empty the whole file. */
    fun parse(text: String): List<Curiosity> = (Catalog.json.parseToJsonElement(text) as JsonArray).mapNotNull {
        runCatching { Catalog.json.decodeFromJsonElement(Curiosity.serializer(), it) }.getOrNull()
    }.filter { it.answer.isNotEmpty() }

    /** Today's questions: unanswered ones first, closest to the member's level, in an order that turns every day. */
    fun today(count: Int, level: Int, day: Long = Days.todayOrdinal(), read: Set<String> = CuriosityProgress.read): List<Curiosity> {
        val items = all
        if (items.isEmpty()) return emptyList()
        val shift = ((day * 5) % items.size).toInt()
        return items.withIndex().sortedWith(
            compareBy<IndexedValue<Curiosity>> { if (it.value.id in read) 1 else 0 }
                .thenBy { if (level == 0) 0 else abs(it.value.level - level) }
                .thenBy { (it.index + items.size - shift) % items.size }
        ).take(count).map { it.value }
    }
}

/** Which answers were discovered and which questions were liked. Kept on this device. */
object CuriosityProgress {
    private const val READ_KEY = "curiositiesRead"
    private const val LIKED_KEY = "curiositiesLiked"

    var read by mutableStateOf(Prefs.list(READ_KEY).toSet())
        private set
    var liked by mutableStateOf(Prefs.list(LIKED_KEY).toSet())
        private set

    fun markRead(id: String) {
        if (id in read) return
        read = read + id
        Prefs.putList(READ_KEY, read)
        League.add(10)
        Rewards.check()
    }

    fun toggleLiked(id: String) {
        liked = if (id in liked) liked - id else liked + id
        Prefs.putList(LIKED_KEY, liked)
    }

    /** Forget it all, with the rest of the member's data. */
    fun reset() {
        read = emptySet()
        liked = emptySet()
        Prefs.remove(READ_KEY)
        Prefs.remove(LIKED_KEY)
    }
}
