package com.vikstudios.bovary.data.duels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.URI

/** The links that lead to a friend: bovary-app.com/friend/<handle>, bovary://duel/<handle>… */
object DuelLinks {
    const val WEB_HOST = "bovary-app.com"
    private const val SCHEME = "bovary"
    private val kinds = setOf("friend", "add-friend", "duel")
    private val shape = Regex("^[a-z][a-z0-9]{2,19}$")

    fun friendUrl(handle: String): String? = validHandle(handle)?.let { "https://$WEB_HOST/friend/$it" }

    /** The handle a friend or duel link carries, or null. */
    fun friendHandle(link: String): String? {
        val uri = runCatching { URI(link.trim()) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val parts = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        return when (uri.scheme?.lowercase()) {
            SCHEME -> if (host in kinds) parts.firstOrNull()?.let(::validHandle) else null
            "https", "http" -> if ((host == WEB_HOST || host == "www.$WEB_HOST") && parts.size >= 2 && parts[0].lowercase() in kinds) {
                validHandle(parts[1])
            } else null
            else -> null
        }
    }

    /** A handle as the server shapes it: a letter, then 2 to 19 letters or digits. */
    fun validHandle(raw: String): String? = raw.trim().replace("@", "").lowercase().takeIf { shape.matches(it) }
}

/** A friend link opened from outside the app, waiting for the Duels tab to show it. */
object DuelLinkInbox {
    /** The handle asked for. */
    var pending by mutableStateOf<String?>(null)

    /** Takes the link if it is a friend or duel link; false otherwise. */
    fun take(link: String?): Boolean {
        pending = link?.let { DuelLinks.friendHandle(it) } ?: return false
        return true
    }
}
