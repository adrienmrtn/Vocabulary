package com.vikstudios.bovary.backend

import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.vikstudios.bovary.BovaryApplication
import com.vikstudios.bovary.BuildConfig
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserState
import com.vikstudios.bovary.data.UserStore
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.util.UUID

/**
 * The link to Supabase: the word catalogue, a silent anonymous account, and
 * the backup of the member's data, as `Backend` on iOS. Every call fails
 * quietly, because the app must keep working offline with the bundled
 * catalogue and the local store.
 */
object Backend {
    enum class Provider { GOOGLE }

    /** The member closed the sign-in without finishing it. */
    class Cancelled : Exception()

    /**
     * What device and server last agreed on, the server's copy as last read,
     * and the account both belong to: they tell a removal from an addition.
     */
    private const val SENT_KEY = "syncSent"
    private const val SEEN_KEY = "syncSeen"
    private const val SAVED_USER_KEY = "syncSavedUser"
    private const val REDIRECT = "bovary://login-callback"

    // The publishable key is meant to ship in the app; row-level security does the guarding.
    private const val PROJECT_URL = "https://ybufanypeamzxnsqsvzf.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_twI_ctVHUTvuE6u76mRbbA_yJQ73WTS"

    val client: SupabaseClient by lazy {
        createSupabaseClient(PROJECT_URL, PUBLISHABLE_KEY) {
            install(Auth) {
                scheme = "bovary"
                host = "login-callback"
            }
            install(Postgrest)
        }
    }

    /** One sign-in at a time: two started together would make two anonymous accounts. */
    private val signingIn = Mutex()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var signedIn = false
    private var pending: Job? = null

    /**
     * Goes up each time the account changes (sign-in, sign-out, deletion), so
     * that a request started for the previous account is not used for the next.
     */
    private var generation = 0
    /** The generation whose server copy has been fetched and merged into the device. */
    private var mergedGeneration = -1
    /**
     * When that copy was fetched. The app can stay open for days while the
     * member uses another device: an old copy is fetched again before a push.
     */
    private var mergedAt = 0L

    /** True once the member has signed in with Google (or, on iOS, Apple). */
    var hasAccount by mutableStateOf(false)
        private set

    /** The address of the member's account, when the provider shared one. */
    var accountEmail by mutableStateOf<String?>(null)
        private set

    /** Set when a sign-in link comes back to the app; the web sign-in waits for it. */
    private val callback = MutableStateFlow(0)

    /**
     * True only when the phone holds no session at all. Without a network the
     * session can be too old to use and yet still be there: the member is not
     * signed out, and a new anonymous account would take the place of theirs.
     */
    val isSignedOut: Boolean get() = client.auth.sessionStatus.value is SessionStatus.NotAuthenticated

    private suspend fun refreshAccount() {
        val user = when (client.auth.sessionStatus.value) {
            is SessionStatus.Authenticated -> client.auth.currentUserOrNull()
            is SessionStatus.NotAuthenticated -> null
            // Unusable for now, but still on the phone: the account stays shown.
            else -> runCatching { client.auth.sessionManager.loadSessionOrNull()?.user }.getOrNull() ?: return
        }
        hasAccount = user != null && user.isAnonymous != true
        accountEmail = if (hasAccount) user?.email?.takeIf { it.isNotEmpty() } else null
    }

    fun start() {
        UserStore.onChange = { scheduleSync() }
        LanguageStore.listeners += { scope.launch { refreshCatalog() } }
        scope.launch {
            var lost = false
            client.auth.sessionStatus.collect {
                refreshAccount()
                if (it is SessionStatus.RefreshFailure) lost = true
                // The network is back and the session with it: what waited goes out.
                if (it is SessionStatus.Authenticated && lost) {
                    lost = false
                    scheduleSync()
                }
            }
        }
        scope.launch {
            refreshCatalog()
            sync()
            // Purchases follow the account, from one device to the next.
            refreshAccount()
            linkPurchases()
        }
    }

