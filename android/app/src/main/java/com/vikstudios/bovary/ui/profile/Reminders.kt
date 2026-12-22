package com.vikstudios.bovary.ui.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.onboarding.ReminderSettings
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How many words a day, and between which hours: each change applies at once.
 * The button asks for the permission when the system can still be asked and
 * shows a tick once the words are planned; after a refusal only the app's
 * notification settings can turn them back on, and it opens them.
 */
@Composable
fun RemindersScreen() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Notifications.allowed(context)) }
    var canAsk by remember { mutableStateOf(Notifications.canAsk(context)) }
    var saves by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    val denied = !allowed && !canAsk

    fun answered(granted: Boolean) {
        Analytics.track("notification_permission", mapOf(
            "granted" to granted,
            "source" to "reminders",
            "per_day" to Settings.remindersPerDay.value,
            "start" to Settings.reminderStart.value,
            "end" to Settings.reminderEnd.value,
        ))
        allowed = Notifications.allowed(context)
        canAsk = Notifications.canAsk(context)
        Notifications.wantWords(true)
        Notifications.scheduleWords(context)
        if (granted) {
            Haptics.success()
            saves++
        } else {
            Haptics.error()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notifications.markAsked()
        answered(granted)
    }
    LaunchedEffect(Unit) { Haptics.page() }
    LaunchedEffect(saves) {
        if (saves == 0) return@LaunchedEffect
        saved = true
        delay(1_600)
        saved = false
    }
    // Back from the system settings: notifications may have been turned on or off there.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = Notifications.allowed(context)
        canAsk = Notifications.canAsk(context)
    }

    SimpleScreen("Notifications") {
        ReminderSettings()
        if (denied) {
            Text(tr("Allow notifications to get daily words"), style = sans(15), color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
        }
        SaveButton(if (denied) "Open Settings" else "Allow and Save", saved) {
            Haptics.tap()
            when {
                denied -> Notifications.openSettings(context)
                canAsk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> answered(granted = true)
            }
        }
    }
}

/** The blue button of the page: its text, or a tick for a moment once saved. */
@Composable
private fun SaveButton(title: String, saved: Boolean, onClick: () -> Unit) {
    val label = tr(if (saved) "Saved" else title)
    Box(Modifier.fillMaxWidth().clip(CircleShape).background(Palette.brandBlue)
        .semantics { role = Role.Button; contentDescription = label; liveRegion = LiveRegionMode.Polite }
        .pressable(enabled = !saved, onClick = onClick).heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(saved, transitionSpec = { (scaleIn(initialScale = 0.4f) + fadeIn()) togetherWith fadeOut() }, label = "saved") { done ->
            if (done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(28.dp))
            else Text(tr(title), style = sans(18, FontWeight.SemiBold), color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.clearAndSetSemantics {}.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}
