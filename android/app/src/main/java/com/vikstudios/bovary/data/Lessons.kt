package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.ui.components.LessonText
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Locale

// The lessons, as on iOS (`Lessons.swift`): a word or a great speech told
// with pictures. In the feed a lesson is a picture and its title; opened, it
// is read from top to bottom, one passage per tap on the button at the bottom.

/** A word or a great speech, and the passages that tell it. */
@Serializable
data class Lesson(
    val id: String,
    /** WORD, SPEECH or QUOTE. */
    val kind: String = "word",
    val title: String = "",
    val pronunciation: String? = null,
    /** The line above the title: "le mot du jour", "Victor Hugo, 1849". */
    val hand: String = "",
    /** Two or three sentences that make one want to open it. Markdown. */
    val hook: String = "",
    /** The picture of the page in the feed. */
    val cover: String = "",
    val steps: List<LessonStep> = emptyList(),
    /** When, where, in what work and before whom: speeches and quotations. */
    @Serializable(with = LessonContextSerializer::class)
    val context: LessonContext? = null,
) {
    val isWord: Boolean get() = kind == WORD

    /** The label of the kind, a key of the strings files. */
    val kindLabel: String
        get() = when (kind) {
            SPEECH -> "Great speech"
            QUOTE -> "Quote"
            else -> "Word"
        }

    /** The kit drawing that stands for the kind on a badge. */
    val kindArt: String
        get() = when (kind) {
            SPEECH -> "obj_bubble"
            QUOTE -> "obj_quill"
            else -> "obj_book"
        }

    /** No picture to show: the cover is set in type instead. */
    val hasPicture: Boolean get() = cover.isNotEmpty()

    /** For a quotation: the words themselves, without their marks, for its cover. */
    val quotation: String
        get() = LessonText.plain(steps.firstOrNull { it.type == "quote" }?.quote ?: title).trim { it in "«»“”「」\" \u00A0" }

    /** For a word: its short meaning, as the catalogue gives it. */
    val definition: String? get() = if (isWord) Catalog.word(id)?.definition else null

    /** The hook without its marks, for a plain text. */
    val plainHook: String get() = LessonText.plain(hook)

    /** What is shared: the word and its meaning, or the speech or quotation and who said it, then the way to the app. */
    val shareText: String
        get() {
            val meaning = definition
            val lead = if (meaning != null) "$title: $meaning" else "$title ($hand)\n$plainHook"
            return "$lead\n\n${tr("Learn a new word every day with Bovary")} ${Links.SHARE}"
        }

    override fun equals(other: Any?): Boolean = other is Lesson && other.id == id
    override fun hashCode(): Int = id.hashCode()

    companion object {
        const val WORD = "word"
        const val SPEECH = "speech"
        const val QUOTE = "quote"
    }
}

/** The setting of a speech or a quotation. A fact nobody is sure of is left out. */
data class LessonContext(
    /** "9 juillet 1849", or the year a book came out. */
    val date: String? = null,
    /** "Assemblée législative, Paris". */
    val place: String? = null,
    /** The work a quotation comes from, or the occasion of a speech. */
    val work: String? = null,
    /** Who was listening, or who it was written to. */
    val audience: String? = null,
    /** Two sentences: who speaks, what is happening, what is at stake. */
    val scene: String? = null,
) {
    val isEmpty: Boolean get() = listOfNotNull(date, place, work, audience, scene).isEmpty()

    /** "9 juillet 1849 · Assemblée législative, Paris", for a single line. */
    val line: String get() = listOfNotNull(date, place).joinToString(" · ")
}

