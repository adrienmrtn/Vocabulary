package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.Settings
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The member's Supabase account as the duels see it: the silent anonymous one
 * Bovary signs in with at launch, or the Google account it became
 * (`AuthService` on iOS).
 */
object DuelAccount {
    val userId: String? get() = Backend.userId

    val isSignedIn: Boolean get() = userId != null

    /** The account of the moment, for a page to follow. */
    val changes: Flow<String?> get() = Backend.client.auth.sessionStatus.map { userId }.distinctUntilChanged()

    /** The sign-in of the launch is still on its way. */
    var isBootstrapping by mutableStateOf(true)
        private set

    /** Whose trophies, handle and friends are kept on the device. */
    private var shown: String? = userId

    /** Forgets what belongs to the account before, once it is another one's turn. */
    fun noteAccount() {
        // No usable session is not another account: without a network, everything stays.
        val current = userId ?: return if (Backend.isSignedOut) clear() else Unit
        if (shown != null && shown != current) clear()
        shown = current
    }

    private fun clear() {
        shown = null
        DuelService.clearLocalState()
        SocialService.clearLocalState()
    }

    /** Waits for the session, eight seconds at most, so a page never spins on. True when there is one. */
    suspend fun ensureSignedIn(): Boolean {
        try {
            if (!isSignedIn) withTimeoutOrNull(8_000) { Backend.ensureSignedIn() }
        } finally {
            isBootstrapping = false
        }
        return isSignedIn
    }
}

/** The avatars: Bovary's characters on Bovary's grounds, "c<character>-b<background>". */
object Avatars {
    data class Parts(val character: Int, val background: Int)

    private val shape = Regex("^c(\\d+)-b(\\d+)$")

    fun parts(id: String?): Parts? {
        val (character, background) = shape.find(id ?: return null)?.destructured ?: return null
        val parts = Parts(character.toIntOrNull() ?: return null, background.toIntOrNull() ?: return null)
        return parts.takeIf { it.character in IconOptions.characters.indices && it.background in IconOptions.backgrounds.indices }
    }

    /** Every avatar there is, for the shuffle while an opponent is searched. */
    val all: List<String>
        get() = IconOptions.characters.indices.flatMap { c -> IconOptions.backgrounds.indices.map { b -> "c$c-b$b" } }

    /** The member's own avatar: the icon they chose in the app. */
    val mine: String
        get() = "c${Settings.iconCharacter.value}-b${Settings.iconBackground.value}".takeIf { parts(it) != null } ?: "c0-b0"
}