    /** The app was opened by the sign-in link: Supabase reads the code in it. */
    fun handle(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "bovary" || data.host != "login-callback") return
        callback.value += 1
        client.handleDeeplinks(intent)
    }

    /** Download the published words of the chosen language and keep them for the next launch. */
    private suspend fun refreshCatalog() {
        val language = Translations.language
        try {
            val text = client.from("catalog_localized").select {
                filter { eq("language", language.code) }
            }.data
            val words = Catalog.json.decodeFromString<List<com.vikstudios.bovary.data.Word>>(text)
            if (words.isEmpty()) return
            withContext(Dispatchers.IO) {
                val file = Catalog.cacheFile(BovaryApplication.context, language)
                val temporary = java.io.File(file.parentFile, file.name + ".part")
                temporary.writeText(text)
                temporary.renameTo(file)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            // Offline, or the project is unreachable: keep what we have.
        }
    }

    /**
     * An anonymous account, so data can be backed up before the member signs in
     * with Google. Needs "Anonymous sign-ins" enabled in the project.
     */
    private suspend fun signInAnonymously() = signingIn.withLock {
        client.auth.sessionStatus.first { it !is SessionStatus.Initializing }
        if (client.auth.currentSessionOrNull() != null) {
            signedIn = true
        } else if (isSignedOut) {
            signedIn = try {
                client.auth.signInAnonymously()
                true
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                false
            }
        } else {
            // A session that could not be renewed yet: it is kept, and tried again later.
            signedIn = false
        }
        identifyPurchases()
    }

    /** The id of the Supabase account of the moment, anonymous or not; null before the first sign-in. */
    val userId: String? get() = client.auth.currentUserOrNull()?.id

    /** For what cannot wait for the launch's own sign-in, such as the duels. */
    suspend fun ensureSignedIn() = signInAnonymously()

    /** Calls a function of the database and gives its answer as JSON text. Throws as Supabase does. */
    suspend fun rpc(function: String, parameters: JsonObject = JsonObject(emptyMap())): String =
        client.postgrest.rpc(function, parameters).data

    /** RevenueCat's webhook finds the Supabase account by this attribute, anonymous or not, as on iOS. */
    private fun identifyPurchases() {
        client.auth.currentUserOrNull()?.id?.let { Subscriptions.identify(it.lowercase()) }
    }

    // Google

    /**
     * Sign in with the member's own account. What the account already holds
     * is joined with what is on this device, and the result is kept on both.
     *
     * Google uses the system's account sheet (Credential Manager) and hands its
     * identity token to Supabase. Without the web client id, or on a phone
     * whose Google Play services cannot show that sheet, it opens Supabase's
     * web sign-in instead, which comes back through "bovary://login-callback"
     * (in the project's redirect URLs). Android has no Sign in with Apple.
     */
    suspend fun signIn(activity: Activity, provider: Provider = Provider.GOOGLE) {
        val name = when (provider) { Provider.GOOGLE -> "google" }
        Analytics.track("account_sign_in_started", mapOf("provider" to name))
        try {
            if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) web(activity, Google) else google(activity)
        } catch (error: Exception) {
            val cancelled = isCancellation(error)
            Analytics.track(if (cancelled) "account_sign_in_cancelled" else "account_failed",
                mapOf("provider" to name, "error" to if (cancelled) null else error.toString()))
            throw error
        }
        Prefs.putString(Analytics.AUTH_PROVIDER_KEY, name)
        // Another account from here on: its copy has to be fetched and merged
        // before anything is pushed to it.
        pending?.cancel()
        generation += 1
        signedIn = true
        refreshAccount()
        // The collections and own words on this device were backed up under the
        // anonymous account just left, which still owns their ids: with new
        // ids, this account can keep them too.
        UserStore.renewIdentifiers()
        forgetSync()
        identifyPurchases()
        Analytics.track("account_connected", mapOf("provider" to name))
        linkPurchases()
        sync()
    }

    /**
     * Ties the purchases to a Google (or, on iOS, Apple) account, never to an anonymous
     * one. The id is the Supabase id in lower case, exactly as iOS sends it, so
     * both apps share the same RevenueCat customer.
     */
    private suspend fun linkPurchases() {
        val user = client.auth.currentUserOrNull() ?: return
        if (user.isAnonymous == true) return
        Subscriptions.logIn(user.id.lowercase())
    }

    private suspend fun google(activity: Activity) {
        val nonce = UUID.randomUUID().toString() + UUID.randomUUID().toString()
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(sha256(nonce))
            .build()
        val result = try {
            CredentialManager.create(activity)
                .getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (error: GetCredentialCancellationException) {
            throw Cancelled()
        } catch (error: NoCredentialException) {
            // No Google account on the phone: the browser lets the member sign in anyway.
            web(activity, Google)
            return
        } catch (error: GetCredentialProviderConfigurationException) {
            // Google Play services missing or too old for the account sheet.
            web(activity, Google)
            return
        } catch (error: GetCredentialUnsupportedException) {
            web(activity, Google)
            return
        }
        val credential = result.credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Unexpected credential")
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        client.auth.signInWith(IDToken) {
            idToken = token
            this.provider = Google
            this.nonce = nonce
        }
    }

    /**
     * The web sign-in: the browser opens, and the app waits for the link back.
     * Coming back to the app without it means the member gave up.
     */
    private suspend fun web(activity: Activity, provider: io.github.jan.supabase.auth.providers.OAuthProvider) {
        val before = callback.value
        val lifecycle = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        client.auth.signInWith(provider, redirectUrl = REDIRECT)
        // The browser is in front: wait for the app to come back.
        if (lifecycle != null) {
            withTimeoutOrNull(2_000) {
                lifecycle.currentStateFlow.first { !it.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
            }
            lifecycle.currentStateFlow.first { it.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
        }
        // The link, if it came, arrives with the return; give it a moment.
        val linked = withTimeoutOrNull(1_500) { callback.first { it != before } } != null
        if (!linked) throw Cancelled()
        val user = withTimeoutOrNull(20_000) {
            client.auth.sessionStatus.first {
                it is SessionStatus.Authenticated && it.session.user?.isAnonymous != true
            }
        }
        if (user == null) throw IllegalStateException("No session")
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** The member closed the sheet or came back from the browser: nothing to report. */
    fun isCancellation(error: Throwable) = error is Cancelled || error is CancellationException

    /**
     * Back to an anonymous account. What is on the device stays on the device,
     * but its collections and own words get new ids: the old ones belong to
     * the account just left, and the next account could not back them up.
     */
    suspend fun signOut() {
        pending?.cancel()
        generation += 1
        leaveSession()
        Analytics.track("account_signed_out")
        Subscriptions.logOut()
        UserStore.renewIdentifiers()
        signInAnonymously()
        scheduleSync()
    }

    /** Leaves the session on the server when it answers, and on this phone in any case. */
    private suspend fun leaveSession() {
        runCatching { client.auth.signOut() }
        runCatching { client.auth.clearSession() }
        signedIn = false
        forgetSync()
        refreshAccount()
    }

    /**
     * Erase the account and everything backed up under it (the database
     * function `delete_account`), erase what is on this device too, then
     * carry on anonymously with nothing.
     */
    suspend fun deleteAccount() = deleteMyData()

    /**
     * Erase everything the member owns, on the server and on this device,
     * with or without a Google account. Throws, and erases nothing
     * here, when the server could not be reached.
     */
    suspend fun deleteMyData() {
        // Nothing started before this point may push or adopt afterwards.
        pending?.cancel()
        generation += 1
        val hadAccount = hasAccount
        // A session too old to use is renewed by itself every ten seconds. When it
        // cannot be, nothing is erased here: the server's copy would stay behind.
        withTimeoutOrNull(12_000) {
            client.auth.sessionStatus.first { it is SessionStatus.Authenticated || it is SessionStatus.NotAuthenticated }
        } ?: throw java.io.IOException("No usable session")
        if (!isSignedOut) {
            client.postgrest.rpc("delete_account")
            leaveSession()
        }
        forgetSync()
        // The server erased what was collected about this install: the events
        // still waiting and the install id go too, and a fresh id takes over.
        Analytics.forget()
        Analytics.track("account_deleted", mapOf("had_account" to hadAccount))
        // Back to an anonymous RevenueCat user, as on iOS (nothing happens if it
        // already is one), which carries the new install id.
        Subscriptions.logOut()
        // With no session, nothing was ever backed up from this install.
        UserStore.wipe()
        signInAnonymously()
    }

    /**
     * Sends a batch of events and the install's description to `log_events`.
     * Works with the publishable key alone, signed in or not.
     */
    suspend fun logEvents(install: JsonObject, events: List<JsonObject>): Boolean = try {
        client.postgrest.rpc("log_events", buildJsonObject {
            put("p_install", install)
            put("p_events", JsonArray(events))
        })
        true
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        false
    }

    /** Fetch the server's copy, join it with the device's, keep the result here, and say whether that worked. */
    private suspend fun mergeRemote(): Boolean {
        val current = generation
        return try {
            val text = client.postgrest.rpc("get_user_state").data
            // The account changed while the request was out: this copy is not the right one.
            if (current != generation) return false
            val remote = UserStore.json.decodeFromString(UserState.serializer(), text)
            val user = userId
            val known = user != null && user == Prefs.string(SAVED_USER_KEY)
            UserStore.merge(remote, if (known) saved(SENT_KEY) else null, if (known) saved(SEEN_KEY) else null)
            // The device now holds all of the server's copy, but for what it removed.
            save(remote, SENT_KEY)
            save(remote, SEEN_KEY)
            Prefs.putString(SAVED_USER_KEY, user)
            mergedGeneration = current
            mergedAt = System.currentTimeMillis()
            current == generation
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            // Offline or refused: the next sync tries again, and nothing is pushed meanwhile.
            false
        }
    }

    private fun saved(key: String): UserState? = Prefs.string(key)?.let {
        runCatching { UserStore.json.decodeFromString(UserState.serializer(), it) }.getOrNull()
    }

    private fun save(state: UserState, key: String) =
        Prefs.putString(key, UserStore.json.encodeToString(UserState.serializer(), state))

    /** Another account from here on: what was agreed with the last one means nothing to it. */
    private fun forgetSync() {
        for (key in listOf(SENT_KEY, SEEN_KEY, SAVED_USER_KEY)) Prefs.putString(key, null)
    }

    /**
     * Everything a sync needs, in order: an account (retried here when the
     * anonymous sign-in failed at launch), the merge with the server's copy
     * if it has not happened lately for this account, then the push. The push
     * replaces the server's copy, so it must never leave without that merge:
     * it would erase what the member did on another device.
     */
    private suspend fun sync() {
        if (!signedIn) signInAnonymously()
        if (!signedIn) return
        val old = kotlin.math.abs(System.currentTimeMillis() - mergedAt) > 300_000
        if ((mergedGeneration != generation || old) && !mergeRemote()) return
        push()
    }

    /** Called after every local change. Waits two seconds so a burst of changes is one request. */
    fun scheduleSync() {
        pending?.cancel()
        pending = scope.launch {
            delay(2_000)
            sync()
        }
    }

    private suspend fun push() {
        val current = generation
        if (!signedIn || mergedGeneration != current) return
        val snapshot = UserStore.snapshot()
        try {
            client.postgrest.rpc("sync_user_state", buildJsonObject {
                put("state", UserStore.json.encodeToJsonElement(UserState.serializer(), snapshot))
            })
            if (current == generation) save(snapshot, SENT_KEY)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            // Kept locally; the next change retries.
        }
    }
}