/** Reads what it can of a context: one that is badly written never costs the whole file of lessons. */
internal object LessonContextSerializer : KSerializer<LessonContext?> {
    override val descriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): LessonContext? {
        val fields = (decoder as JsonDecoder).decodeJsonElement() as? JsonObject ?: return null
        fun text(key: String) = (fields[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        return LessonContext(text("date"), text("place"), text("work"), text("audience"), text("scene"))
            .takeUnless { it.isEmpty }
    }

    override fun serialize(encoder: Encoder, value: LessonContext?) = error("Lessons are only read")
}

/**
 * One passage of a lesson: what one tap on the button brings. `type` says
 * which fields are read: image, question, text, title, word, split, quote,
 * quiz or mould.
 */
@Serializable
data class LessonStep(
    val type: String = "text",
    val text: String? = null,
    val note: String? = null,
    val kicker: String? = null,
    val title: String? = null,
    val asset: String? = null,
    val caption: String? = null,
    val alt: String? = null,
    val word: String? = null,
    val meta: String? = null,
    val quote: String? = null,
    val parts: List<String>? = null,
    val heading: String? = null,
    val options: List<String>? = null,
    val answer: Int? = null,
    val right: String? = null,
    val wrong: String? = null,
    val topics: List<LessonTopic>? = null,
)

/** A subject to try a figure of speech on, and the sentences it gives. */
@Serializable
data class LessonTopic(val name: String = "", val lines: List<String> = emptyList())

/**
 * The lessons of the language the app teaches: "lessons_<code>.json". A
 * language with no such file has no lesson, and its feed stays as it was.
 */
object LessonCatalog {
    private var cache: Pair<String, List<Lesson>>? = null
    private var index: Pair<String, Map<String, Lesson>>? = null

    /** For tests. */
    fun use(code: String, items: List<Lesson>) {
        cache = code to items
        index = null
    }

    val all: List<Lesson>
        get() {
            val code = Translations.language.code
            cache?.let { if (it.first == code) return it.second }
            val context = Catalog.appContext ?: return emptyList()
            val items = runCatching {
                val text = context.assets.open("lessons_$code.json").bufferedReader().use { it.readText() }
                Catalog.json.decodeFromString<List<Lesson>>(text).filter { it.steps.isNotEmpty() }
            }.getOrDefault(emptyList())
            cache = code to items
            return items
        }

    /** The lesson that tells this word of the dictionary, if it has one. */
    fun word(lemma: String): Lesson? {
        val code = Translations.language.code
        val known = index
        if (known != null && known.first == code) return known.second[lemma]
        val items = all
        // Nothing is kept before the catalogue could be read.
        if (cache?.first != code) return null
        val byWord = items.filter { it.isWord }.associateBy { it.id }
        index = code to byWord
        return byWord[lemma]
    }

    /** The lessons of one kind, in the order of the file. */
    fun of(kind: String): List<Lesson> = all.filter { it.kind == kind }

    /**
     * Today's order: the lessons that are not a word of the dictionary (the
     * great speeches and the quotations) turn by one each day, those not read
     * yet first.
     */
    fun today(day: Long = Days.todayOrdinal(), read: Set<String> = LessonProgress.read): List<Lesson> {
        val known = Catalog.all.map { it.text }.toSet()
        val (quoted, told) = all.filter { !it.isWord || it.id !in known }.partition { it.kind == Lesson.QUOTE }
        fun turned(list: List<Lesson>): List<Lesson> {
            if (list.size <= 1) return list
            val shift = (day % list.size).toInt()
            val turn = list.drop(shift) + list.take(shift)
            return turn.filter { it.id !in read } + turn.filter { it.id in read }
        }
        // A speech opens the day, then a quotation, and so on: each day brings both.
        val speeches = turned(told)
        val quotes = turned(quoted)
        return (0 until maxOf(speeches.size, quotes.size)).flatMap { listOfNotNull(speeches.getOrNull(it), quotes.getOrNull(it)) }
    }
}

/** What the member has read and liked among the lessons, kept on the device under the iOS keys. */
object LessonProgress {
    private const val READ_KEY = "lessonsRead"
    private const val LIKED_KEY = "lessonsLiked"

    private const val THUMBS_KEY = "lessonThumbsUp"

    private val readState by lazy { mutableStateOf(Prefs.list(READ_KEY).toSet()) }
    private val likedState by lazy { mutableStateOf(Prefs.list(LIKED_KEY).toSet()) }
    private val thumbsState by lazy { mutableStateOf(Prefs.list(THUMBS_KEY).toSet()) }

    val read: Set<String> get() = readState.value

    /** How many lessons were read to their end since the app started, again or not: a level waiting for a life counts on it. */
    var finishes by mutableIntStateOf(0)
        private set

    fun markRead(id: String) {
        finishes += 1
        val ids = read
        if (id in ids) return
        val updated = ids + id
        readState.value = updated
        Prefs.putList(READ_KEY, updated)
        League.add(40)
        Rewards.check()
    }

    fun isLiked(id: String): Boolean = id in likedState.value

    fun setLiked(id: String, liked: Boolean) {
        val updated = if (liked) likedState.value + id else likedState.value - id
        likedState.value = updated
        Prefs.putList(LIKED_KEY, updated)
    }

    /** The lessons given a thumbs up at their end: what the member enjoyed, apart from what they keep. */
    fun isThumbsUp(id: String): Boolean = id in thumbsState.value

    fun setThumbsUp(id: String, on: Boolean) {
        thumbsState.value = if (on) thumbsState.value + id else thumbsState.value - id
        Prefs.putList(THUMBS_KEY, thumbsState.value)
    }
}

/**
 * The passages of a lesson as it is read: a word begins with its entry of the
 * catalogue ("intro"), a speech or a quotation gives its setting after its
 * title ("context"), and a speech ends with the speech itself ("speech").
 */
object LessonIntro {
    fun steps(lesson: Lesson): List<LessonStep> {
        if (lesson.isWord) return listOfNotNull(intro(lesson)) + lesson.steps
        val told = lesson.steps.toMutableList()
        // Its setting right after its title, before the story begins.
        if (lesson.context != null) told.add(told.indexOfFirst { it.type == "title" } + 1, LessonStep(type = "context"))
        // A speech ends with the speech itself, to read after its story.
        if (lesson.kind == Lesson.SPEECH && SpeechText.has(lesson)) told += LessonStep(type = "speech", text = lesson.id)
        return SpeechAnalysis.enrich(lesson, told)
    }

    private fun intro(lesson: Lesson): LessonStep? {
        Catalog.word(lesson.id)?.let { word ->
            val meta = listOf(if (word.pronunciation.isEmpty()) "" else ipaText(word.pronunciation), word.partOfSpeech)
            return LessonStep(type = "intro", text = word.meaning, word = lesson.title,
                meta = meta.filter { it.isNotEmpty() }.joinToString(" · "), quote = word.example)
        }
        // No entry in the catalogue: the meaning the lesson gives after the word's card.
        val at = lesson.steps.indexOfFirst { it.type == "word" }
        if (at < 0) return null
        val text = lesson.steps.drop(at + 1).firstOrNull { it.type == "text" }?.text ?: return null
        return LessonStep(type = "intro", text = LessonText.plain(text), word = lesson.title,
            meta = lesson.pronunciation ?: lesson.steps[at].meta)
    }
}

/**
 * The text of a great speech, in the language it was given in, with its
 * translations: `speech_originals.json`, one entry per lesson id.
 */
@Serializable
data class SpeechText(
    /** The language code of the original ("en", "fr", "la", "grc", "ar"…). */
    val lang: String,
    /** Where and when, in the original's own words when it helps. */
    val place: String? = null,
    /** The speech, or its best-known passage when `full` is false. */
    val text: String,
    val full: Boolean? = null,
    /** The same passage in the languages of the app, by code. */
    val translations: Map<String, String>? = null,
    /** A Chinese original in traditional characters (`text` is in simplified ones). */
    val textHant: String? = null,
) {
    /** The original as the member reads it. */
    fun original(member: String): String = textHant?.takeIf { member == "zh-Hant" } ?: text

    val isRightToLeft: Boolean get() = lang in setOf("ar", "he", "fa", "ur")

    /** "Latin", "English"… in the member's language. */
    val languageName: String
        get() {
            val locale = Translations.language.locale
            fun name(code: String) = Locale.forLanguageTag(code).getDisplayLanguage(locale)
            // A system that does not know Ancient Greek says Greek.
            val known = name(lang).takeIf { it.isNotEmpty() && it != lang } ?: if (lang == "grc") name("el") else lang
            return known.replaceFirstChar { it.titlecase(locale) }
        }

    /** The member's language is the original's ("pt" for pt-BR and pt-PT). */
    fun isReadIn(member: String): Boolean =
        lang == member || lang.startsWith("$member-") || member.startsWith("$lang-")

    /** The translation to show under the original, none when the member reads the original's own language. */
    fun translation(member: String): String? {
        if (isReadIn(member)) return null
        val written = translations.orEmpty()
        // pt-BR and pt-PT share a translation when only one is written.
        return written[member] ?: written.entries.sortedBy { it.key }.firstOrNull { it.key.startsWith(member.take(2)) }?.value
    }

    companion object {
        private val all: Map<String, SpeechText> by lazy {
            runCatching {
                val assets = checkNotNull(Catalog.appContext).assets
                val text = assets.open("speech_originals.json").bufferedReader().use { it.readText() }
                Catalog.json.decodeFromString<Map<String, SpeechText>>(text)
            }.getOrDefault(emptyMap())
        }

        fun of(lesson: Lesson): SpeechText? = all[lesson.id]

        /** Whether the lesson can end with its speech: an original, or at least the lines the lesson quotes. */
        fun has(lesson: Lesson): Boolean =
            of(lesson) != null || lesson.steps.any { it.type == "quote" && !it.quote.isNullOrEmpty() }
    }
}
