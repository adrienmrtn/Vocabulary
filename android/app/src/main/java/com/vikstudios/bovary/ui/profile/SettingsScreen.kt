package com.vikstudios.bovary.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.BuildConfig
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.ConfirmDialog
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.launch

// Settings

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    var name by remember { mutableStateOf(UserStore.state.displayName) }
    // The name can change under the field: erasing the data empties it.
    LaunchedEffect(UserStore.state.displayName) { name = UserStore.state.displayName }
    DisposableEffect(Unit) {
        onDispose { if (name != UserStore.state.displayName) UserStore.setName(name) }
    }
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    SimpleScreen("Settings") {
        Group("You") {
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                if (name.isEmpty()) Text(tr("Your name"), style = sans(16), color = Palette.muted)
                BasicTextField(name, { name = it }, singleLine = true, textStyle = sans(16).copy(color = Palette.ink),
                    cursorBrush = SolidColor(Palette.brandBlue),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { UserStore.setName(name) }),
                    modifier = Modifier.fillMaxWidth())
            }
        }
        Group("App") {
            Row_("Language", Translations.language.displayName) { Nav.push(Screen.Language) }
            Line()
            Row_("Reminders") { Nav.push(Screen.Reminders) }
            Line()
            Row_("Voices") { Nav.push(Screen.Voices) }
            Line()
            Row_("Themes") { Nav.push(Screen.Themes) }
        }
        SubscriptionGroup()
        AccountGroup()
        Group(null) {
            Row_("Support", chevron = false) { open(Links.SUPPORT) }
            Line()
            Row_("Terms & Conditions", chevron = false) { open(Links.TERMS) }
            Line()
            Row_("Privacy Policy", chevron = false) { open(Links.PRIVACY) }
        }
        // A tool for testing: it is not in the Play Store build.
        if (BuildConfig.DEBUG) {
            Group(null) {
                Row_("Replay the onboarding", chevron = false) {
                    Haptics.tap()
                    Analytics.track("onboarding_replayed")
                    Nav.reset()
                    com.vikstudios.bovary.ui.onboarding.OnboardingSession.reset()
                    Settings.hasOnboarded.value = false
                }
            }
        }
        Text(tr("Bovary %@", BuildConfig.VERSION_NAME), style = sans(13), color = Palette.muted,
            modifier = Modifier.padding(start = 16.dp))
    }
}

/**
 * Manage or cancel the subscription in Google Play's own page. "Restore" asks
 * Google Play again for a subscription bought with this Google Account: Play
 * keeps purchases with the account, so this is rarely needed, but it is
 * harmless and helps after signing out or on a new device.
 */
@Composable
private fun SubscriptionGroup() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Group("Subscription") {
        Row_("Manage subscription", chevron = false) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscriptions.manageUrl(context.packageName))))
            }
        }
        Line()
        Row_("Restore", chevron = false, enabled = !busy, busy = busy) {
            Haptics.tap()
            busy = true
            Analytics.track("restore_started", mapOf("source" to "settings"))
            scope.launch {
                val found = Subscriptions.restore()
                Analytics.track("restore_finished", mapOf("source" to "settings", "found" to found))
                result = if (found) "Your subscription is restored." else "No active subscription was found for this Google Account."
                busy = false
                if (found) Haptics.success() else Haptics.error()
            }
        }
    }
    result?.let { InfoDialog(it) { result = null } }
}

/** Sign in with Google, or sign out and delete the account. Erasing one's data is offered to everyone. */
@Composable
private fun AccountGroup() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingErase by remember { mutableStateOf(false) }

    // `message` is the key of the text shown if the action fails.
    fun run(message: String = "Something went wrong. Please try again.", action: suspend () -> Unit) {
        Haptics.tap()
        busy = true
        scope.launch {
            try {
                action()
            } catch (error: Exception) {
                if (!Backend.isCancellation(error)) failure = message
            }
            busy = false
        }
    }

    Group("Account", footer = if (Backend.hasAccount) null else "Sign in to find your progress on all your devices.") {
        if (Backend.hasAccount) {
            Text(Backend.accountEmail?.let { tr("Signed in as %@", it) } ?: tr("Your progress is backed up."), style = sans(16),
                color = Palette.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp))
            Line()
            Row_("Sign out", chevron = false, color = Palette.brandBlue, enabled = !busy) { run { Backend.signOut() } }
            Line()
            Row_("Delete account", chevron = false, color = Palette.bad, enabled = !busy) { confirmingDelete = true }
        } else {
            val activity = context.findActivity()
            Row_("Continue with Google", chevron = false, color = Palette.brandBlue, enabled = !busy && activity != null) {
                run("Sign-in failed. Please try again.") { Backend.signIn(activity!!, Backend.Provider.GOOGLE) }
            }
        }
        Line()
        Row_("Delete my data", chevron = false, color = Palette.bad, enabled = !busy) { confirmingErase = true }
    }
    failure?.let { InfoDialog(it) { failure = null } }
    if (confirmingErase) {
        ConfirmDialog("Delete my data", "Delete",
            "This erases your words, history and progress, on this device and on our servers. It cannot be undone.",
            onDismiss = { confirmingErase = false }) {
            confirmingErase = false
            run { Backend.deleteMyData() }
        }
    }
    if (confirmingDelete) {
        ConfirmDialog("Delete account", "Delete", "This erases your backed-up progress and cannot be undone.",
            onDismiss = { confirmingDelete = false }) {
            confirmingDelete = false
            run { Backend.deleteAccount() }
        }
    }
}
