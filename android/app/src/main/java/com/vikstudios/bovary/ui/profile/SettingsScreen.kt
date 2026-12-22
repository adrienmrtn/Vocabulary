package com.vikstudios.bovary.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpCenter
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.IconTile
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.OnboardingSession
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.launch

/** Opens a link, or the page of another app; a phone with nothing to open it stays where it is. */
internal fun Context.open(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
fun SettingsScreen() {
    LaunchedEffect(Unit) { Haptics.page() }
    SimpleScreen("Settings", 24.dp) {
        NameCard(Modifier.rise(0.02))
        // The language, and the app's look (the same page as in Profile).
        Group("App", Modifier.rise(0.06)) {
            SettingsRow(Icons.Filled.Language, "Language", RowEnd.PAGE, trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitImage(Translations.language.flagImage, Modifier.size(20.dp))
                    Text(Translations.language.displayName, style = sans(15), color = Palette.muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp))
                }
            }) { Nav.push(Screen.Language) }
            Line()
            SettingsRow(Icons.Filled.Brush, "Customize the app", RowEnd.PAGE) { Nav.push(Screen.Customize) }
        }
        SubscriptionGroup(Modifier.rise(0.1))
        AccountGroup(Modifier.rise(0.14))
        Group("Help", Modifier.rise(0.18)) {
            LinkLine(Icons.AutoMirrored.Filled.HelpCenter, "Support", Links.SUPPORT)
            Line()
            LinkLine(Icons.Filled.Lightbulb, "Suggest a feature", Links.SUGGEST)
            Line()
            SettingsRow(Icons.Filled.Star, "Rate Bovary", RowEnd.PAGE) { Nav.push(Screen.Rate) }
            Line()
            LinkLine(Icons.Filled.Description, "Terms & Conditions", Links.TERMS)
            Line()
            LinkLine(Icons.Filled.PrivacyTip, "Privacy Policy", Links.PRIVACY)
        }
        Group("Community", Modifier.rise(0.2)) { LinkLine(Icons.Filled.Campaign, "Become an ambassador", Links.AMBASSADOR) }
        // The studio's other apps, each with what it teaches.
        Group("Our other apps", Modifier.rise(0.22)) {
            LinkLine(Icons.Filled.Public, "Sophia – General knowledge", Links.SOPHIA)
            Line()
            LinkLine(Icons.Filled.ColorLens, "Artura – Learn art", Links.ARTURA)
        }
        // A tool for testing: it is not in the Play Store build.
        if (BuildConfig.DEBUG) {
            Group(null) {
                SettingsRow(Icons.Filled.Replay, "Replay the onboarding") {
                    Haptics.tap()
                    Analytics.track("onboarding_replayed")
                    Nav.reset()
                    OnboardingSession.reset()
                    Settings.hasOnboarded.value = false
                }
            }
        }
        Text(tr("Bovary %@", BuildConfig.VERSION_NAME), style = sans(13), color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

/** A row that leaves the app for a page of the web, a mail or a store. */
@Composable
private fun LinkLine(icon: ImageVector, title: String, url: String) {
    val context = LocalContext.current
    SettingsRow(icon, title, RowEnd.LINK) {
        Analytics.track("settings_link_opened", mapOf("link" to title))
        context.open(url)
    }
}

/** The member's icon and the name the app calls them by. A tap anywhere writes in it. */
@Composable
private fun NameCard(modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(UserStore.state.displayName) }
    // The name can change under the field: erasing the data empties it.
    LaunchedEffect(UserStore.state.displayName) { name = UserStore.state.displayName }
    DisposableEffect(Unit) {
        onDispose { if (name != UserStore.state.displayName) UserStore.setName(name) }
    }
    val label = tr("Your name")
    Row(modifier.fillMaxWidth().card(22.dp).pressable(ripple = false) { focus.requestFocus() }.padding(16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        IconTile(Settings.iconCharacter.value, Settings.iconBackground.value, Modifier.size(56.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(label, style = sans(12, FontWeight.Medium), color = Palette.muted, modifier = Modifier.clearAndSetSemantics {})
            BasicTextField(name, { name = it }, singleLine = true, textStyle = serif(24).copy(color = Palette.ink),
                cursorBrush = SolidColor(Palette.brandBlue),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    UserStore.setName(name)
                    manager.clearFocus()
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { editing = it.isFocused }
                    .semantics { contentDescription = label }) { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text(label, style = serif(24), color = Palette.muted.copy(alpha = 0.6f), maxLines = 1)
                    field()
                }
            }
        }
        if (!editing) {
            Box(Modifier.size(36.dp).background(Palette.blueTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Edit, null, tint = Palette.brandBlue, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/**
 * Manage or cancel the subscription in Google Play's own page. "Restore" asks
 * Google Play again for a subscription bought with this Google Account: Play
 * keeps purchases with the account, so this is rarely needed, but it is
 * harmless and helps after signing out or on a new device.
 */
@Composable
private fun SubscriptionGroup(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Group("Subscription", modifier) {
        SettingsRow(Icons.Filled.CreditCard, "Manage subscription", RowEnd.LINK) {
            context.open(Subscriptions.manageUrl(context.packageName))
        }
        Line()
        SettingsRow(Icons.Filled.Refresh, "Restore", enabled = !busy, busy = busy) {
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

/** Sign in with Google, or sign out and delete the account, on its own page. Erasing one's data is offered to everyone. */
@Composable
private fun AccountGroup(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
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

    Group("Account", modifier, footer = if (Backend.hasAccount) null else "Sign in to find your progress on all your devices.") {
        if (Backend.hasAccount) {
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                RowSymbol(Icons.Filled.Verified)
                Text(Backend.accountEmail?.let { tr("Signed in as %@", it) } ?: tr("Your progress is backed up."), style = sans(15),
                    color = Palette.muted, modifier = Modifier.weight(1f))
            }
            Line()
            SettingsRow(Icons.AutoMirrored.Filled.Logout, "Sign out", enabled = !busy) { run { Backend.signOut() } }
            Line()
            SettingsRow(Icons.Filled.PersonRemove, "Delete account", RowEnd.PAGE, destructive = true, enabled = !busy) {
                Nav.push(Screen.DeleteAccount)
            }
        } else {
            val activity = context.findActivity()
            SettingsRow(Icons.AutoMirrored.Filled.Login, "Continue with Google", RowEnd.PAGE, enabled = !busy && activity != null) {
                run("Sign-in failed. Please try again.") { Backend.signIn(activity!!, Backend.Provider.GOOGLE) }
            }
        }
        Line()
        SettingsRow(Icons.Filled.Delete, "Delete my data", destructive = true, enabled = !busy, busy = busy) {
            Haptics.tap()
            confirmingErase = true
        }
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
}
