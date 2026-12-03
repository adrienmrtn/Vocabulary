package com.vikstudios.bovary.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.BuildConfig
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.ReminderSettings
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProfileView() {
    val tiles = listOf(
        Triple("Reminders", "tile_reminders", Screen.Reminders),
        Triple("Voices", "tile_voices", Screen.Voices),
        Triple("Themes", "tile_themes", Screen.Themes),
    )
    val shortcuts = listOf(
        Triple("Favorites", "topic_emotions", Screen.Favorites),
        Triple("Your words", "topic_literature", Screen.OwnWords),
        Triple("Collections", "tile_topics", Screen.Collections),
        Triple("History", "history", Screen.History),
    )
    TabColumn {
        ScreenHeader("Profile") {
            val label = tr("Settings")
            Box(Modifier.size(48.dp).semantics { contentDescription = label }.clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape).pressable { Nav.push(Screen.Settings) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Settings, null, tint = Palette.ink, modifier = Modifier.size(22.dp))
            }
        }
        SectionTitle("Customize the app", Modifier.rise(0.04))
        Column(Modifier.rise(0.08), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // A tile alone on its row takes the whole row, rather than leaving a hole.
                    pair.forEach { (title, image, screen) ->
                        Column(Modifier.weight(1f).card().pressable { Nav.push(screen) }) {
                            FillImage(image, Modifier.fillMaxWidth().height(124.dp))
                            Text(tr(title), style = serif(18), color = Palette.ink, maxLines = 2,
                                minLines = if (pair.size == 1) 1 else 2,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
        SectionTitle("Your Vocabulary", Modifier.rise(0.12))
        Column(Modifier.rise(0.16), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shortcuts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (title, image, screen) ->
                        Row(Modifier.weight(1f).height(64.dp).card().pressable { Nav.push(screen) }
                            .padding(start = 8.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FillImage(image, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                            Text(tr(title), style = sans(16, FontWeight.Medium), color = Palette.ink, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/** The frame of a simple settings screen: a scrolling column on cream. */
@Composable
private fun SimpleScreen(title: String, content: @Composable ColumnScope.() -> Unit) {
    ScreenFrame(title) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}

@Composable
fun VoiceScreen() = SimpleScreen("Voices") { VoiceList() }

/** The languages, as the picker of Settings lists them. Choosing one switches the app at once. */
@Composable
fun LanguageScreen() {
    val current = Translations.language
    val list = rememberLazyListState(maxOf(AppLanguage.entries.indexOf(current) - 3, 0))
    ScreenFrame("Language") {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(AppLanguage.entries) { _, language ->
                val on = language == current
                ChoicePill(language.displayName, Modifier.semantics { selected = on }.pressable {
                    Haptics.select()
                    if (!on) LanguageStore.choose(language)
                }, emoji = language.flag, fill = if (on) Palette.blueTint else Color.White,
                    stroke = if (on) Palette.brandBlue else Palette.line, strokeWidth = if (on) 2.dp else 1.5.dp) {
                    ChoiceMark(on)
                }
            }
        }
    }
}

// Reminders

/**
 * How many words a day, and between which hours. The changes apply at once.
 * When notifications are off, a card above says so: on Android 13 and later
 * the system is asked once; after a refusal, or on older versions, only the
 * app's notification settings can turn them back on.
 */
@Composable
fun RemindersScreen() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Notifications.allowed(context)) }
    var canAsk by remember { mutableStateOf(Notifications.canAsk(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notifications.markAsked()
        Analytics.track("notification_permission", mapOf(
            "granted" to granted,
            "source" to "reminders",
            "per_day" to Settings.remindersPerDay.value,
            "start" to Settings.reminderStart.value,
            "end" to Settings.reminderEnd.value,
        ))
        if (granted) Haptics.success()
        allowed = Notifications.allowed(context)
        canAsk = Notifications.canAsk(context)
        Notifications.scheduleWords(context)
    }
    // Back from the system settings: notifications may have been turned on or off there.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = Notifications.allowed(context)
        canAsk = Notifications.canAsk(context)
    }

    SimpleScreen("Reminders") {
        if (!allowed) {
            Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(tr("Notifications are off. To get your words through the day, turn them on for Bovary."),
                    style = sans(16), color = Palette.ink)
                PrimaryButton(if (canAsk) "Turn on notifications" else "Open notification settings") {
                    if (canAsk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        Notifications.openSettings(context)
                    }
                }
            }
        }
        ReminderSettings()
    }
}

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

/** A group of rows on one card, with its small title above, as a Form section. */
@Composable
private fun Group(title: String?, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title != null) {
            Text(tr(title), style = sans(14, FontWeight.SemiBold), color = Palette.brandBlue,
                modifier = Modifier.padding(start = 16.dp).semantics { heading() })
        }
        Column(Modifier.fillMaxWidth().card(16.dp), content = content)
        if (footer != null) Text(tr(footer), style = sans(13), color = Palette.muted, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun Line() = Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Palette.line))

@Suppress("FunctionName")
@Composable
private fun Row_(title: String, value: String? = null, chevron: Boolean = true, color: Color = Palette.ink,
                 enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr(title), style = sans(16), color = if (enabled) color else color.copy(alpha = 0.4f), modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = sans(16), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp))
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Palette.brandBlue, strokeWidth = 2.dp)
        if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun InfoDialog(message: String, body: String? = null, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = Palette.cream,
        title = { Text(tr(message), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = body?.let { { Text(tr(it), style = sans(15), color = Palette.ink) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("OK"), color = Palette.brandBlue) } })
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
