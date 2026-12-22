package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.ui.Palette
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.IsoFields
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A weekly league played against simulated readers (`League.swift`). Points
 * come from what the member really does (words read, stories finished, quizzes
 * passed, days active); the other readers' scores grow through the week along
 * their own curves. At the end of the week the top five climb a tier, the last
 * five go down one.
 */
object League {
    data class Tier(val name: String, val color: Color, val art: String)

    data class Reader(val id: String, val name: String, val points: Int, val streak: Int, val isMe: Boolean, val hue: Int)

    data class Outcome(val rank: Int, val fromTier: Int, val toTier: Int)

    val tiers = listOf(
        Tier("Quill", Palette.sky, "iso_tier_quill"),
        Tier("Inkwell", Palette.lagoon, "iso_tier_inkwell"),
        Tier("Lamp", Color(0xFFF5A623), "iso_tier_lamp"),
        Tier("Laurel", Color(0xFFF04E37), "iso_tier_laurel"),
        Tier("Silver Laurel", Palette.plum, "iso_tier_silverlaurel"),
        Tier("Pantheon", Palette.brandBlue, "iso_tier_pantheon"),
    )

    const val SIZE = 20
    const val MOVERS = 5

    private const val TIER_KEY = "leagueTier"
    private const val WEEK_KEY = "leagueWeek"
    private const val LEDGER_KEY = "leagueLedger"
    private const val SNAPSHOT_KEY = "leagueSnapshot"
    private const val PROMOTED_KEY = "leaguePromotedOnce"

    var tier by mutableIntStateOf(0)
        private set

    /** How the week that just ended went, until the member has seen it (`LeagueOutcomeView`). */
    var outcome by mutableStateOf<Outcome?>(null)

    private var tick by mutableIntStateOf(0)

    fun load() {
        tier = Prefs.int(TIER_KEY, 0).coerceIn(0, tiers.size - 1)
    }

    // Weeks, from Monday, as in the ISO calendar.

    fun weekKey(date: LocalDate = Days.today()): String =
        "${date.get(IsoFields.WEEK_BASED_YEAR)}-${date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"

