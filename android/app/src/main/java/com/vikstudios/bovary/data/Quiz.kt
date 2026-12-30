package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.ui.components.LessonText
import kotlin.math.abs

// The pieces shared by the levels and the games (`Quiz.swift`): the
// quotations the quizzes ask about, and the member's lives.

/** A quotation of the catalogue, as the quizzes ask it. */
data class QuoteItem(
    val id: String,
    /** The words as said, without their marks. */
    val text: String,
    /** Their translation, when they were said in another language. */
    val translation: String?,
    val author: String,
    /** The year or the date, when the lesson gives one. */
    val date: String,
    /** The lesson's hook and first paragraph: the story behind the words. */
    val story: String,
    /** Where it was said and the work it comes from: "Paris · Le Cid, acte II". */
    val origin: String = "",
)

/** The quotation lessons of the language being learned, turned into what a question needs. */
object QuoteBank {
    private var cache: Pair<List<Lesson>, List<QuoteItem>>? = null

    val all: List<QuoteItem>
        get() {
            val lessons = LessonCatalog.all
            cache?.let { if (it.first === lessons) return it.second }
            val quotes = lessons.filter { it.kind == Lesson.QUOTE }.mapNotNull(::item)
            cache = lessons to quotes
            return quotes
        }

    fun lesson(quote: QuoteItem): Lesson? = LessonCatalog.all.firstOrNull { it.id == quote.id }

    /** Whether there are enough quotations, with enough different authors, to ask about them. */
    val playable: Boolean get() = all.map { it.author }.toSet().size >= 4

    private fun plain(text: String) = LessonText.plain(text).trim { it in "«»“”„「」\"'‹› \u00A0\n" }

    private fun item(lesson: Lesson): QuoteItem? {
        val step = lesson.steps.firstOrNull { it.type == "quote" }
        val text = plain(step?.quote ?: lesson.title)
        if (text.isEmpty() || text.length > 260) return null
        val translation = step?.text?.let(::plain)?.takeIf { it.isNotEmpty() && it != text }
        // "Jules César, 47 av. J.-C.", "孔子，約西元前五世紀": the author, then the date.
        val mark = listOf(", ", "，", "、").firstOrNull { it in lesson.hand }.orEmpty()
        val comma = if (mark.isEmpty()) -1 else lesson.hand.lastIndexOf(mark)
        val tail = if (comma >= 0) lesson.hand.substring(comma + mark.length) else ""
        val dated = tail.any { it.isDigit() || it in "年代紀纪" }
        val author = (if (dated) lesson.hand.substring(0, comma) else lesson.hand).trim()
        if (author.isEmpty()) return null
        val first = lesson.steps.firstOrNull { it.type == "text" }?.text?.let(::plain).orEmpty()
        val story = listOf(plain(lesson.hook), first).filter { it.isNotEmpty() }.joinToString("\n\n")
        return QuoteItem(lesson.id, text, translation, author, if (dated) tail else "", story,
            listOfNotNull(lesson.context?.place, lesson.context?.work).joinToString(" · "))
    }

    /** Whether a text is written without spaces between words (Japanese, Chinese). */
    fun isIdeographic(text: String): Boolean = text.any { it.code in 0x3040..0x30FF || it.code in 0x4E00..0x9FFF }

    private fun words(text: String): List<String> = text.split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.length >= 5 }

    /** The text with its longest word taken out, and that word: the one to find. */
    fun gap(quote: QuoteItem): Pair<String, String>? {
        if (isIdeographic(quote.text)) return null
        val word = words(quote.text).maxByOrNull { it.length } ?: return null
        return quote.text.replaceFirst(word, "_____") to word
    }

    /** Words of other quotations close in length to the one taken out. */
    fun gapDecoys(word: String, count: Int): List<String> {
        val pool = all.flatMap { words(it.text) }.filter { !it.equals(word, ignoreCase = true) }.distinct().shuffled()
        val close = pool.filter { abs(it.length - word.length) <= 3 }
        val picked = (if (close.size >= count) close else pool).distinctBy { it.lowercase() }.take(count)
        if (picked.size == count) return picked
        return (picked + Catalog.all.map { it.text }.filter { it !in picked && it != word }.shuffled()).take(count)
    }

    /** Other authors of the catalogue, never the right one. */
    fun otherAuthors(author: String, count: Int): List<String> =
        (all.map { it.author }.toSet() - author).shuffled().take(count)
}

/**
 * The member's lives on the path: five, one lost for each wrong answer, one
 * back every half hour. Reading a lesson or finishing a review gives one back
 * at once. Subscribers never run out.
 */
object Lives {
    const val CAPACITY = 5
    const val REFILL_MS = 30 * 60 * 1000L

    private const val COUNT_KEY = "livesCount"
    private const val SINCE_KEY = "livesSince"

    var count by mutableIntStateOf(CAPACITY)
        private set

    /** Since when the next life is being earned back, while some are missing; 0 otherwise. */
    private var since by mutableLongStateOf(0L)

    fun load() {
        count = Prefs.int(COUNT_KEY, CAPACITY).coerceIn(0, CAPACITY)
        since = Prefs.long(SINCE_KEY, 0L)
        refresh()
    }

    val unlimited: Boolean get() = Subscriptions.isPremium

    val isEmpty: Boolean get() = !unlimited && count <= 0

    /** Lives earned back by waiting. */
    fun refresh(now: Long = System.currentTimeMillis()) {
        if (count >= CAPACITY) {
            if (since != 0L) { since = 0L; save() }
            return
        }
        if (since == 0L) {
            since = now
            save()
            return
        }
        val gained = ((now - since) / REFILL_MS).toInt()
        if (gained <= 0) return
        count = minOf(CAPACITY, count + gained)
        since = if (count < CAPACITY) since + gained * REFILL_MS else 0L
        save()
    }

    /** Milliseconds until the next life, while some are missing. */
    fun nextIn(now: Long = System.currentTimeMillis()): Long? =
        if (count >= CAPACITY || since == 0L) null else maxOf(0L, REFILL_MS - (now - since))

    fun lose(now: Long = System.currentTimeMillis()) {
        if (unlimited) return
        refresh(now)
        if (count == CAPACITY) since = now
        count = maxOf(0, count - 1)
        save()
        Analytics.track("life_lost", mapOf("left" to count))
    }

    fun gain(lives: Int = 1, source: String) {
        refresh()
        count = minOf(CAPACITY, count + lives)
        if (count == CAPACITY) since = 0L
        save()
        Analytics.track("life_gained", mapOf("source" to source, "count" to count))
    }

    fun reset() {
        count = CAPACITY
        since = 0L
        save()
    }

    private fun save() {
        Prefs.putInt(COUNT_KEY, count)
        if (since == 0L) Prefs.remove(SINCE_KEY) else Prefs.putLong(SINCE_KEY, since)
    }
}
