package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// The duels (`DuelModels.swift`): games of twenty questions against an
// opponent, with trophies and thirty leagues. Everything comes from the
// server (the `duel_*` functions of Supabase, see docs/duels.md); these types
// are the answers of those functions, read with `DuelJson`. An id is the
// UUID's text, as the server writes it.

/** A league: a threshold of trophies, a name (a writer) and a colour. */
@Serializable
data class DuelLeague(
    val position: Int,
    val slug: String,
    val name: String,
    @SerialName("min_trophies") val minTrophies: Int,
    /** Bovary's leagues have no pictures: null, and the backdrop is drawn (`DuelLeagueBackdrop`). */
    @SerialName("background_url") val backgroundUrl: String? = null,
    @SerialName("thumb_url") val thumbUrl: String? = null,
    @SerialName("accent_hex") val accentHex: String,
)

/** The member's trophies and statistics. */
@Serializable
data class DuelProfile(
    val trophies: Int,
    @SerialName("best_trophies") val bestTrophies: Int,
    val games: Int,
    val wins: Int,
    val losses: Int,
    @SerialName("win_streak") val winStreak: Int,
    @SerialName("best_win_streak") val bestWinStreak: Int,
    @SerialName("league_position") val leaguePosition: Int,
) {
    /** The share of victories, from 0 to 100; null until a game is played. */
    val winRate: Int? get() = if (games > 0) (wins.toDouble() / games * 100).roundToInt() else null
}

@Serializable
data class DuelOpponent(
    /** The opponent's account when it is a friend (friendly duel); absent in a ranked duel. */
    @SerialName("user_id") val userId: String? = null,
    val handle: String,
    @SerialName("country_code") val countryCode: String,
    @SerialName("avatar_id") val avatarId: String? = null,
    val trophies: Int,
    @SerialName("league_position") val leaguePosition: Int,
) {
    /** The country's flag, made from its two-letter code. */
    val flag: String
        get() {
            val letters = countryCode.uppercase().filter { it in 'A'..'Z' }
            return if (letters.length == 2) letters.map { String(Character.toChars(127_397 + it.code)) }.joinToString("") else ""
        }

    val initial: String get() = handle.take(1).uppercase(Translations.language.locale)
}

/** A finished game, in the history of the Duels page. */
@Serializable
data class DuelRecentMatch(
    @SerialName("match_id") val matchId: String,
    val opponent: DuelOpponent,
    val won: Boolean,
    val abandoned: Boolean,
    @SerialName("player_score") val playerScore: Int,
    @SerialName("opponent_score") val opponentScore: Int,
    @SerialName("trophies_delta") val trophiesDelta: Int,
)

/** The Duels page: `duel_home()`. */
@Serializable
data class DuelHome(
    val handle: String? = null,
    val profile: DuelProfile,
    val leagues: List<DuelLeague>,
    val recent: List<DuelRecentMatch>,
) {
    /** The league of a number of trophies: the highest whose threshold is reached. */
    fun leagueFor(trophies: Int): DuelLeague? =
        leagues.lastOrNull { it.minTrophies <= max(trophies, 0) } ?: leagues.firstOrNull()

    fun leagueAt(position: Int): DuelLeague? = leagues.firstOrNull { it.position == position }

    val currentLeague: DuelLeague? get() = leagueFor(profile.trophies)

    fun nextLeague(after: DuelLeague?): DuelLeague? = after?.let { leagueAt(it.position + 1) }

    /** The way done (0 to 1) from the threshold of the member's league to the next one's. */
    fun leagueProgress(trophies: Int): Float = leagueFor(trophies)?.let { progress(trophies, it) } ?: 0f

    /** The same in a given league: fills its gauge to the end before moving on to the next. */
    fun progress(trophies: Int, league: DuelLeague): Float {
        val span = (nextLeague(league) ?: return 1f).minTrophies - league.minTrophies
        return if (span > 0) ((trophies - league.minTrophies).toFloat() / span).coerceIn(0f, 1f) else 1f
    }
}

@Serializable
enum class DuelQuestionKind {
    @SerialName("mcq") MCQ,
    @SerialName("true_false") TRUE_FALSE,
    /** "Who is it?": a multiple choice about a picture. */
    @SerialName("portrait") PORTRAIT,
    /** A value to estimate: the closest scores. */
    @SerialName("slider") SLIDER,
}