    private fun monday(): LocalDate = Days.today().let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }

    private val weekStart: ZonedDateTime get() = monday().atStartOfDay(ZoneId.systemDefault())
    private val weekEnd: ZonedDateTime get() = monday().plusDays(7).atStartOfDay(ZoneId.systemDefault())

    /** From 0 when the week starts to 1 when it ends. */
    val progress: Double
        get() {
            val start = weekStart
            val total = Duration.between(start, weekEnd).seconds.toDouble()
            return (Duration.between(start, ZonedDateTime.now()).seconds / total).coerceIn(0.0, 1.0)
        }

    val daysLeft: Int
        get() = maxOf(0, ceil(Duration.between(ZonedDateTime.now(), weekEnd).seconds / 86_400.0).toInt())

    /** Points for what leaves no trace elsewhere: a story, a quiz. */
    fun add(points: Int) {
        val week = weekKey()
        val ledger = Prefs.intMap(LEDGER_KEY).toMutableMap()
        ledger[week] = (ledger[week] ?: 0) + points
        // Only the last few weeks are worth keeping.
        if (ledger.size > 8) ledger.keys.sorted().dropLast(8).forEach { ledger.remove(it) }
        Prefs.putIntMap(LEDGER_KEY, ledger)
        refresh()
    }

    /** This week's points: ten per word read, twenty per active day, and what the ledger holds. */
    val myPoints: Int
        get() {
            val start = monday()
            val words = UserStore.state.history.count { entry -> localDay(entry.seenAt)?.let { it >= start } == true }
            val first = start.toString()
            val days = UserStore.state.activityDays.count { it >= first }
            return words * 10 + days * 20 + (Prefs.intMap(LEDGER_KEY)[weekKey()] ?: 0)
        }

    // The other readers

    private val firstNames = listOf(
        "Camille", "Hugo", "Léa", "Noah", "Inès", "Sacha", "Clara", "Elias", "Maya", "Louis",
        "Sofia", "Jonas", "Amira", "Théo", "Nora", "Adam", "Lina", "Gabriel", "Zoé", "Yanis",
        "Emma", "Oscar", "Alma", "Victor", "Iris", "Malik", "Rose", "Anton", "Jade", "Milan",
        "Eva", "Samuel", "Lucia", "Felix", "Hana", "Arthur", "Nina", "Leo", "Mila", "Tom",
        "Sara", "Ilyes", "Julia", "Max", "Aya", "Paul", "Elena", "Rayan", "Chloé", "Enzo",
    )
    private const val INITIALS = "ABCDEFGHJKLMNPRSTVW"

    /** A small deterministic random generator, so the same week always shows the same readers. */
    private class Seeded(text: String) {
        private var state = text.codePoints().toArray()
            .fold(1469598103934665603uL) { hash, code -> (hash xor code.toULong()) * 1099511628211uL }

        fun next(): Double {
            state = state * 6364136223846793005uL + 1442695040888963407uL
            return ((state shr 33) and 0x7FFFFFFFuL).toDouble() / 0x7FFFFFFF.toDouble()
        }
    }

    data class Rival(val name: String, val total: Double, val pace: Double, val streak: Int, val hue: Int)

    /** The nineteen other readers of a tier in a week, with their final score and the shape of their week. */
    fun rivals(week: String, tier: Int): List<Rival> {
        val random = Seeded("$week#$tier")
        val base = 260.0 + 230.0 * tier
        val used = mutableSetOf<String>()
        return (0 until SIZE - 1).map { index ->
            var name: String
            do {
                val first = firstNames[(random.next() * firstNames.size).toInt() % firstNames.size]
                val initial = INITIALS[(random.next() * INITIALS.length).toInt() % INITIALS.length]
                name = "$first $initial."
            } while (!used.add(name))
            // A few very keen readers, many steady ones, some who fade.
            val keen = random.next().pow(1.6)
            val total = base * (0.25 + 2.1 * keen)
            val pace = 0.6 + random.next() * 0.9
            val streak = 1 + (random.next() * (3 + tier * 6)).toInt()
            Rival(name, total, pace, streak, index % 6)
        }
    }

    /** The standings now, best first. */
    val standings: List<Reader>
        get() {
            tick
            val t = progress
            // A slight wobble through the day, so the table moves while one watches.
            val hour = ZonedDateTime.now().hour.toDouble()
            val others = rivals(weekKey(), tier).mapIndexed { index, rival ->
                val wobble = 1 + 0.04 * sin(hour * 0.9 + index)
                val points = (rival.total * t.pow(rival.pace) * wobble).roundToInt()
                Reader("r$index", rival.name, maxOf(0, points), rival.streak, false, rival.hue)
            }
            val me = Reader("me", UserStore.state.displayName.ifEmpty { tr("You") }, myPoints, UserStore.streak, true, 0)
            return (others + me).sortedWith(compareByDescending<Reader> { it.points }.thenByDescending { it.isMe })
        }

    val myRank: Int get() = standings.indexOfFirst { it.isMe } + 1

    /**
     * Called when the app comes to the front: keeps this week's score and, on
     * a new week, settles the one that ended.
     */
    fun refresh() {
        val now = weekKey()
        val last = Prefs.string(WEEK_KEY)
        Prefs.putString(WEEK_KEY, now)
        if (last != null && last != now) settle(last)
        Prefs.putInt(SNAPSHOT_KEY, myPoints)
        tick++
    }

    private fun settle(week: String) {
        val mine = Prefs.int(SNAPSHOT_KEY, 0)
        val rank = rivals(week, tier).count { it.total.roundToInt() > mine } + 1
        val from = tier
        val to = when {
            rank <= MOVERS && mine > 0 -> minOf(tier + 1, tiers.size - 1)
            rank > SIZE - MOVERS -> maxOf(tier - 1, 0)
            else -> tier
        }
        tier = to
        Prefs.putInt(TIER_KEY, to)
        if (to > from) Prefs.putBool(PROMOTED_KEY, true)
        // Only worth telling when something happened.
        if (mine > 0) {
            outcome = Outcome(rank, from, to)
            Analytics.track("league_settled", mapOf("rank" to rank, "from" to from, "to" to to, "points" to mine))
        }
        Rewards.check()
    }

    /** Back to the first tier and no points, when the member's data is erased. */
    fun reset() {
        tier = 0
        outcome = null
        listOf(TIER_KEY, WEEK_KEY, LEDGER_KEY, SNAPSHOT_KEY, PROMOTED_KEY).forEach { Prefs.remove(it) }
        tick++
    }

    val promotedOnce: Boolean get() = Prefs.bool(PROMOTED_KEY, false)
}
