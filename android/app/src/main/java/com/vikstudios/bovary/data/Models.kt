package com.vikstudios.bovary.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** One entry of the catalogue, as stored in the bundled `words.json`. */
@Serializable
data class Word(
    @SerialName("lemma") val text: String,
    val level: Int = 1,
    @SerialName("part_of_speech") val partOfSpeech: String = "",
    @SerialName("ipa") val pronunciation: String = "",
    @SerialName("definition") val meaning: String = "",
    val example: String = "",
    val synonyms: List<String> = emptyList(),
    val origin: String = "",
    /** A sentence from a public-domain book that uses the word, when one was found. */
    val quote: String? = null,
    @SerialName("quote_source") val quoteSource: String? = null,
    /** Topic slugs, best fit first. */
    val topics: List<String>? = null,
) {
    /** The meaning with its part of speech, as shown under the word. */
    val definition: String get() = "($partOfSpeech) $meaning"

    /** The word with a capital, as on a dictionary entry. */
    val headword: String get() = text.replaceFirstChar { it.uppercase() }
}

/**
 * The day number the iOS app counts with: `Calendar.ordinality(of: .day, in:
 * .era)` on the Gregorian calendar, which is Julian before 1582. Day 1 is
 * 1 January of year 1 (Julian), so 1 January 1970 is day 719 165.
 */
object Days {
    const val EPOCH_ORDINAL = 719_165L

    fun ordinal(date: LocalDate): Long = date.toEpochDay() + EPOCH_ORDINAL

    fun today(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

    fun todayOrdinal(): Long = ordinal(today())
}

/** The rules that choose words by position, with no Android in them, so they can be tested. */
object WordPicker {
    /**
     * Twenty words for a day. The selection changes each day, stays the same
     * all day, and steps through the catalogue so that levels are mixed.
     */
    fun <T> feed(all: List<T>, day: Long, size: Int = 20): List<T> {
        val count = all.size
        if (count == 0) return emptyList()
        var step = 37
        while (gcd(step, count) != 1) step++
        val start = ((day * dayStep(count)) % count).toInt()
        return (0 until minOf(size, count)).map { all[((start + it.toLong() * step) % count).toInt()] }
    }

    /** Every item of a list, in an order that turns each day and stays the same all day. */
    fun <T> deal(all: List<T>, day: Long): List<T> {
        val count = all.size
        if (count <= 1) return all
        var step = 31
        while (gcd(step, count) != 1) step++
        val start = ((day * 7) % count).toInt()
        return (0 until count).map { all[((start + it.toLong() * step) % count).toInt()] }
    }

    /** Twenty words further each day, or the next step that goes through the whole list before a word comes back. */
    fun dayStep(count: Int): Int {
        var step = 20
        while (gcd(step, count) != 1) step++
        return step
    }

    /** The first word of the day's feed: the widget's word. */
    fun <T> wordOfTheDay(all: List<T>, day: Long): T? =
        if (all.isEmpty()) null else all[((day * dayStep(all.size)) % all.size).toInt()]

    /** Up to twenty words a day among those a filter matches, one after the other. */
    fun <T> window(pool: List<T>, day: Long, size: Int = 20): List<T> {
        if (pool.isEmpty()) return emptyList()
        val start = ((day * 20) % pool.size).toInt()
        return (0 until minOf(size, pool.size)).map { pool[(start + it) % pool.size] }
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /**
     * The downloaded catalogue comes in no particular order, and the feed and
     * the widget pick the day's words by position: follow the bundled file's
     * order. Words the bundle does not know go last, in alphabetical order.
     */
    fun orderLike(downloaded: List<Word>, bundled: List<Word>): List<Word> {
        // Words the app ships that the download does not have yet stay: an
        // update can bring words before they are published online.
        val known = downloaded.map { it.text }.toSet()
        val merged = downloaded + bundled.filter { it.text !in known }
        val rank = HashMap<String, Int>()
        bundled.forEachIndexed { position, word -> rank.putIfAbsent(word.text, position) }
        return merged.sortedWith { first, second ->
            val a = rank[first.text]
            val b = rank[second.text]
            when {
                a != null && b != null -> a.compareTo(b)
                a != null -> -1
                b != null -> 1
                else -> first.text.compareTo(second.text)
            }
        }
    }
}

/**
 * The word catalogue of the chosen language. The copy last downloaded from
 * Supabase is used when there is one; otherwise the file bundled with the app
 * (the iOS app's own `words.json` or `words_<code>.json`).
 */
object Catalog {
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private var context: Context? = null
    private var words by mutableStateOf<List<Word>>(emptyList())
    private var byLemma: Map<String, Word> = emptyMap()
    private var todaysFeed: Pair<String, List<Word>>? = null
    private var featuredLemmas: Map<String, String> = emptyMap()

