package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.vikstudios.bovary.ui.Palette
import kotlin.math.abs
import kotlin.random.Random

/**
 * The endless path of levels (`Levels.swift`). A level is eight questions on
 * words and quotations, played with the member's lives; reaching its end opens
 * the next one. The words grow rarer, the questions harder and the choices
 * wider as the number climbs, and the words missed on the way come back first.
 */
object LevelStore {
    const val QUESTIONS = 8

    /** Levels in a chapter of the path. */
    const val CHAPTER_LENGTH = 5

    private const val CURRENT_KEY = "levelCurrent"
    private const val STARS_KEY = "levelStars"

    /** The level waiting to be played: one after the last one finished. */
    var current by mutableIntStateOf(1)
        private set

    /** The best stars won on each finished level, keyed by its number. */
    private var starsByLevel by mutableStateOf<Map<String, Int>>(emptyMap())

    fun load() {
        current = maxOf(1, Prefs.int(CURRENT_KEY, 1))
        starsByLevel = Prefs.intMap(STARS_KEY)
    }

    fun stars(level: Int): Int = starsByLevel["$level"] ?: 0

    val totalStars: Int get() = starsByLevel.values.sum()

    /** Stars for a level reached to its end: three without a mistake, two with one or two, one beyond. */
    fun starsFor(mistakes: Int): Int = if (mistakes == 0) 3 else if (mistakes <= 2) 2 else 1

    /** Keeps the best stars of a finished level and opens the next one. */
    fun complete(level: Int, stars: Int) {
        if (stars > stars(level)) starsByLevel = starsByLevel + ("$level" to stars)
        if (level >= current) current = level + 1
        save()
    }

    /** Back to the first level, when the member's data is erased. */
    fun reset() {
        current = 1
        starsByLevel = emptyMap()
        save()
    }

    private fun save() {
        Prefs.putInt(CURRENT_KEY, current)
        Prefs.putIntMap(STARS_KEY, starsByLevel)
    }

    /** The stretch of the path a level belongs to. */
    data class Stage(
        val name: String,
        val color: Color,
        val first: Int,
        /** The last level, or null for the endless last stretch. */
        val last: Int?,
        /** The drawing of the kit at the head of the stretch. */
        val art: String,
        /** What it is about, in a line. */
        val detail: String,
    )

    val stages = listOf(
        Stage("First steps", Palette.lagoon, 1, 5, "scene_armchair", "Everyday words and famous lines"),
        Stage("Everyday words", Palette.sky, 6, 12, "scene_desk", "The words you hear, said just right"),
        Stage("Refined words", Palette.brandBlue, 13, 20, "scene_shelf", "Words that make a sentence shine"),
        Stage("Rare words", Palette.plum, 21, 30, "scene_window", "Rare words and great authors"),
        Stage("Mastery", Palette.amber, 31, null, "obj_trophy", "Only for those who love words"),
    )

    fun stage(level: Int): Stage = stages.last { level >= it.first || it.first == 1 }

    /** How many answers each question offers: two at first, then three, then four. */
    fun choices(level: Int): Int = if (level <= 3) 2 else if (level <= 12) 3 else 4

    /**
     * The catalogue levels (1 to 3) a level draws its words from, moved up or
     * down by the level the member said they had in the onboarding.
     */
    fun wordLevels(level: Int): List<Int> {
        val base = when {
            level < 6 -> listOf(1)
            level < 13 -> listOf(1, 2)
            level < 21 -> listOf(2)
            else -> listOf(2, 3)
        }
        val said = WordDifficulty.estimated.takeIf { it > 0 } ?: 2
        val shift = (said - 2).coerceIn(-1, 1)
        return base.map { (it + shift).coerceIn(1, 3) }.distinct().sorted()
    }

    /** The words a level draws on: those missed before first, then fresh ones. */
    fun words(level: Int): List<Word> {
        val wanted = wordLevels(level)
        val pool = Catalog.all.filter { it.level in wanted }
        return ReviewStore.pick(QUESTIONS, if (pool.size < QUESTIONS * 2) Catalog.all else pool)
    }

