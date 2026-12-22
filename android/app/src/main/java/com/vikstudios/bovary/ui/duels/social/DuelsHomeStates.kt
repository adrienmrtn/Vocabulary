package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.duels.DuelAccount
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelWaitingDots
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.onboarding.kit.MascotDisc
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.launch

/** While the server answers: Emma, and nothing that looks broken. */
@Composable
internal fun DuelsLoading() = Centered {
    MascotDisc("wave", 170.dp)
    DuelWaitingDots()
}

/** The page could not be read and nothing is kept to show. */
@Composable
internal fun DuelsFailed(onRetry: () -> Unit) = Centered {
    MascotDisc("think", 170.dp)
    Text(duelText("duel.load.failed"), style = sans(17, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
    DuelService.homeError?.let {
        SelectionContainer { Text(it, style = sans(12), color = DS.inkTertiary, textAlign = TextAlign.Center, maxLines = 3) }
    }
    DSSecondaryButton(duelText("duel.match.retry"), Modifier.widthIn(max = 220.dp), onClick = onRetry)
}

/**
 * No account on the server: the silent anonymous one could not be made. Duels
 * keep trophies and opponents there, so they need one: Google, right here.
 */
@Composable
internal fun DuelsSignIn() {
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current.findActivity()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    // Once signed in, the page refreshes by itself.
    fun start(attempt: suspend () -> Boolean) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            failed = !attempt()
            busy = false
        }
    }

    Box {
        Centered {
            MascotDisc("wave", 180.dp)
            Text(duelText("duel.signin.title"), style = slab(20), color = DS.ink, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            Text(duelText("duel.signin.body"), style = sans(17), color = DS.inkSecondary, textAlign = TextAlign.Center)
            DSPrimaryButton(tr("Continue with Google"), Modifier.padding(top = 6.dp), enabled = !busy && activity != null) {
                start {
                    try {
                        Backend.signIn(checkNotNull(activity))
                        true
                    } catch (error: Exception) {
                        Backend.isCancellation(error)
                    }
                }
            }
            if (failed) {
                Text(tr("Sign-in failed. Please try again."), style = sans(13), color = DS.inkTertiary, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            // The silent sign-in once more.
            TextButton({ start { DuelAccount.ensureSignedIn() } }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                Text(duelText("duel.match.retry"), style = sans(13, FontWeight.SemiBold), color = DS.inkSecondary)
            }
        }
        if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = DS.accent)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(32.dp), Arrangement.spacedBy(14.dp),
            Alignment.CenterHorizontally) { content() }
    }
}
