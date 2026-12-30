package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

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

/** What must reach the server even when the duel's screen is closed meanwhile. */
val duelScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

/**
 * An end of game to send (again): the game being played (a forfeit if the app
 * is closed), or a result that could not leave.
 */
@Serializable
internal data class PendingFinish(
    val userId: String,
    val matchId: String,
    val answers: List<DuelAnswer>,
    val abandoned: Boolean,
    /** The subject picked for the member's round. */
    val pick: String? = null,
) {
    /** What `duel_finish_match_v2` takes. */
    val parameters: JsonObject
        get() = buildJsonObject {
            put("p_match_id", matchId)
            put("p_answers", DuelJson.encodeToJsonElement(answers))
            put("p_abandoned", abandoned)
            if (pick != null) put("p_pick", pick)
        }
}

/**
 * The ranked duels through Supabase: the page (trophies, leagues, history),
 * the start of a game, its result and the friends' table. The server does all
 * the counting. This service keeps the last page received to show it at once
 * at the next launch, and sends later a result that could not leave (network
 * lost at the end of a game). Observable from Compose.
 */
object DuelService {
    private const val HOME_KEY = "bovary_duel_home_cache"
    private const val PENDING_KEY = "bovary_duel_pending_finish"

    @Serializable
    private data class CachedHome(val userId: String, val home: DuelHome)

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

    /** The account `home` belongs to: another account empties the page kept. */
    private var homeUserId: String? = null

    /** The language already given to the server for this account ("<account>|<language>"). */
    private var languageSent: String? = null

    /** The language the server really asks its questions in, by language of the app: its answer to `duel_set_language`. */
    private val questionLanguages = ConcurrentHashMap<String, String>()

    /** The language of the member's questions: their own, unless the server has too few in it. */
    val questionLanguage: String
        get() = Translations.language.code.let { questionLanguages[it] ?: it }

    /** The end of game on its way: nothing sends the same one again meanwhile. */
    private var finishing: Deferred<DuelResult>? = null

    init {
        Prefs.string(HOME_KEY)?.let { kept ->
            runCatching { DuelJson.decodeFromString<CachedHome>(kept) }.getOrNull()?.let {
                home = it.home
                homeUserId = it.userId
            }
        }
    }

    private suspend inline fun <reified T> call(function: String, parameters: JsonObject = JsonObject(emptyMap())): T {
        val text = Backend.rpc(function, parameters)
        return withContext(Dispatchers.Default) { DuelJson.decodeFromString<T>(text) }
    }

    // The page

    suspend fun refreshHome() {
        val userId = DuelAccount.userId
        if (userId == null) {
            home = null
            leaderboard = emptyList()
            return
        }
        if (homeUserId != userId) {
            home = null
            leaderboard = emptyList()
        }
        isLoadingHome = true
        try {
            // Never a spinner forever: these two are tried again on the next visit, and a
            // page the server does not send in time counts as a failure.
            withTimeoutOrNull(5_000) { flushPendingFinish() }
            withTimeoutOrNull(4_000) { sendLanguageIfNeeded(userId) }
            val fresh = withTimeoutOrNull(12_000) { call<DuelHome>("duel_home") } ?: throw DuelError.Underlying("timeout")
            home = fresh
            homeFailed = false
            homeError = null
            homeUserId = userId
            Prefs.putString(HOME_KEY, DuelJson.encodeToString(CachedHome.serializer(), CachedHome(userId, fresh)))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            homeFailed = home == null
            homeError = error.message ?: error.toString()
        } finally {
            isLoadingHome = false
        }
    }

