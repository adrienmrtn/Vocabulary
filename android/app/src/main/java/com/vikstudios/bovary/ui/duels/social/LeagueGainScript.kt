package com.vikstudios.bovary.ui.duels.social

import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelLeagueGain
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What the league card shows, step by step, after a victory: the trophies
 * climb from the old total to the new one; where a threshold is crossed the
 * gauge fills to its end, then the next league takes the card.
 */
object LeagueGainScript {
    enum class Kind { TICK, FULL, PROMOTED }

    data class Step(val kind: Kind, val trophies: Int, val league: DuelLeague?, val progress: Float, val pauseMillis: Long)

    private const val MOST_STEPS = 30

    /** The card before anything moves. */
    fun start(home: DuelHome, gain: DuelLeagueGain): Step {
        val league = home.leagueFor(gain.before)
        return Step(Kind.TICK, gain.before, league, league?.let { home.progress(gain.before, it) } ?: 0f, 0)
    }

    fun steps(home: DuelHome, gain: DuelLeagueGain): List<Step> = buildList {
        var league = home.leagueFor(gain.before)
        val delta = gain.after - gain.before
        val count = min(delta, MOST_STEPS)
        for (index in 1..count) {
            val fraction = index.toDouble() / count
            val eased = 1 - (1 - fraction) * (1 - fraction)
            val value = gain.before + (delta * eased).roundToInt()
            var next = home.nextLeague(league)
            while (next != null && value >= next.minTrophies) {
                add(Step(Kind.FULL, next.minTrophies, league, 1f, 400))
                league = next
                add(Step(Kind.PROMOTED, next.minTrophies, league, 0f, 900))
                next = home.nextLeague(league)
            }
            add(Step(Kind.TICK, value, league, league?.let { home.progress(value, it) } ?: 0f, 34 + (56 * fraction).toLong()))
        }
    }
}