    val all: List<Word> get() = words

    /** The application, once `init` ran: other bundled catalogues (the expressions) are read with it. */
    val appContext: Context? get() = context

    fun init(context: Context) {
        this.context = context.applicationContext
        featuredLemmas = runCatching {
            val text = context.assets.open("featured.json").bufferedReader().use { it.readText() }
            Translations.parse(text)
        }.getOrDefault(emptyMap())
        reload()
    }

    /** For tests. */
    fun use(list: List<Word>) {
        words = list
        byLemma = list.associateBy { it.text }
        todaysFeed = null
    }

    /** The lemmas of the bundled file, in its order: the list the word of the day is picked from. */
    private var bundledLemmas: List<String> = emptyList()

    /**
     * The word of the day: one word for everyone, the same all day, which
     * changes at local midnight. Picked in the bundled list and not in a
     * downloaded catalogue, whose length may differ, and among the words that
     * have an illustrated lesson. As on iOS.
     */
    fun wordOfTheDay(day: Long = Days.todayOrdinal()): Word =
        WordPicker.wordOfTheDay(bundledLemmas.filter { LessonCatalog.word(it) != null }.ifEmpty { bundledLemmas }, day)?.let { word(it) } ?: WordPicker.wordOfTheDay(all, day) ?: fallback

    fun isWordOfTheDay(lemma: String): Boolean = wordOfTheDay().text == lemma

    /** Called when the member changes language. */
    fun reload() {
        val loaded = load(Translations.language)
        use(loaded)
    }

    fun word(lemma: String): Word? = byLemma[lemma]

    /** Twenty words for today (see WordPicker.feed). */
    val feed: List<Word>
        get() {
            val day = Days.todayOrdinal()
            val key = "${Translations.language.code}-$day"
            todaysFeed?.let { if (it.first == key) return it.second }
            val chosen = WordPicker.feed(all, day)
            todaysFeed = key to chosen
            return chosen
        }

    /**
     * The words dealt on the first page of the onboarding: rare, striking
     * ones. Chosen by hand where a list exists; elsewhere, taken among the
     * hardest of the language.
     */
    val showcase: List<Word>
        get() {
            val picked = (showcaseLemmas[Translations.language.code] ?: emptyList()).mapNotNull { word(it) }
            if (picked.size >= 5) return picked
            val rare = all.filter { it.level == 3 }
            val pool = if (rare.size >= 5) rare else all
            val step = maxOf(1, pool.size / 8)
            return (pool.indices step step).take(8).map { pool[it] }
        }

    private val showcaseLemmas = mapOf(
        "en" to listOf("petrichor", "sesquipedalian", "schadenfreude", "mellifluous", "halcyon", "quixotic",
            "ineffable", "pulchritude"),
        "fr" to listOf("sibyllin", "thuriféraire", "pusillanime", "atrabilaire", "dithyrambique", "ineffable",
            "zizanie", "palinodie"),
    )

    /** The word used in the onboarding preview cards. */
    val featured: Word
        get() {
            val lemma = featuredLemmas[Translations.language.code]
            return all.firstOrNull { it.text == lemma } ?: all.firstOrNull() ?: fallback
        }

    fun bundledFile(language: AppLanguage): String =
        if (language == AppLanguage.ENGLISH) "words.json" else "words_${language.code}.json"

    /** Where the last downloaded catalogue of a language is kept. Read at the next launch. */
    fun cacheFile(context: Context, language: AppLanguage): File {
        val name = if (language == AppLanguage.ENGLISH) "catalog.json" else "catalog_${language.code}.json"
        return File(context.filesDir, name)
    }

    /** The bundled words of a language, without the download: what the widget shows. */
    fun bundled(context: Context, language: AppLanguage): List<Word> = runCatching {
        val text = context.assets.open(bundledFile(language)).bufferedReader().use { it.readText() }
        json.decodeFromString<List<Word>>(text)
    }.getOrDefault(emptyList())

    private fun load(language: AppLanguage): List<Word> {
        val context = context ?: return listOf(fallback)
        val bundled = bundled(context, language)
        bundledLemmas = bundled.map { it.text }
        val downloaded = runCatching {
            json.decodeFromString<List<Word>>(cacheFile(context, language).readText())
        }.getOrDefault(emptyList())
        if (downloaded.isNotEmpty()) return WordPicker.orderLike(downloaded, bundled)
        return bundled.ifEmpty { listOf(fallback) }
    }

