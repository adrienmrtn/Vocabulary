package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

sealed class DuelError(message: String) : Exception(message) {
    class NotSignedIn : DuelError("not_authenticated")

    /** Not enough questions or opponents on the server's side. */
    class Unavailable : DuelError("unavailable")
    class Underlying(message: String) : DuelError(message)

    companion object {
        fun from(error: Throwable): DuelError {
            val message = error.message.orEmpty().lowercase()
            return when {
                error is DuelError -> error
                "not_authenticated" in message -> NotSignedIn()
                "not_enough_questions" in message || "no_opponent" in message -> Unavailable()
                else -> Underlying(error.message.orEmpty())
            }
        }
    }
}

/**
 * The ranked duels through Supabase: the page (trophies, leagues, history),
 * the start of a game, its result and the friends' table. The server does all
 * the counting. Observable from Compose.
 *
 * Interface shared with the Duels page; the calls are ported by the owner of
 * the duels (`DuelService.swift`).
 */
object DuelService {
    var home by mutableStateOf<DuelHome?>(null)
        private set
    var leaderboard by mutableStateOf<List<DuelLeaderboardEntry>>(emptyList())
        private set
    var isLoadingHome by mutableStateOf(false)
        private set

    /** The last load of the page failed and nothing is kept to show. */
    var homeFailed by mutableStateOf(false)
        private set

    /** Why it failed, shown small under the message. */
    var homeError by mutableStateOf<String?>(null)
        private set

    /** A game is on screen: its pending end must not leave as a forfeit. */
    var isPlaying by mutableStateOf(false)

    /** The trophies won in the last game, until the page has shown them. In memory only. */
    var pendingLeagueGain by mutableStateOf<DuelLeagueGain?>(null)
        private set

    suspend fun refreshHome() {
        homeFailed = home == null
    }

    suspend fun refreshLeaderboard() = Unit

    /** Starts a game on the member's subject (`DuelTopic.current`). Throws a `DuelError`. */
    suspend fun startMatch(): DuelMatch = throw DuelError.Unavailable()

    /** Sends the end of a game; kept and sent again later when the network fails. Throws a `DuelError`. */
    suspend fun finishMatch(matchId: String, answers: List<DuelAnswer>, abandoned: Boolean, pick: String?): DuelResult =
        throw DuelError.Unavailable()

    /** The gain to show, once: null afterwards. */
    fun takePendingLeagueGain(): DuelLeagueGain? = pendingLeagueGain.also { pendingLeagueGain = null }

    /** After a sign-out or a deletion. */
    fun clearLocalState() {
        home = null
        leaderboard = emptyList()
        pendingLeagueGain = null
    }
}