    /**
     * Tells the server the language of the questions and of the leagues' names, before the
     * page, then at each change of language or account. Without an answer the questions
     * stay in English until the next visit.
     */
    private suspend fun sendLanguageIfNeeded(userId: String) {
        val language = Translations.language.code
        val key = "$userId|$language"
        if (languageSent == key) return
        try {
            var settled = setLanguage(language)
            // No question in traditional characters yet: the simplified ones rather than English.
            if (settled != language && language == AppLanguage.CHINESE_TRADITIONAL.code) {
                settled = setLanguage(AppLanguage.CHINESE.code)
            }
            questionLanguages[language] = settled
            languageSent = key
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }

    /** Asks for questions in `language`; returns the one the server settles on. */
    private suspend fun setLanguage(language: String): String =
        call("duel_set_language", buildJsonObject { put("p_lang", language) })

    suspend fun refreshLeaderboard() {
        if (!DuelAccount.isSignedIn) {
            leaderboard = emptyList()
            return
        }
        try {
            leaderboard = call("duel_friends_leaderboard")
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The table already there stays.
        }
    }

    /** Once a game's screen is closed: the page and the table follow, whatever is on screen. */
    fun refreshAfterGame() {
        duelScope.launch {
            refreshHome()
            refreshLeaderboard()
        }
    }

    // A game

    /**
     * Starts a game on the member's subject (`DuelTopic.current`). It is noted as "being
     * played" on the device: if the app is closed before the end, the next visit of the page
     * sends it as a forfeit (a defeat). Throws a `DuelError`.
     */
    suspend fun startMatch(): DuelMatch {
        DuelAccount.ensureSignedIn()
        val userId = DuelAccount.userId ?: throw DuelError.NotSignedIn()
        // The server counts any game still open as a forfeit when the next one starts: a
        // result left waiting (network lost) must leave before.
        flushPendingFinish(evenWhilePlaying = true)
        withTimeoutOrNull(4_000) { sendLanguageIfNeeded(userId) }
        try {
            // Bovary never stages a fake disconnection (`p_can_forfeit` false).
            val language = questionLanguage
            val match = try {
                call<DuelMatch>("duel_start_match_v3", buildJsonObject {
                    put("p_can_forfeit", false)
                    put("p_lang", language)
                    put("p_subject", DuelTopic.current.id)
                })
            } catch (error: Exception) {
                // A server without v3 yet plays a mixed duel with v2.
                if (!isUnknownFunction(error)) throw error
                call<DuelMatch>("duel_start_match_v2", buildJsonObject {
                    put("p_can_forfeit", false)
                    put("p_lang", language)
                })
            }
            storePending(PendingFinish(userId, match.matchId, emptyList(), abandoned = true))
            return match
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw DuelError.from(error)
        }
    }

    /** PostgREST does not find the function with these parameters (PGRST202). */
    internal fun isUnknownFunction(error: Throwable): Boolean {
        val text = "$error ${error.message}".lowercase()
        return "pgrst202" in text || "could not find the function" in text
    }

    /**
     * Sends the end of a game and applies the result to the page. The answers are kept and
     * sent again later when the network fails. It goes on to its end when the screen that
     * asked is closed. Throws a `DuelError`.
     */
    suspend fun finishMatch(matchId: String, answers: List<DuelAnswer>, abandoned: Boolean, pick: String?): DuelResult {
        val userId = DuelAccount.userId ?: throw DuelError.NotSignedIn()
        val pending = PendingFinish(userId, matchId, answers, abandoned, pick)
        storePending(pending)
        val sending = duelScope.async {
            call<DuelResult>("duel_finish_match_v2", pending.parameters).also {
                clearPending(matchId)
                apply(it)
            }
        }
        finishing = sending
        try {
            return sending.await()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw DuelError.from(error)
        }
    }

    private fun apply(result: DuelResult) {
        // Only the last game counts: a defeat after a victory clears the animation.
        pendingLeagueGain = if (result.won && result.trophiesAfter > result.trophiesBefore) {
            DuelLeagueGain(result.trophiesBefore, result.trophiesAfter)
        } else null
        home = home?.copy(profile = result.profile)
    }

    /** The gain to show, once: null afterwards. */
    fun takePendingLeagueGain(): DuelLeagueGain? = pendingLeagueGain.also { pendingLeagueGain = null }

    // The end of game waiting to leave

    internal fun loadPending(): PendingFinish? =
        Prefs.string(PENDING_KEY)?.let { runCatching { DuelJson.decodeFromString<PendingFinish>(it) }.getOrNull() }

    internal fun storePending(pending: PendingFinish) =
        Prefs.putString(PENDING_KEY, DuelJson.encodeToString(PendingFinish.serializer(), pending))

    internal fun clearPending(matchId: String) {
        if (loadPending()?.matchId == matchId) Prefs.remove(PENDING_KEY)
    }

    private suspend fun flushPendingFinish(evenWhilePlaying: Boolean = false) {
        // A result on its way arrives first; it clears what it sent.
        finishing?.join()
        if (isPlaying && !evenWhilePlaying) return
        val pending = loadPending() ?: return
        if (pending.userId != DuelAccount.userId) {
            Prefs.remove(PENDING_KEY)
            return
        }
        try {
            Backend.rpc("duel_finish_match_v2", pending.parameters)
            clearPending(pending.matchId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // A game the server does not know (another account, database reset): nothing to send.
            if ("match_not_found" in error.message.orEmpty().lowercase()) clearPending(pending.matchId)
        }
    }

    /** After a sign-out or a deletion. */
    fun clearLocalState() {
        home = null
        homeError = null
        homeFailed = false
        homeUserId = null
        leaderboard = emptyList()
        pendingLeagueGain = null
        Prefs.remove(HOME_KEY)
        DuelReviewStore.clear()
    }
}
