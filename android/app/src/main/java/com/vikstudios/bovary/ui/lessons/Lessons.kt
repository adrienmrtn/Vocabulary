package com.vikstudios.bovary.ui.lessons

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import kotlinx.serialization.Serializable

// The lessons, as on iOS (`Lessons.swift`): a word or a great speech told
// with pictures. In the feed a lesson is a picture and its title; opened, it
// is read from top to bottom, one passage per tap on the button at the bottom.

/** A word or a great speech, and the passages that tell it. */
@Serializable
data class Lesson(
    val id: String,
    /** "word" or "speech". */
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
) {
    val isWord: Boolean get() = kind == "word"

    override fun equals(other: Any?): Boolean = other is Lesson && other.id == id
    override fun hashCode(): Int = id.hashCode()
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

    /**
     * Today's order: the lessons that are not a word of the dictionary (the
     * great speeches) turn by one each day, those not read yet first.
     */
    fun today(day: Long = Days.todayOrdinal(), read: Set<String> = LessonProgress.read): List<Lesson> {
        val known = Catalog.all.map { it.text }.toSet()
        val lessons = all.filter { !it.isWord || it.id !in known }
        if (lessons.size <= 1) return lessons
        val shift = (day % lessons.size).toInt()
        val turned = lessons.drop(shift) + lessons.take(shift)
        return turned.filter { it.id !in read } + turned.filter { it.id in read }
    }
}

/** What the member has read and liked among the lessons, kept on the device under the iOS keys. */
object LessonProgress {
    private const val READ_KEY = "lessonsRead"
    private const val LIKED_KEY = "lessonsLiked"

    private fun stored(key: String): Set<String> =
        Prefs.string(key)?.split('\n')?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

    private val readState by lazy { mutableStateOf(stored(READ_KEY)) }
    private val likedState by lazy { mutableStateOf(stored(LIKED_KEY)) }

    val read: Set<String> get() = readState.value

    fun markRead(id: String) {
        val ids = read
        if (id in ids) return
        val updated = ids + id
        readState.value = updated
        Prefs.putString(READ_KEY, updated.joinToString("\n"))
    }

    fun isLiked(id: String): Boolean = id in likedState.value

    fun setLiked(id: String, liked: Boolean) {
        val updated = if (liked) likedState.value + id else likedState.value - id
        likedState.value = updated
        Prefs.putString(LIKED_KEY, updated.joinToString("\n"))
    }
}

/**
 * The lessons' texts carry **bold**, *italics* and ==highlighted== words:
 * the highlight is a stroke of yellow marker.
 */
object LessonText {
    private val marker = Color(0xFFFFE08A)

    /** `strong` colours the bold words; `strongGround` puts a ground under them. */
    fun styled(source: String, strong: Color? = null, strongGround: Color? = null): AnnotatedString = buildAnnotatedString {
        var bold = false
        var italic = false
        var marked = false
        var from = 0
        val text = StringBuilder()
        // (start, end, bold, italic, marked)
        val runs = mutableListOf<IntArray>()
        fun close() {
            if (text.length > from) {
                runs.add(intArrayOf(from, text.length, if (bold) 1 else 0, if (italic) 1 else 0, if (marked) 1 else 0))
            }
            from = text.length
        }
        var i = 0
        while (i < source.length) {
            val c = source[i]
            val next = source.getOrNull(i + 1)
            when {
                c == '\\' && next != null -> { text.append(next); i += 2 }
                c == '*' && next == '*' -> { close(); bold = !bold; i += 2 }
                c == '=' && next == '=' -> { close(); marked = !marked; i += 2 }
                // A lone star between spaces is a star, not the start of italics.
                c == '*' && !(!italic && (next == null || next == ' ')) -> { close(); italic = !italic; i += 1 }
                else -> { text.append(c); i += 1 }
            }
        }
        close()
        append(text.toString())
        for (run in runs) {
            if (run[2] == 1) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strong ?: Color.Unspecified,
                    background = strongGround ?: Color.Unspecified), run[0], run[1])
            }
            if (run[3] == 1) addStyle(SpanStyle(fontStyle = FontStyle.Italic), run[0], run[1])
            if (run[4] == 1) addStyle(SpanStyle(background = marker), run[0], run[1])
        }
    }

    /** The text with its marks removed, to share it. */
    fun plain(source: String): String = styled(source).text
}