    /**
     * The kind of each question. Every level mixes a matching board, a true or
     * false, a sentence with a gap and quotations; the first question always
     * makes the member guess a meaning.
     */
    fun kinds(level: Int): List<LevelKind> {
        val quotes = QuoteBank.playable
        val pool = buildList {
            addAll(listOf(LevelKind.RIDDLE, LevelKind.GAP, LevelKind.SYNONYM, LevelKind.TRUE_FALSE, LevelKind.GUESS))
            if (quotes) {
                add(LevelKind.QUOTE_AUTHOR)
                if (level > 5) add(LevelKind.QUOTE_GAP)
                add(LevelKind.QUOTE_TRUE)
            }
        }
        val picked = mutableListOf(LevelKind.MATCH)
        if (quotes) picked.add(if (level % 2 == 0) LevelKind.QUOTE_GAP else LevelKind.QUOTE_AUTHOR)
        picked.add(LevelKind.TRUE_FALSE)
        while (picked.size < QUESTIONS - 1) picked.add(pool.random())
        return listOf(LevelKind.GUESS) + picked.shuffled()
    }

    /** The eight questions of a level. */
    fun makeQuestions(level: Int): List<LevelQuestion> {
        val words = words(level).ifEmpty { Catalog.all.shuffled() }
        val choices = choices(level)
        val quotes = QuoteBank.all.shuffled().toMutableList()
        return kinds(level).mapIndexedNotNull { index, kind ->
            val quoted = if (kind.isQuote) quotes.removeLastOrNull()?.let { LevelQuestions.quote(kind, it, choices) } else null
            quoted ?: words.getOrNull(index % maxOf(words.size, 1))?.let {
                LevelQuestions.make(if (kind.isQuote) LevelKind.RIDDLE else kind, it, choices)
            }
        }
    }
}

/** The kinds of question. `id` is the name iOS gives it, for the analytics. */
enum class LevelKind(val id: String, /** The small label on the card. */ val label: String) {
    GUESS("guess", "Multiple choice"),
    RIDDLE("riddle", "Multiple choice"),
    GAP("gap", "Fill the gap"),
    ORIGIN("origin", "Multiple choice"),
    SYNONYM("synonym", "Closest word"),
    TRUE_FALSE("trueFalse", "True or false?"),
    LISTEN("listen", "Multiple choice"),
    /** Each word to its meaning, on a board. */
    MATCH("match", "Match"),
    /** A quotation with a word taken out. */
    QUOTE_GAP("quoteGap", "Fill the gap"),
    QUOTE_AUTHOR("quoteAuthor", "Who said it?"),
    /** A quotation and a name: true or false? */
    QUOTE_TRUE("quoteTrue", "True or false?"),
    /** Three close words and one that doesn't belong. */
    ODD_ONE("oddOne", "Odd one out"),
    /** A sentence with a plain word: which finer word could take its place? */
    SAY_BETTER("sayBetter", "Say it better"),
    /** A word in a sentence: well used or misused? */
    WELL_USED("wellUsed", "Well used?"),
    /** An expression of the language: what does it mean? */
    IDIOM("idiom", "Expression");

    val isQuote: Boolean get() = this == QUOTE_GAP || this == QUOTE_AUTHOR || this == QUOTE_TRUE
}

data class LevelQuestion(
    val kind: LevelKind,
    /** The word asked about; null for a quotation. */
    val word: Word?,
    /** What Emma says, already translated. */
    val bubble: String,
    /** The text on the card: a word, a definition, a sentence or a quotation. Already translated. */
    val prompt: String,
    val options: List<String>,
    val answer: String,
    val quote: QuoteItem? = null,
    /** The words of a matching board. */
    val pairs: List<Word> = emptyList(),
    val idiom: Idiom? = null,
    /** Two questions with the same text are still two questions. */
    val serial: Long = System.nanoTime(),
) {
    /** A single word on the card is drawn large. */
    val promptIsWord: Boolean get() = kind == LevelKind.GUESS || kind == LevelKind.SYNONYM

    /** What is recorded and shown for it: the word, or the quotation's author. */
    val subject: String get() = word?.text ?: quote?.author ?: idiom?.expression.orEmpty()
}

/** Builds a question from the catalogue entry alone. */
object LevelQuestions {
    private fun riddle(word: Word, choices: Int) = LevelQuestion(LevelKind.RIDDLE, word,
        tr("Which word hides behind this?"), word.meaning, wordOptions(word, choices), word.text)

