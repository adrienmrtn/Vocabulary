package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.ui.Palette
import java.time.LocalTime

/**
 * The medals a member can earn (`Rewards.swift`). Each one is checked against
 * what the app already knows; a new one is announced by a banner that drops
 * from the top (`MedalBannerHost`).
 */
object Rewards {
    data class Medal(val id: String, val title: String, val detail: String, val color: Color) {
        /** The medal's drawing. */
        val art: String get() = "iso_medal_$id"
    }

    private val bronze = Color(0xFFC27C4A)
    private val gold = Color(0xFFF5A623)

    val medals = listOf(
        Medal("first_word", "First bloom", "Read your first word", Palette.lagoon),
        Medal("words_10", "First shelf", "Ten words read", bronze),
        Medal("words_100", "Library", "A hundred words read", Palette.sky),
        Medal("streak_3", "Spark", "Three days in a row", bronze),
        Medal("streak_7", "Steady flame", "Seven days in a row", Color(0xFFF04E37)),
        Medal("streak_30", "Bright sun", "Thirty days in a row", gold),
        Medal("streak_100", "Eternal flame", "A hundred days in a row", gold),
        Medal("streak_365", "A year of words", "A whole year, every day", Color(0xFF3FA672)),
        Medal("expression", "Turn of phrase", "Read the story of an expression", Palette.brandBlue),
        Medal("favorite", "Love at first sight", "Keep your first favorite word", Color(0xFFE58BA0)),
        Medal("collector", "Collector", "Keep twenty favorite words", gold),
        Medal("share", "Ambassador", "Share a word or a story", bronze),
        Medal("early", "Early bird", "Read a word before seven in the morning", bronze),
        Medal("night", "Night owl", "Read a word after ten at night", Palette.plum),
        Medal("promotion", "Rising", "Climb a league tier", Palette.brandBlue),
        Medal("goal_7", "On target", "Reach your daily goal on seven days", Palette.brandBlue),
        Medal("daily_7", "Challenger", "Take the challenge of the day seven times", Palette.coral),
        Medal("level_10", "Climber", "Pass level 10", Palette.lagoon),
        Medal("level_30", "Summit", "Pass level 30", Palette.blueDark),
        Medal("anchored_50", "Memory", "Anchor fifty words through review", Palette.plum),
        Medal("rank_scholar", "Scholar", "Earn 3,500 XP", Palette.amber),
    )

    private const val KEY = "medalsEarned"
    private const val PRIMED_KEY = "medalsPrimed"
    private const val SHARED_KEY = "medalShared"

    var earned by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The medals waiting for their banner, the one being announced first. */
    private var queue by mutableStateOf<List<Medal>>(emptyList())

    /** The medal being announced, if any. */
    val announcing: Medal? get() = queue.firstOrNull()

    fun load() {
        earned = Prefs.list(KEY).toSet()
    }

    /** Something was shared: a word, a lesson, a story. */
    fun noteShare() {
        Prefs.putBool(SHARED_KEY, true)
        check()
    }

    private fun qualifies(id: String, hour: Int): Boolean {
        val state = UserStore.state
        return when (id) {
            "first_word" -> state.history.isNotEmpty()
            "words_10" -> state.history.size >= 10
            "words_100" -> state.history.size >= 100
            "streak_3" -> UserStore.streak >= 3
            "streak_7" -> UserStore.streak >= 7
            "streak_30" -> UserStore.streak >= 30
            "streak_100" -> UserStore.streak >= 100
            "streak_365" -> UserStore.streak >= 365
            "favorite" -> state.favorites.isNotEmpty()
            "collector" -> state.favorites.size >= 20
            "share" -> Prefs.bool(SHARED_KEY, false)
            "early" -> hour in 4..6 && state.history.isNotEmpty()
            "night" -> (hour >= 22 || hour < 5) && state.history.isNotEmpty()
            "expression" -> ExpressionProgress.read.isNotEmpty()
            "promotion" -> League.promotedOnce
            "goal_7" -> Progression.goalDays.size >= 7
            "level_10" -> LevelStore.current > 10
            "level_30" -> LevelStore.current > 30
            "daily_7" -> DailyChallenge.days >= 7
            "anchored_50" -> ReviewStore.anchored >= 50
            "rank_scholar" -> Progression.totalPoints >= 3500
            else -> false
        }
    }

    /**
     * Looks for medals newly deserved. The first time this runs, medals already
     * deserved are given quietly: a member updating the app is not showered
     * with banners.
     */
    fun check(hour: Int = LocalTime.now().hour) {
        val quiet = !Prefs.bool(PRIMED_KEY, false)
        val fresh = medals.filter { it.id !in earned && qualifies(it.id, hour) }
        if (quiet) Prefs.putBool(PRIMED_KEY, true)
        if (fresh.isEmpty()) return
        earned = earned + fresh.map { it.id }
        Prefs.putList(KEY, earned)
        if (quiet) return
        fresh.forEach { Analytics.track("medal_earned", mapOf("medal" to it.id)) }
        queue = queue + fresh
    }

    /** Back to no medal, when the member's data is erased. */
    fun reset() {
        earned = emptySet()
        queue = emptyList()
        Prefs.remove(KEY)
        Prefs.remove(SHARED_KEY)
    }

    /** The banner was seen or tapped away: the next one, if any, can come. */
    fun dismiss() {
        queue = queue.drop(1)
    }
}