@Serializable
data class DuelQuestion(
    val id: String,
    val kind: DuelQuestionKind,
    /**
     * Bovary's subject: meanings, synonyms, origins, speeches, quotes, expressions, and the
     * Practice exercises (w_odd, w_better, w_used, w_pairs, e_gap, e_era, e_origin, q_gap,
     * q_lit, q_tf, s_gap, s_title, s_tf).
     */
    val subject: String? = null,
    /** What is asked, as a key of the app's texts ("word_meaning", "speech_year"…). */
    val prompt: String? = null,
    /** The word, line, definition or title the question is about, in the duel's language. */
    val question: String,
    /** A second text: the definition or synonym a true/false proposes, the speaker of a line. */
    val detail: String? = null,
    val options: List<String>? = null,
    @SerialName("correct_index") val correctIndex: Int? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_credit") val imageCredit: String? = null,
    @SerialName("slider_min") val sliderMin: Double? = null,
    @SerialName("slider_max") val sliderMax: Double? = null,
    @SerialName("slider_step") val sliderStep: Double? = null,
    @SerialName("correct_value") val correctValue: Double? = null,
    val unit: String? = null,
    /** Shown after the answer, in the review. */
    val explanation: String? = null,
    @SerialName("time_limit_ms") val timeLimitMs: Int,
) {
    /** The options as shown: "#true" and "#false" in the app's language. */
    val shownOptions: List<String>
        get() = options.orEmpty().map {
            when (it) {
                "#true" -> tr("True")
                "#false" -> tr("False")
                "#well_used" -> tr("Well used")
                "#misused" -> tr("Misused")
                else -> it
            }
        }

    /** The instruction above the question, in the app's language. */
    val instruction: String
        get() = when (prompt) {
            "word_meaning" -> tr("What does this word mean?")
            "word_from_definition" -> tr("Which word has this meaning?")
            "word_meaning_tf" -> tr("Does this word have this meaning?")
            "word_synonym" -> tr("Which word is closest in meaning?")
            "word_synonym_tf" -> tr("Are these two words close in meaning?")
            "word_blank" -> tr("Which word fills the blank?")
            "word_origin" -> tr("Whose origin is this?")
            "word_picture" -> tr("Which word does this picture tell the story of?")
            "speech_year" -> tr("In which year was this speech given?")
            "speech_line_year" -> tr("In which year was this said?")
            "speech_speaker" -> tr("Who gave this speech?")
            "speech_line_speaker" -> tr("Who said this in a speech?")
            "speech_picture" -> tr("Which speech is this?")
            "speech_year_tf" -> tr("Was this speech given by them, that year?")
            "quote_author" -> tr("Who said it?")
            "quote_author_tf" -> tr("Did they say it?")
            "quote_year" -> tr("In which year?")
            "quote_complete" -> tr("Complete the quote")
            "expression_meaning" -> tr("What does this expression mean?")
            "expression_from_meaning" -> tr("Which expression means this?")
            "expression_meaning_tf" -> tr("Does this expression mean this?")
            "expression_story" -> tr("Which expression does this story tell?")
            "odd_one" -> tr("Which one doesn't belong?")
            "say_better" -> tr("Say it better: which word could replace the one in quotes?")
            "well_used" -> tr("Is the word in quotes well used here?")
            "word_pair" -> tr("Which pair goes together?")
            "quote_word" -> tr("Which word is missing from this line?")
            "quote_gap" -> tr("Which word is missing from the quote?")
            "speech_complete" -> tr("Which word is missing from the speech?")
            "speech_line_title" -> tr("Which speech is this line from?")
            "speech_line_speaker_tf" -> tr("Did they say it?")
            "expression_complete" -> tr("Complete the expression")
            "expression_era" -> tr("Where does this expression come from?")
            "expression_origin" -> tr("Which expression was born from this story?")
            else -> ""
        }

    /** The question's text, with the quotation marks of the language for lines and quotes. */
    val shownQuestion: String
        get() = if (question.isNotEmpty() && prompt in QUOTED) Quotes.wrap(question.trim { it in "«»“”„\"「」 \u00A0" }) else question

    /** The question and its instruction, as one text for the review. */
    val fullText: String get() = listOfNotNull(instruction, shownQuestion, detail).filter { it.isNotEmpty() }.joinToString("\n")

    private companion object {
        val QUOTED = setOf("speech_line_year", "speech_line_speaker", "quote_author", "quote_author_tf", "quote_year",
            "quote_complete", "quote_word", "quote_gap", "speech_complete", "speech_line_title", "speech_line_speaker_tf")
    }
}

/** The opponent's answer to a question, written by the server when the game starts. */
@Serializable
data class DuelBotAnswer(
    val correct: Boolean,
    val choice: Int? = null,
    val value: Double? = null,
    @SerialName("time_ms") val timeMs: Int,
)

@Serializable
enum class DuelRoundKind {
    /** Questions on every subject. */
    @SerialName("mixed") MIXED,
    /** One subject out of three: the member or the opponent picks. */
    @SerialName("pick") PICK,
    /** The last round: quick questions on short clocks. */
    @SerialName("sprint") SPRINT,
}

