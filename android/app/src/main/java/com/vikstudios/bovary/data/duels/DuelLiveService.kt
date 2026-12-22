package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
 * The duels between friends through Supabase (`DuelLiveService.swift`): the
 * presence (green dot), the invitations and the live game. While the app is
 * open it signals itself every four seconds (`duel_ping`), which keeps the
 * dot green and brings any invitation. `start` and `stop` are called by the
 * shell as the app comes and goes; an invitation shows in
 * `DuelInviteBannerHost`, over everything.
 */
object DuelLiveService {
    private const val PING_MILLIS = 4_000L
    private const val PING_TIMEOUT_MILLIS = 6_000L

    /** The invitation waiting for an answer, and when it falls (`System.currentTimeMillis`). */
    var incoming by mutableStateOf<DuelIncomingInvite?>(null)
        private set
    var incomingDeadline by mutableStateOf<Long?>(null)
        private set

    /** A game between friends is on screen (an invitation sent included). */
    var isInFriendDuel by mutableStateOf(false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pinging: Job? = null
    private var expiry: Job? = null

    /** An invitation just answered: the next signal must not show it again. */
    private var answered: String? = null

    /** At launch and on each return to the front: starts to signal. */
    fun start() {
        if (pinging != null) return
        pinging = scope.launch {
            while (true) {
                ping()
                delay(PING_MILLIS)
            }
        }
    }

    /** The app goes to the background: no more signals, and the green dot goes out at once. */
    fun stop() {
        val running = pinging ?: return
        running.cancel()
        pinging = null
        clearIncoming()
        if (DuelAccount.isSignedIn) scope.launch { runCatching { Backend.rpc("duel_go_offline") } }
    }

    /** A signal right now, without waiting for the next turn: "I am no longer playing". */
    fun pingNow() {
        if (pinging != null) scope.launch { ping() }
    }

    private suspend fun ping() {
        if (!DuelAccount.isSignedIn) return clearIncoming()
        val busy = isInFriendDuel || DuelService.isPlaying
        // Offline, or a server without the duels between friends: tried again next turn.
        val text = try {
            withTimeoutOrNull(PING_TIMEOUT_MILLIS) {
                Backend.rpc("duel_ping", buildJsonObject {
                    put("p_lang", Translations.language.code)
                    put("p_busy", busy)
                })
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        if (text != null) runCatching { DuelJson.decodeFromString<DuelPingResponse>(text) }.onSuccess { receive(it.invite) }
        if (incomingDeadline?.let { System.currentTimeMillis() > it } == true) clearIncoming()
    }

    private fun receive(invite: DuelIncomingInvite?) {
        if (invite == null) return clearIncoming()
        // A signal that left before `stop` can come back after it.
        if (pinging == null || invite.inviteId == answered || invite.inviteId == incoming?.inviteId) return
        val left = invite.expiresInMs.coerceAtLeast(0).toLong()
        incoming = invite
        incomingDeadline = System.currentTimeMillis() + left
        DuelHaptics.opponentFound()
        // The banner falls when the invitation expires, without waiting for the next signal.
        expiry?.cancel()
        expiry = scope.launch {
            delay(left)
            clearIncoming()
        }
    }

    private fun clearIncoming() {
        expiry?.cancel()
        incoming = null
        incomingDeadline = null
    }

    /** Challenges a friend, who has fifteen seconds to answer. Throws a `DuelInviteError`. */
    suspend fun invite(friendId: String): DuelSentInvite {
        if (!DuelAccount.isSignedIn) throw DuelInviteError.NotSignedIn()
        return try {
            DuelJson.decodeFromString(Backend.rpc("duel_invite_friend", buildJsonObject { put("p_friend", friendId) }))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw DuelInviteError.from(error)
        }
    }

    suspend fun inviteStatus(inviteId: String): DuelInviteOutcome =
        DuelJson.decodeFromString(Backend.rpc("duel_invite_status", buildJsonObject { put("p_invite", inviteId) }))

    suspend fun cancelInvite(inviteId: String) = quietly("duel_invite_cancel", buildJsonObject { put("p_invite", inviteId) })

    /** The game to play when the invitation is accepted in time, else null. */
    suspend fun respond(invite: DuelIncomingInvite, accept: Boolean): DuelFriendStart? {
        answered = invite.inviteId
        clearIncoming()
        return try {
            val outcome = DuelJson.decodeFromString<DuelInviteOutcome>(Backend.rpc("duel_invite_respond", buildJsonObject {
                put("p_invite", invite.inviteId)
                put("p_accept", accept)
            }))
            outcome.match.takeIf { outcome.status == "accepted" }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    suspend fun state(matchId: String): DuelFriendState =
        DuelJson.decodeFromString(Backend.rpc("duel_friend_state", buildJsonObject { put("p_match", matchId) }))

    suspend fun answer(matchId: String, index: Int, answer: DuelAnswer): DuelFriendState =
        DuelJson.decodeFromString(Backend.rpc("duel_friend_answer", buildJsonObject {
            put("p_match", matchId)
            put("p_index", index)
            put("p_answer", DuelJson.encodeToJsonElement(DuelAnswer.serializer(), answer))
        }))

    /** The subject the member chose for a pick round. */
    suspend fun pick(matchId: String, round: Int, subject: String): DuelFriendState =
        DuelJson.decodeFromString(Backend.rpc("duel_friend_pick", buildJsonObject {
            put("p_match", matchId)
            put("p_round", round)
            put("p_subject", subject)
        }))

    suspend fun leave(matchId: String) = quietly("duel_friend_leave", buildJsonObject { put("p_match", matchId) })

    /** Throws a `SocialError`. */
    suspend fun friendProfile(userId: String): FriendProfile {
        if (!DuelAccount.isSignedIn) throw SocialError(SocialError.Reason.NOT_SIGNED_IN)
        return try {
            DuelJson.decodeFromString(Backend.rpc("friend_profile", buildJsonObject { put("target", userId) }))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw SocialError.from(error)
        }
    }

    private suspend fun quietly(function: String, parameters: JsonObject) {
        try {
            Backend.rpc(function, parameters)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }
}
