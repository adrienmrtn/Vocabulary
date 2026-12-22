package com.vikstudios.bovary.ui.duels

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.vikstudios.bovary.ui.onboarding.findActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.IdentityHashMap

/** The clock of the duels, in milliseconds: it runs while the app is away, and never jumps. */
fun duelNow(): Long = SystemClock.elapsedRealtime()

/**
 * A duel on screen, from its start to its close. It lives outside the
 * composition: a rotation or a window resized rebuilds the screen, not the game.
 */
abstract class DuelSession {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The screen is on; called again when it is rebuilt. */
    abstract fun onShown()

    /** The screen is closed for good. */
    open fun close() = scope.cancel()
}

private val sessions = IdentityHashMap<Any, DuelSession>()

/** The session of this screen, kept while the activity is only recreated. `key` is compared by identity. */
@Composable
fun <T : DuelSession> rememberDuelSession(key: Any, create: () -> T): T {
    val activity = LocalContext.current.findActivity()
    @Suppress("UNCHECKED_CAST")
    val session = remember(key) { sessions.getOrPut(key, create) as T }
    DisposableEffect(session) {
        session.onShown()
        onDispose {
            if (activity?.isChangingConfigurations != true) {
                sessions.remove(key)
                session.close()
            }
        }
    }
    return session
}
