package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.launch

// Account

/** Offers to keep progress under an account, and always lets the member go on without one. */
@Composable
internal fun AccountPage(next: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun signIn(provider: Backend.Provider) {
        Haptics.tap()
        if (busy) return
        val activity = context.findActivity() ?: return
        busy = true
        scope.launch {
            try {
                Backend.signIn(activity, provider)
                busy = false
                next()
            } catch (error: Exception) {
                busy = false
                failed = !Backend.isCancellation(error)
            }
        }
    }
    val alpha by animateFloatAsState(if (busy) 0.6f else 1f, tween(200), label = "busy")
    Column(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }
        .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally) {
        // Takes all the room above the buttons, so the text is never cut short: Bovary,
        // and under her a bubble with the title and a quieter line, in the middle of that room.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Mascot(150.dp, "cheer")
                Bubble(Modifier.rise(0.1)) {
                    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Save your progress"), style = slab(25), color = Palette.ink, textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() })
                        Text(tr("Your words, streak and favorites, safe on all your devices."), style = sans(16),
                            color = Palette.muted, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // The choices share one width, one height and one text size.
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProviderButton("Continue with Google", dark = false, enabled = !busy, modifier = Modifier.rise(0.2),
                onClick = { signIn(Backend.Provider.GOOGLE) }) {
                Image(painterResource(R.drawable.google_g), null, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.rise(0.34).fillMaxWidth().height(44.dp).clip(CircleShape).pressable(enabled = !busy) {
                Analytics.track("account_skipped", mapOf("screen" to "onboarding"))
                next()
            }, contentAlignment = Alignment.Center) {
                Text(tr("Continue without an account"), style = sans(15, FontWeight.SemiBold), color = Palette.muted)
            }
        }
    }
    if (failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            containerColor = Palette.cream,
            title = { Text(tr("Sign-in failed. Please try again."), style = sans(18, FontWeight.SemiBold)) },
            text = { Text(tr("Your progress is still saved on this device."), style = sans(15)) },
            confirmButton = {
                TextButton(onClick = { failed = false; next() }) {
                    Text(tr("Continue without an account"), color = Palette.brandBlue)
                }
            },
            dismissButton = { TextButton(onClick = { failed = false }) { Text(tr("Cancel"), color = Palette.muted) } },
        )
    }
}

/**
 * Log in from the first page, with Google. Once signed in, the account's copy
 * is merged on this device; `done` says whether it had been onboarded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoginSheet(onDismiss: () -> Unit, done: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Opened full height: there is no half-way stop.
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun signIn() {
        Haptics.tap()
        if (busy) return
        val activity = context.findActivity() ?: return
        busy = true
        scope.launch {
            try {
                Backend.signIn(activity, Backend.Provider.GOOGLE)
                busy = false
                sheet.hide()
                done(UserStore.state.onboarding.isNotEmpty())
            } catch (error: Exception) {
                busy = false
                failed = !Backend.isCancellation(error)
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = sheet, containerColor = Color.White) {
        Box(contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxWidth().graphicsLayer { alpha = if (busy) 0.6f else 1f }
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Welcome back"), style = slab(27), color = Palette.ink, modifier = Modifier.padding(top = 10.dp)
                    .semantics { heading() })
                Text(tr("Sign in to find your progress on all your devices."), style = sans(16), color = Palette.muted,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(28.dp))
                ProviderButton("Continue with Google", dark = false, enabled = !busy, onClick = { signIn() }) {
                    Image(painterResource(R.drawable.google_g), null, modifier = Modifier.size(20.dp))
                }
            }
            if (busy) CircularProgressIndicator(color = Palette.brandBlue)
        }
    }
    if (failed) {
        AlertDialog(
            onDismissRequest = { failed = false },
            containerColor = Palette.cream,
            title = { Text(tr("Sign-in failed. Please try again."), style = sans(18, FontWeight.SemiBold)) },
            confirmButton = { TextButton(onClick = { failed = false }) { Text(tr("OK"), color = Palette.brandBlue) } },
        )
    }
}

/** A sign-in button: the same width, height and text size for every provider, each logo in a slot of the same width. */
@Composable
fun ProviderButton(
    title: String,
    dark: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    logo: @Composable () -> Unit,
) {
    // A pill on a darker lip, three points lower, as the main button.
    Row(
        modifier.fillMaxWidth().height(59.dp).background(if (dark) Color.Black else Palette.lip, CircleShape)
            .padding(bottom = 3.dp).clip(CircleShape).background(if (dark) Palette.ink else Palette.mist)
            .pressable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        Box(Modifier.size(24.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { logo() }
        FitText(tr(title), sans(17, FontWeight.SemiBold), if (dark) Color.White else Palette.ink, smallest = 0.8f)
    }
}
