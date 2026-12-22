package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
 * code, and the leaderboard of friends. Observable from Compose.
 *
 * Interface shared with the profile and the duels; the calls are ported by
 * the owner of the friends (`SocialService.swift`).
 */
object SocialService {
    var myHandle by mutableStateOf<String?>(null)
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

    suspend fun refreshMyHandle() = Unit

    /** The handle as the server keeps it. Throws a `SocialError`, as the calls below. */
    suspend fun updateHandle(raw: String): String = throw SocialError(SocialError.Reason.NOT_SIGNED_IN)

    /** This week's points, the words read and the streak, for the friends' tables. */
    suspend fun reportStats() = Unit

    suspend fun sendFriendRequest(handle: String): SendRequestOutcome = throw SocialError(SocialError.Reason.NOT_SIGNED_IN)

    suspend fun respondToRequest(requestId: String, accept: Boolean) = Unit

    suspend fun refreshPendingRequests() = Unit

    suspend fun removeFriend(userId: String) = Unit

    suspend fun changePeriod(newPeriod: FriendsLeaderboardPeriod) {
        period = newPeriod
        refreshLeaderboard()
    }

    suspend fun refreshLeaderboard() = Unit

    suspend fun refreshAll() = Unit
}