/** A subject offered for a pick round, with its five questions (and, ranked, the opponent's answers to them). */
@Serializable
data class DuelRoundOption(
    val subject: String,
    val questions: List<DuelQuestion>,
    val bot: List<DuelBotAnswer>? = null,
)

/**
 * A round: five questions. In a pick round, `picker` says who picks ("me" or
 * "opponent"); the questions are then in `options` (a list per subject
 * offered), except in a ranked duel when the opponent picks: the subject is
 * already set (`subject`).
 */
@Serializable
data class DuelRoundPlan(
    val number: Int,
    val kind: DuelRoundKind,
    val picker: String? = null,
    val subject: String? = null,
    val questions: List<DuelQuestion>? = null,
    val bot: List<DuelBotAnswer>? = null,
    val options: List<DuelRoundOption>? = null,
) {
    val isMyPick: Boolean get() = kind == DuelRoundKind.PICK && picker == "me"
}

/** A game started: `duel_start_match_v3()`. Four rounds of five questions. */
@Serializable
data class DuelMatch(
    @SerialName("match_id") val matchId: String,
    val opponent: DuelOpponent,
    val rounds: List<DuelRoundPlan>,
    /** The deciding question, played only when the twenty questions end in a draw. */
    val tiebreak: DuelQuestion,
    /** The opponent's answer to it (ranked duel). */
    @SerialName("tiebreak_bot") val tiebreakBot: DuelBotAnswer? = null,
    @SerialName("search_ms") val searchMs: Int,
    /**
     * Very rarely, the opponent disconnects after this question (1 is the first): the game
     * stops there and the member wins. Decided by the server; null otherwise.
     */
    @SerialName("opponent_leaves_after") val opponentLeavesAfter: Int? = null,
) {
    val questionCount: Int get() = rounds.size * QUESTIONS_PER_ROUND

    /** Every question that may be asked (to load their pictures ahead). */
    val allQuestions: List<DuelQuestion>
        get() = rounds.flatMap { round -> round.questions.orEmpty() + round.options.orEmpty().flatMap { it.questions } } + tiebreak

    companion object {
        const val QUESTIONS_PER_ROUND = 5
    }
}

/** The member's answer to a question, as it is sent to the server. */
@Serializable
data class DuelAnswer(
    /** The index of the option picked. */
    val c: Int? = null,
    /** The value picked on the slider. */
    val v: Double? = null,
    /** The time taken, in milliseconds. */
    val t: Int,
)

/** The result of a game: `duel_finish_match_v2()`. */
@Serializable
data class DuelResult(
    @SerialName("match_id") val matchId: String,
    val won: Boolean,
    val abandoned: Boolean,
    @SerialName("player_score") val playerScore: Int,
    @SerialName("opponent_score") val opponentScore: Int,
    val tiebreak: Boolean,
    @SerialName("trophies_before") val trophiesBefore: Int,
    @SerialName("trophies_delta") val trophiesDelta: Int,
    @SerialName("trophies_after") val trophiesAfter: Int,
    @SerialName("league_before") val leagueBefore: Int,
    @SerialName("league_after") val leagueAfter: Int,
    val profile: DuelProfile,
) {
    val promoted: Boolean get() = leagueAfter > leagueBefore
}

/** The trophies of a victory, for the gauge that fills when the member comes back to the page. */
data class DuelLeagueGain(val before: Int, val after: Int)

/** A row of the friends' trophies table: `duel_friends_leaderboard()`. */
@Serializable
data class DuelLeaderboardEntry(
    @SerialName("user_id") val userId: String,
    val handle: String,
    @SerialName("avatar_id") val avatarId: String? = null,
    val trophies: Int,
    @SerialName("league_position") val leaguePosition: Int,
    @SerialName("is_me") val isMe: Boolean,
    /** The friend has the app open right now (green dot). */
    val online: Boolean = false,
    /** The friend can be challenged: their app has the duels. */
    @SerialName("can_challenge") val canChallenge: Boolean = false,
)

// Duels between friends

/** An invitation received: `duel_ping()` reports it as long as it waits for an answer. */
@Serializable
data class DuelIncomingInvite(
    @SerialName("invite_id") val inviteId: String,
    val from: DuelOpponent,
    @SerialName("expires_in_ms") val expiresInMs: Int,
)

@Serializable
data class DuelPingResponse(val invite: DuelIncomingInvite? = null)

/** An invitation sent: `duel_invite_friend()`. */
@Serializable
data class DuelSentInvite(
    @SerialName("invite_id") val inviteId: String,
    @SerialName("expires_in_ms") val expiresInMs: Int,
    val me: DuelOpponent,
    val friend: DuelOpponent,
    val online: Boolean,
)

