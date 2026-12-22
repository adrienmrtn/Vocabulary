package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.vikstudios.bovary.ui.Palette

/** A mode is a set of rules laid over the same questions (`GameMode` in `Games.swift`). */
enum class GameMode(
    /** The iOS name, for the analytics and the best scores. */
    val id: String,
    val title: String,
    val rule: String,
    /** The drawing of the mode, from the kit, and the soft ground behind it. */
    val art: String,
    val ground: Color,
    /** The number of questions, for modes that end after a fixed count. */
    val questionLimit: Int?,
    /** The length in seconds, for modes played against the clock. */
    val timeLimit: Double? = null,
) {
    SPRINT("sprint", "Sprint", "Ten questions, as fast as you can", "obj_quill", Palette.blueTint, 10),
    RUSH("rush", "Rush", "As many right answers as you can in 60 seconds", "obj_flame", Palette.coral.copy(alpha = 0.1f),
        null, 60.0),
    PERFECTION("perfection", "Perfection", "Keep going until your first mistake", "obj_trophy",
        Palette.amber.copy(alpha = 0.14f), null),
    SHUFFLE("shuffle", "Game shuffle", "Ten questions, a mix of all games", "obj_books",
        Palette.lagoon.copy(alpha = 0.12f), 10),
    /** Five rare words, once a day. */
    DAILY("daily", "Challenge of the day", "Five rare words, one try a day", "obj_letter", Palette.blueTint,
        DailyChallenge.QUESTIONS),
    /** The words due for review, by spaced repetition. */
    REVIEW("review", "Review", "The words you're about to forget", "obj_magnifier", Palette.plum.copy(alpha = 0.1f), 10),

    // The exercises of Practice: one kind of question, ten times.
    DEFINE("define", "Define", "Pick the right meaning", "obj_openbook", Palette.blueTint, 10),
    RIGHT_WORD("rightWord", "The right word", "Find the word behind the meaning", "obj_openbook", Palette.blueTint, 10),
    ODD_ONE("oddOne", "Odd one out", "Three words agree, one doesn't", "obj_openbook", Palette.blueTint, 10),
    FILL_GAP("fillGap", "Fill the gap", "Complete the sentence", "obj_openbook", Palette.blueTint, 10),
    SAY_BETTER("sayBetter", "Say it better", "Swap a plain word for a finer one", "obj_openbook", Palette.blueTint, 10),
    WELL_USED("wellUsed", "Well used?", "Is the word in its right place?", "obj_idea", Palette.blueTint, 10),
    TRUE_OR_FALSE("trueOrFalse", "True or false?", "Quick verdicts on meanings", "obj_idea", Palette.blueTint, 10),
    WELL_SAID("wellSaid", "Well said?", "What expressions really mean", "obj_bubble", Palette.blueTint, 10),
    PAIR("pair", "Pairs", "Match each word to its meaning", "obj_idea", Palette.blueTint, 5),
    /** Famous quotations: who said it, the missing word, true or false. */
    QUOTES("quotes", "Quotations", "Who said it, and how does it go?", "obj_quill", Palette.blueTint, 10),

    /** Three minutes against the clock; the third slip ends it. */
    WARMUP("warmup", "Warm-up", "Three minutes. The third slip ends it.", "obj_flame", Palette.coral.copy(alpha = 0.1f),
        null, 180.0),
    /** The words missed lately, in games, levels and duels. */
    MISSED("missed", "Your missed words", "The words that tripped you up, in games and duels", "obj_magnifier",
        Palette.plum.copy(alpha = 0.1f), 10);

    /** The questions a mode asks: on words, and on quotations where there are some. */
    val kinds: List<LevelKind>
        get() {
            fun quoted(vararg kinds: LevelKind) = if (QuoteBank.playable) kinds.toList() else emptyList()
            return when (this) {
                SPRINT -> listOf(LevelKind.RIDDLE, LevelKind.GAP, LevelKind.SYNONYM, LevelKind.GUESS) +
                    quoted(LevelKind.QUOTE_AUTHOR)
                RUSH -> listOf(LevelKind.TRUE_FALSE, LevelKind.RIDDLE) + quoted(LevelKind.QUOTE_TRUE)
                PERFECTION -> listOf(LevelKind.RIDDLE, LevelKind.GAP, LevelKind.SYNONYM, LevelKind.GUESS) +
                    quoted(LevelKind.QUOTE_GAP, LevelKind.QUOTE_AUTHOR)
                SHUFFLE -> listOf(LevelKind.RIDDLE, LevelKind.GAP, LevelKind.SYNONYM, LevelKind.TRUE_FALSE,
                    LevelKind.GUESS, LevelKind.MATCH) +
                    quoted(LevelKind.QUOTE_GAP, LevelKind.QUOTE_AUTHOR, LevelKind.QUOTE_TRUE)
                DAILY, REVIEW, MISSED, WARMUP -> listOf(LevelKind.GUESS, LevelKind.GAP, LevelKind.SYNONYM,
                    LevelKind.TRUE_FALSE, LevelKind.RIDDLE)
                DEFINE -> listOf(LevelKind.GUESS)
                RIGHT_WORD -> listOf(LevelKind.RIDDLE)
                ODD_ONE -> listOf(LevelKind.ODD_ONE)
                FILL_GAP -> listOf(LevelKind.GAP, LevelKind.GAP) + quoted(LevelKind.QUOTE_GAP)
                SAY_BETTER -> listOf(LevelKind.SAY_BETTER)
                WELL_USED -> listOf(LevelKind.WELL_USED)
                TRUE_OR_FALSE -> listOf(LevelKind.TRUE_FALSE, LevelKind.TRUE_FALSE) + quoted(LevelKind.QUOTE_TRUE)
                WELL_SAID -> listOf(LevelKind.IDIOM)
                PAIR -> listOf(LevelKind.MATCH)
                QUOTES -> quoted(LevelKind.QUOTE_AUTHOR, LevelKind.QUOTE_GAP, LevelKind.QUOTE_TRUE)
                    .ifEmpty { listOf(LevelKind.RIDDLE) }
            }
        }

    /** Modes that go straight on to the next question, the clock running. */
    val isFast: Boolean get() = this == RUSH || this == WARMUP

    /** Modes that ask their own list of words, in order, once each. */
    val keepsOrder: Boolean get() = this == DAILY || this == REVIEW || this == MISSED

    /** The points a finished game earns: a little for taking part, more for each right answer. */
    fun points(correct: Int, asked: Int): Int = when {
        asked <= 0 -> 0
        this == DAILY -> 20 + correct * 6
        this == REVIEW -> 5 + correct * 3
        else -> 5 + minOf(correct * 2, 40)
    }

    companion object {
        /** The slips a warm-up forgives before it ends. */
        const val WARMUP_SLIPS = 3

        fun of(id: String): GameMode = entries.firstOrNull { it.id == id } ?: SHUFFLE

        /**
         * The exercises the language has the material for, in the order of
         * their grid: the quotations need enough of them, with enough
         * different authors, and the expressions a few.
         */
        val playableExercises: List<GameMode>
            get() = listOf(DEFINE, RIGHT_WORD, ODD_ONE, FILL_GAP, SAY_BETTER, WELL_USED, TRUE_OR_FALSE, WELL_SAID,
                QUOTES, PAIR).filter { mode ->
                when (mode) {
                    QUOTES -> QuoteBank.playable
                    WELL_SAID -> ExpressionCatalog.all.size >= 4
                    else -> canPlay(null)
                }
            }

        /**
         * Whether a game on these words can ask at least one question. The
         * wrong answers come from the whole catalogue, so one word is enough
         * to play, as long as the catalogue can fill the four options.
         */
        fun canPlay(pool: List<Word>?): Boolean = Catalog.all.size >= 4 && pool?.isEmpty() != true
    }
}

/**
 * The words missed lately, the latest first: in games, levels and duels. A
 * word leaves the list the next time it is answered right.
 */
object MissedWords {
    private const val KEY = "missedWords"
    private const val CAPACITY = 60

    var lemmas by mutableStateOf<List<String>>(emptyList())
        private set

    fun load() {
        lemmas = Prefs.list(KEY)
    }

    /** The missed words that still exist in the language's catalogue. */
    val words: List<Word> get() = lemmas.mapNotNull { Catalog.word(it) }

    fun note(lemma: String, correct: Boolean) {
        val list = ((if (correct) emptyList() else listOf(lemma)) + lemmas.filter { it != lemma }).take(CAPACITY)
        if (list == lemmas) return
        lemmas = list
        Prefs.putList(KEY, list)
    }

    /** A question of a duel, by its texts: the word it is about, when the catalogue has it. */
    fun noteDuel(question: String, answer: String?, correct: Boolean) {
        val word = listOfNotNull(question, answer).firstNotNullOfOrNull { Catalog.word(it) } ?: return
        note(word.text, correct)
    }

    fun reset() {
        lemmas = emptyList()
        Prefs.remove(KEY)
    }
}
