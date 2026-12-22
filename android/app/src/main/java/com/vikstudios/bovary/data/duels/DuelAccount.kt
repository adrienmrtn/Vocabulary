package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.Settings
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The member's Supabase account as the duels see it: the silent anonymous one
 * Bovary signs in with at launch, or the Google account it became
 * (`AuthService` on iOS).
 */
object DuelAccount {
    val userId: String? get() = Backend.userId

    val isSignedIn: Boolean get() = userId != null

    /** Waits for the session, eight seconds at most, so a page never spins on. True when there is one. */
    suspend fun ensureSignedIn(): Boolean {
        if (!isSignedIn) withTimeoutOrNull(8_000) { Backend.ensureSignedIn() }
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