    /** The question of this kind on this word, or a riddle when the word cannot be asked that way. */
    fun make(kind: LevelKind, word: Word, choices: Int): LevelQuestion = when (kind) {
        LevelKind.GUESS -> {
            val wrong = distractors(word, choices - 1).map { it.meaning }
            LevelQuestion(kind, word, tr("What do you think this word means?"), word.text,
                (wrong + word.meaning).shuffled(), word.meaning)
        }
        LevelKind.MATCH -> distractors(word, 3).takeIf { it.size == 3 }?.let { others ->
            LevelQuestion(kind, word, tr("Match each word with its meaning."), "", emptyList(), "",
                pairs = (others + word).shuffled())
        }
        LevelKind.GAP -> blanked(word.example, word)?.let { sentence ->
            LevelQuestion(kind, word, tr("Which word fills the gap?"), sentence, wordOptions(word, choices), word.text)
        }
        LevelKind.ORIGIN -> (blanked(word.origin, word, "…") ?: word.origin)
            .takeIf { it.isNotEmpty() && !it.contains(word.text, ignoreCase = true) }?.let { story ->
                LevelQuestion(kind, word, tr("A bit of history: which word was born from this?"), story,
                    wordOptions(word, choices), word.text)
            }
        LevelKind.SYNONYM -> synonym(word, choices)
        LevelKind.TRUE_FALSE -> {
            val shown = (if (Random.nextBoolean()) null else distractors(word, 1).firstOrNull()) ?: word
            LevelQuestion(kind, word, tr("True or false?"), tr("“%@” means: %@", word.text, shown.meaning),
                listOf(tr("True"), tr("False")), if (shown == word) tr("True") else tr("False"))
        }
        LevelKind.LISTEN -> LevelQuestion(kind, word, tr("Listen. Which word did you hear?"), "",
            wordOptions(word, choices), word.text)
        LevelKind.ODD_ONE -> DrillQuestions.oddOne(word)
        LevelKind.SAY_BETTER -> DrillQuestions.sayBetter(word, choices)
        LevelKind.WELL_USED -> DrillQuestions.wellUsed(word)
        else -> null
    } ?: riddle(word, choices)

    private fun synonym(word: Word, choices: Int): LevelQuestion? {
        val target = word.synonyms.firstOrNull() ?: return null
        val wanted = maxOf(choices, 3) - 1
        // Words of the same kind first, so the part of speech gives nothing away;
        // never a word that is itself close in meaning.
        val (same, others) = Catalog.all.shuffled().filter {
            it.text != word.text && word.text !in it.synonyms && it.text !in word.synonyms
        }.partition { it.partOfSpeech == word.partOfSpeech }
        val wrong = (same + others).asSequence().mapNotNull { it.synonyms.firstOrNull() }
            .filter { it != word.text && it !in word.synonyms }.distinct().take(wanted).toList()
        if (wrong.size != wanted) return null
        return LevelQuestion(LevelKind.SYNONYM, word, tr("Which one is closest in meaning?"), word.text,
            (wrong + target).shuffled(), target)
    }

    /** A question on a quotation, or null when this one cannot be asked that way. */
    fun quote(kind: LevelKind, quote: QuoteItem, choices: Int): LevelQuestion? {
        val count = maxOf(choices, 3)
        return when (kind) {
            LevelKind.QUOTE_GAP -> {
                val (text, word) = QuoteBank.gap(quote) ?: return quote(LevelKind.QUOTE_AUTHOR, quote, choices)
                LevelQuestion(kind, null, tr("A famous line. Which word is missing?"), Quotes.wrap(text),
                    (QuoteBank.gapDecoys(word, count - 1) + word).shuffled(), word, quote)
            }
            LevelKind.QUOTE_TRUE -> {
                val other = QuoteBank.otherAuthors(quote.author, 1).firstOrNull()
                val shown = (if (Random.nextBoolean()) null else other) ?: quote.author
                LevelQuestion(kind, null, tr("True or false?"), tr("“%@” was said by %@.", quote.text, shown),
                    listOf(tr("True"), tr("False")), if (shown == quote.author) tr("True") else tr("False"), quote)
            }
            else -> {
                val others = QuoteBank.otherAuthors(quote.author, count - 1)
                if (others.size != count - 1) return null
                LevelQuestion(LevelKind.QUOTE_AUTHOR, null, tr("Who said it?"), Quotes.wrap(quote.text),
                    (others + quote.author).shuffled(), quote.author, quote)
            }
        }
    }