    /** Shown only if the bundled file is missing or unreadable. */
    val fallback = Word(
        text = "ephemeral", level = 2, partOfSpeech = "adj.", pronunciation = "ɪˈfɛmɚəl",
        meaning = "Lasting for a very short time",
        example = "The beauty of cherry blossoms is ephemeral, gone within a week.",
        synonyms = listOf("fleeting", "transient", "brief"),
        origin = "From Greek ephēmeros, meaning “lasting only a day.”",
        topics = listOf("nature"),
    )
}

data class Topic(
    val slug: String,
    val name: String,
    /** Kept for subscribers. */
    val locked: Boolean,
) {
    /** The topic's isometric drawing. */
    val art: String get() = "iso_$slug"

    /**
     * Kept for subscribers, and the member is not one. The one rule every
     * screen follows: the feed's filters, the Topics tab and the games.
     */
    fun isLocked(premium: Boolean): Boolean = locked && !premium

    /** The catalogue words tagged with this topic. */
    val words: List<Word> get() = Catalog.all.filter { it.topics?.contains(slug) == true }

    companion object {
        /** Keep in step with TOPICS in `content/push_catalog.py` and `Topic.all` on iOS. */
        val all = listOf(
            Topic("emotions", "Emotions", locked = false),
            Topic("character", "Character", locked = true),
            Topic("persuasion", "Persuasion", locked = true),
            Topic("debate", "Debate", locked = true),
            Topic("business", "Business", locked = true),
            Topic("literature", "Literature", locked = true),
            Topic("science", "Science", locked = true),
            Topic("nature", "Nature", locked = true),
            Topic("travel", "Travel", locked = true),
            Topic("society", "Society", locked = true),
        )
    }
}

/** The app's public pages, on the publisher's site. */
object Links {
    const val TERMS = "https://vikstudios.com/bovary/terms"
    const val PRIVACY = "https://vikstudios.com/bovary"
    const val SUPPORT = "https://vikstudios.com/bovary/support"

    /** A new idea for the app, written to the team. */
    const val SUGGEST = "mailto:support@vikstudios.com?subject=Bovary%20-%20Feature%20suggestion"

    /** The ambassadors' programme of the studio. */
    const val AMBASSADOR = "https://join.vikstudios.com"

    /** The link shared with a word: it leads to the app. */
    const val SHARE = "https://taap.it/bovary"

    // The studio's other apps.
    const val SOPHIA = "https://taap.it/sophia.culture"
    const val ARTURA = "https://taap.it/artura"
}

/** The characters and backgrounds a member can combine into an app icon. */
object IconOptions {
    data class Character(val name: String, val image: String)
    data class Background(val name: String, val color: Long)

    val characters = listOf(
        Character("Bovary", "char_bovary"),
        Character("Gustave Flaubert", "char_flaubert"),
        Character("George Sand", "char_sand"),
        Character("Jane Austen", "char_austen"),
        Character("Virginia Woolf", "char_woolf"),
        Character("Mary Shelley", "char_shelley"),
        Character("Emily Dickinson", "char_dickinson"),
    )

    val backgrounds = listOf(
        Background("Mint", 0xFFEAF2FF),
        Background("Cream", 0xFFFFF8F4),
        Background("Coral", 0xFFF54B40),
        Background("Mustard", 0xFFFAB128),
        Background("Lime", 0xFFE4F06A),
        Background("Purple", 0xFF762C89),
        Background("Teal", 0xFF0061EF),
        Background("Pink", 0xFFF9A8D4),
    )
}

data class VoiceOption(val id: String, val name: String) {
    companion object {
        /** The voices of the language being learned. */
        val all: List<VoiceOption>
            get() = when (val language = Translations.language) {
                AppLanguage.ENGLISH -> listOf(
                    VoiceOption("en-US", "American"), VoiceOption("en-GB", "British"),
                    VoiceOption("en-AU", "Australian"),
                )
                AppLanguage.FRENCH -> listOf(VoiceOption("fr-FR", "France"), VoiceOption("fr-CA", "Canada"))
                AppLanguage.SPANISH -> listOf(VoiceOption("es-ES", "Spain"), VoiceOption("es-MX", "Mexico"))
                AppLanguage.SPANISH_LATAM -> listOf(VoiceOption("es-MX", "Mexico"), VoiceOption("es-US", "United States"))
                // One voice: it is named after the language itself.
                else -> listOf(VoiceOption(language.defaultVoice, language.displayName))
            }
    }
}
