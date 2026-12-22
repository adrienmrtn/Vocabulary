package com.vikstudios.bovary.ui.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.onboarding.ReminderSettings
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.launch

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