    /** Wrong answers: the same part of speech and a close level, never a synonym, never the same text twice. */
    fun distractors(word: Word, count: Int): List<Word> {
        if (count <= 0) return emptyList()
        val others = Catalog.all.filter {
            it.text != word.text && it.text !in word.synonyms && word.text !in it.synonyms && it.meaning != word.meaning
        }
        val close = others.filter { it.partOfSpeech == word.partOfSpeech && abs(it.level - word.level) <= 1 }
        return (if (close.size >= count) close else others).shuffled()
            .distinctBy { it.text }.distinctBy { it.meaning }.take(count)
    }

    fun wordOptions(word: Word, choices: Int): List<String> =
        (distractors(word, choices - 1).map { it.text } + word.text).shuffled()

    /** The text with the word, or a form of it, taken out. */
    fun blanked(text: String, word: Word, mark: String = "_______"): String? {
        if (text.isEmpty()) return null
        val stem = word.text.let { if (it.length > 4 && (it.endsWith("e") || it.endsWith("y"))) it.dropLast(1) else it }
        // Japanese has no spaces: a word followed by any letters would swallow the sentence.
        val pattern = if (QuoteBank.isIdeographic(word.text)) Regex.escape(word.text)
        else "(?<![\\p{L}\\p{M}\\p{N}])" + Regex.escape(stem) + "[\\p{L}\\p{M}\\p{N}_]*"
        val regex = Regex(pattern, RegexOption.IGNORE_CASE)
        return if (regex.containsMatchIn(text)) regex.replace(text, Regex.escapeReplacement(mark)) else null
    }
}

/**
 * The questions only the exercises of Practice ask (`Drills.swift`), built
 * from the words and expressions of the member's language.
 */
object DrillQuestions {
    /** Three words close in meaning and one stranger among them. */
    fun oddOne(word: Word): LevelQuestion? {
        val close = word.synonyms.filter { it != word.text }
        if (close.size < 2) return null
        val intruder = LevelQuestions.distractors(word, 4).map { it.text }.firstOrNull { it !in close } ?: return null
        return LevelQuestion(LevelKind.ODD_ONE, word, tr("Which one doesn't belong?"),
            tr("Three of these words share a meaning. Find the one that doesn't."),
            (close.take(2) + word.text + intruder).shuffled(), intruder)
    }

    /** The word's own sentence with a plainer word in its place: which finer word could take it back? */
    fun sayBetter(word: Word, choices: Int): LevelQuestion? {
        val plain = word.synonyms.firstOrNull { it != word.text } ?: return null
        val sentence = LevelQuestions.blanked(word.example, word, Quotes.wrap(plain)) ?: return null
        return LevelQuestion(LevelKind.SAY_BETTER, word, tr("Say it better: which word could replace the one in quotes?"),
            sentence, LevelQuestions.wordOptions(word, maxOf(choices, 3)), word.text)
    }

    /** The word in its own sentence, or slipped into another word's sentence. */
    fun wellUsed(word: Word): LevelQuestion? {
        val options = listOf(tr("Well used"), tr("Misused"))
        val mark = Quotes.wrap(word.text)
        val misused = if (Random.nextBoolean()) {
            LevelQuestions.distractors(word, 6).firstNotNullOfOrNull { LevelQuestions.blanked(it.example, it, mark) }
        } else null
        val sentence = misused ?: LevelQuestions.blanked(word.example, word, mark) ?: return null
        return LevelQuestion(LevelKind.WELL_USED, word, tr("Is “%@” well used here?", word.text), sentence, options,
            if (misused != null) options[1] else options[0])
    }

    /** What an expression of the language means, among the meanings of others. */
    fun idiom(idiom: Idiom): LevelQuestion? {
        val others = ExpressionCatalog.all.map { it.meaning }.distinct().filter { it != idiom.meaning }.shuffled().take(3)
        if (others.size < 3) return null
        return LevelQuestion(LevelKind.IDIOM, null, tr("What does this expression mean?"), Quotes.wrap(idiom.expression),
            (others + idiom.meaning).shuffled(), idiom.meaning, idiom = idiom)
    }
}