/** The start of a game between friends, received by both players. */
@Serializable
data class DuelFriendStart(
    @SerialName("match_id") val matchId: String,
    val me: DuelOpponent,
    val opponent: DuelOpponent,
    val rounds: List<DuelRoundPlan>,
    val tiebreak: DuelQuestion,
    /** The first question starts in so many milliseconds, for both players. */
    @SerialName("starts_in_ms") val startsInMs: Int,
) {
    /** The same game in the shape the play screen knows (without an opponent's script). */
    val match: DuelMatch get() = DuelMatch(matchId, opponent, rounds, tiebreak, searchMs = 0)
}

/**
 * Where an invitation sent stands (`duel_invite_status`), or the answer given
 * to one received (`duel_invite_respond`).
 */
@Serializable
data class DuelInviteOutcome(
    /** pending, accepted, declined, busy, cancelled, expired. */
    val status: String,
    val match: DuelFriendStart? = null,
)

/** The state of a game between friends, seen by this player: `duel_friend_state()`. */
@Serializable
data class DuelFriendState(
    @SerialName("match_id") val matchId: String,
    val finished: Boolean,
    /** The question being played (20: the deciding question). */
    val index: Int,
    /** How many questions are closed: their answers and points are known. */
    val resolved: Int,
    /** Positive: the question starts in so many ms; negative: it is already running. */
    @SerialName("question_starts_in_ms") val questionStartsInMs: Int,
    @SerialName("my_score") val myScore: Int,
    @SerialName("opponent_score") val opponentScore: Int,
    @SerialName("my_answered") val myAnswered: Boolean,
    @SerialName("opponent_answered") val opponentAnswered: Boolean,
    @SerialName("opponent_answers") val opponentAnswers: List<DuelAnswer>,
    @SerialName("my_points") val myPoints: List<Boolean>,
    @SerialName("opponent_points") val opponentPoints: List<Boolean>,
    val tiebreak: Boolean,
    /** The subjects kept for the pick rounds, by round number: {"2": "quotes"}. */
    val picks: Map<String, String>? = null,
    @SerialName("opponent_left") val opponentLeft: Boolean,
    /** Absent until the game ends on a winner. */
    val won: Boolean? = null,
    val draw: Boolean,
)

/** A friend's profile: `friend_profile()`. */
@Serializable
data class FriendProfile(
    @SerialName("user_id") val userId: String,
    val handle: String,
    @SerialName("avatar_id") val avatarId: String? = null,
    /** Points of the Bovary league this week (reported by the friend's app), and that week. */
    @SerialName("week_points") val weekPoints: Int,
    @SerialName("week_key") val weekKey: String? = null,
    @SerialName("words_read") val wordsRead: Int,
    val streak: Int,
    val trophies: Int,
    @SerialName("best_trophies") val bestTrophies: Int,
    @SerialName("league_position") val leaguePosition: Int,
    @SerialName("duel_games") val duelGames: Int,
    @SerialName("duel_wins") val duelWins: Int,
    /** The language the friend plays duels in; a friendly duel needs the same one. */
    val lang: String? = null,
    val online: Boolean,
    @SerialName("can_challenge") val canChallenge: Boolean,
    // Our friendly duels: played, won by me, won by them.
    @SerialName("friendly_played") val friendlyPlayed: Int,
    @SerialName("friendly_won") val friendlyWon: Int,
    @SerialName("friendly_lost") val friendlyLost: Int,
    /** Seconds since they were last in the app; null if never seen. */
    @SerialName("last_seen_seconds") val lastSeenSeconds: Int? = null,
)

/** The score of a question, worked out as the server recounts it (`duel_finish_match_v2`). */
object DuelScoring {
    data class Point(val player: Boolean, val opponent: Boolean)

    /** Who scores on a question: the member, the opponent, or both. */
    fun round(question: DuelQuestion, answer: DuelAnswer?, bot: DuelBotAnswer): Point {
        if (question.kind == DuelQuestionKind.SLIDER) {
            val correct = question.correctValue ?: return Point(false, false)
            val mine = answer?.v?.let { abs(it - correct) }
            val theirs = bot.value?.let { abs(it - correct) }
            if (mine == null || theirs == null) return Point(mine != null, theirs != null)
            return Point(mine <= theirs, theirs <= mine)
        }
        return Point(answer?.c != null && answer.c == question.correctIndex, bot.correct)
    }

    /** The deciding question: the closest wins; at the same distance, the fastest. */
    fun playerWinsTiebreak(question: DuelQuestion, answer: DuelAnswer?, bot: DuelBotAnswer): Boolean {
        val correct = question.correctValue ?: return false
        val mine = abs((answer?.v ?: return false) - correct)
        val theirs = abs((bot.value ?: return true) - correct)
        return if (mine != theirs) mine < theirs else answer.t <= bot.timeMs
    }
}
