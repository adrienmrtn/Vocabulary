package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.UserStore
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class FriendsLeaderboardPeriod(val rpcValue: String) { WEEK("week"), ALL("all") }

/** A row of `friends_leaderboard`: this week's Bovary points (or every word read). */
@Serializable
data class FriendLeaderboardEntry(
    @SerialName("user_id") val userId: String,
    val handle: String,
    val xp: Int = 0,
    @SerialName("is_me") val isMe: Boolean = false,
)

@Serializable
data class FriendRequest(
    @SerialName("request_id") val requestId: String,
    @SerialName("user_id") val userId: String,
    val handle: String,
)

enum class SendRequestOutcome { SENT, ACCEPTED }

class SocialError(val reason: Reason, detail: String? = null) : Exception(detail ?: reason.code) {
    enum class Reason(val code: String) {
        INVALID_HANDLE("invalid_handle"),
        HANDLE_TAKEN("handle_taken"),
        HANDLE_NOT_ALLOWED("handle_not_allowed"),
        USER_NOT_FOUND("user_not_found"),
        CANNOT_ADD_SELF("cannot_add_self"),
        ALREADY_FRIENDS("already_friends"),
        REQUEST_ALREADY_SENT("request_already_sent"),
        REQUEST_NOT_FOUND("request_not_found"),
        NOT_FRIENDS("not_friends"),
        NOT_SIGNED_IN("not_authenticated"),
        UNDERLYING("underlying"),
    }

    companion object {
        fun from(error: Throwable): SocialError {
            if (error is SocialError) return error
            val message = error.message.orEmpty().lowercase()
            return SocialError(Reason.entries.firstOrNull { it.code in message } ?: Reason.UNDERLYING, error.message)
        }
    }
}

/**
 * The friends: a handle (@…) per member, requests sent by handle, link or QR
 * code, and the leaderboard of friends (`SocialService.swift`). Observable
 * from Compose.
 */
object SocialService {
    private const val HANDLE_KEY = "bovary_my_handle"

    var myHandle by mutableStateOf(Prefs.string(HANDLE_KEY)?.takeIf { it.isNotEmpty() })
        private set
    var leaderboard by mutableStateOf<List<FriendLeaderboardEntry>>(emptyList())
        private set
    var pendingRequests by mutableStateOf<List<FriendRequest>>(emptyList())
        private set
    var period by mutableStateOf(FriendsLeaderboardPeriod.WEEK)
        private set
    var isLoadingHandle by mutableStateOf(false)
        private set
    var isLoadingLeaderboard by mutableStateOf(false)
        private set

    private fun remember(handle: String?) {
        myHandle = handle?.takeIf { it.isNotEmpty() }
        Prefs.putString(HANDLE_KEY, myHandle)
    }

    /** Runs a refresh: offline, or without the function on the server, what is on screen stays. */
    private suspend inline fun quietly(block: () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }

    /** Runs an action of the member: a failure is told, as a `SocialError`. */
    private suspend inline fun <T> asked(block: () -> T): T {
        if (!DuelAccount.isSignedIn) throw SocialError(SocialError.Reason.NOT_SIGNED_IN)
        return try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw SocialError.from(error)
        }
    }

    /** The member's handle; the server gives one on the first call. */
    suspend fun refreshMyHandle() {
        if (!DuelAccount.isSignedIn) return
        isLoadingHandle = true
        try {
            quietly { remember(DuelJson.decodeFromString<String>(Backend.rpc("friend_my_handle"))) }
        } finally {
            isLoadingHandle = false
        }
    }

    /** The handle as the server keeps it. Throws a `SocialError`, as the calls below. */
    suspend fun updateHandle(raw: String): String = asked {
        val updated = DuelJson.decodeFromString<String>(
            Backend.rpc("update_my_handle", buildJsonObject { put("new_handle", raw) }))
        remember(updated)
        updated
    }

    /** This week's points, the words read, the streak and the avatar: what friends see of the member. */
    suspend fun reportStats() {
        if (!DuelAccount.isSignedIn) return
        quietly {
            Backend.rpc("friend_report_stats", buildJsonObject {
                put("p_week_key", League.weekKey())
                put("p_week_points", League.myPoints)
                put("p_words_read", UserStore.state.history.size)
                put("p_streak", UserStore.streak)
                put("p_avatar_id", Avatars.mine)
            })
        }
    }

    suspend fun sendFriendRequest(handle: String): SendRequestOutcome = asked {
        val result = DuelJson.decodeFromString<String>(
            Backend.rpc("send_friend_request", buildJsonObject { put("target_handle", handle) }))
        val outcome = if (result == "accepted") SendRequestOutcome.ACCEPTED else SendRequestOutcome.SENT
        if (outcome == SendRequestOutcome.ACCEPTED) refreshLeaderboard()
        refreshPendingRequests()
        outcome
    }

    suspend fun respondToRequest(requestId: String, accept: Boolean) = asked {
        Backend.rpc("respond_friend_request", buildJsonObject {
            put("request_id", requestId)
            put("accept", accept)
        })
        refreshPendingRequests()
        if (accept) refreshLeaderboard()
    }

    suspend fun refreshPendingRequests() {
        if (!DuelAccount.isSignedIn) {
            pendingRequests = emptyList()
            return
        }
        quietly { pendingRequests = DuelJson.decodeFromString(Backend.rpc("pending_friend_requests")) }
    }

    suspend fun removeFriend(userId: String) = asked {
        Backend.rpc("remove_friend", buildJsonObject { put("friend", userId) })
        refreshLeaderboard()
    }

    suspend fun changePeriod(newPeriod: FriendsLeaderboardPeriod) {
        if (period == newPeriod) return
        period = newPeriod
        refreshLeaderboard()
    }

    suspend fun refreshLeaderboard() {
        if (!DuelAccount.isSignedIn) {
            leaderboard = emptyList()
            return
        }
        isLoadingLeaderboard = true
        try {
            quietly {
                leaderboard = DuelJson.decodeFromString(Backend.rpc("friends_leaderboard", buildJsonObject {
                    put("period", period.rpcValue)
                    put("p_week_key", League.weekKey())
                }))
            }
        } finally {
            isLoadingLeaderboard = false
        }
    }

    suspend fun refreshAll() {
        refreshMyHandle()
        reportStats()
        refreshLeaderboard()
        refreshPendingRequests()
    }

    /** After a change of account: nothing of the one before stays on screen. */
    fun clearLocalState() {
        remember(null)
        leaderboard = emptyList()
        pendingRequests = emptyList()
    }
}
