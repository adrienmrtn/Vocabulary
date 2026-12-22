package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

sealed class DuelInviteError(message: String) : Exception(message) {
    class NotSignedIn : DuelInviteError("not_authenticated")
    class NotFriends : DuelInviteError("not_friends")

    /** The friend does not have the duels (app in another language, or out of date). */
    class FriendUnavailable : DuelInviteError("friend_unavailable")

    /** The friend is playing, or already facing another invitation. */
    class FriendBusy : DuelInviteError("friend_busy")
    class Underlying(message: String) : DuelInviteError(message)

    companion object {
        fun from(error: Throwable): DuelInviteError {
            val message = error.message.orEmpty().lowercase()
            return when {
                error is DuelInviteError -> error
                "not_authenticated" in message -> NotSignedIn()
                "not_friends" in message -> NotFriends()
                "friend_unavailable" in message -> FriendUnavailable()
                "friend_busy" in message -> FriendBusy()
                else -> Underlying(error.message.orEmpty())
            }
        }
    }
}

/**
 * The duels between friends through Supabase: the presence (green dot), the
 * invitations and the live game. While the app is open it signals itself
 * every four seconds (`duel_ping`), which keeps the dot green and brings any
 * invitation. `start` and `stop` are called by the shell as the app comes and
 * goes; an invitation shows in `DuelInviteBannerHost`, over everything.
 *
 * Interface shared with the friendly game; the calls are ported by the owner
 * of the friends (`DuelLiveService.swift`).
 */
object DuelLiveService {
    /** The invitation waiting for an answer, and when it falls (`System.currentTimeMillis`). */
    var incoming by mutableStateOf<DuelIncomingInvite?>(null)
        private set
    var incomingDeadline by mutableStateOf<Long?>(null)
        private set

    /** A game between friends is on screen (an invitation sent included). */
    var isInFriendDuel by mutableStateOf(false)

    fun start() = Unit

    fun stop() = Unit

    fun pingNow() = Unit

    /** Throws a `DuelInviteError`. */
    suspend fun invite(friendId: String): DuelSentInvite = throw DuelInviteError.FriendUnavailable()

    suspend fun inviteStatus(inviteId: String): DuelInviteOutcome = throw DuelInviteError.FriendUnavailable()

    suspend fun cancelInvite(inviteId: String) = Unit

    /** The game to play when the invitation is accepted in time, else null. */
    suspend fun respond(invite: DuelIncomingInvite, accept: Boolean): DuelFriendStart? = null

    suspend fun state(matchId: String): DuelFriendState = throw DuelInviteError.FriendUnavailable()

    suspend fun answer(matchId: String, index: Int, answer: DuelAnswer): DuelFriendState =
        throw DuelInviteError.FriendUnavailable()

    suspend fun pick(matchId: String, round: Int, subject: String): DuelFriendState = throw DuelInviteError.FriendUnavailable()

    suspend fun leave(matchId: String) = Unit

    suspend fun friendProfile(userId: String): FriendProfile = throw DuelInviteError.FriendUnavailable()
}
