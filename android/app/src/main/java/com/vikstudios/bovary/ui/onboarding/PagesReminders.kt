package com.vikstudios.bovary.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Words through the day

/**
 * Where the daily words are planned: one notification at a time drops onto a
 * teal panel, and under it how many words and when. The button shows the
 * system's request (Android 13 and later); "Don't enable" goes on without it. The
 * system is asked once: after a refusal the page only moves on, and Reminders
 * explains how to turn notifications on.
 */
@Composable
internal fun NotificationsPage(next: () -> Unit) {
    val context = LocalContext.current
    // Read once: the answer to the system's request moves the page on.
    val allowed = remember { Notifications.allowed(context) }
    val canAsk = remember { Notifications.canAsk(context) }
    fun log(granted: Boolean, asked: Boolean, skipped: Boolean = false) {
        Analytics.track("notification_permission", mapOf(
            "granted" to granted,
            "asked" to asked,
            "skipped" to skipped,
            "source" to "onboarding",
            "per_day" to Settings.remindersPerDay.value,
            "start" to Settings.reminderStart.value,
            "end" to Settings.reminderEnd.value,
        ))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notifications.markAsked()
        log(granted, asked = true)
        Notifications.wantWords(true)
        Notifications.scheduleWords(context)
        next()
    }
    val asking = !allowed && canAsk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    OnboardingPage(
        cta = if (asking) "Allow and Save" else "Continue",
        next = {
            when {
                allowed -> {
                    log(true, asked = false)
                    Notifications.wantWords(true)
                    Notifications.scheduleWords(context)
                    next()
                }
                asking -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> {
                    log(false, asked = false)
                    next()
                }
            }
        },
        title = tr("Get words throughout the day"),
        subtitle = tr("Only words, never ads."),
        footnote = tr("You can change this anytime."),
        secondary = if (asking) "Don't enable" else null,
        onSecondary = {
            log(false, asked = false, skipped = true)
            Analytics.track("onboarding_notifications_declined")
            next()
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            NotificationBanner()
            ReminderSettings(Modifier.rise(0.2))
        }
    }
}

/** One notification at a time, on a teal panel with words written behind it. */
@Composable
private fun NotificationBanner() {
    val words = remember { Catalog.showcase }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // In silence: there are controls to set on this page.
        while (true) {
            delay(1700)
            step++
        }
    }
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().clip(shape).background(Palette.brandBlue).clearAndSetSemantics {}) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            listOf(Triple("lucid", Offset(-6f, -4f), -10f), Triple("serene", Offset(230f, 6f), 8f),
                Triple("novel", Offset(150f, 104f), -6f), Triple("brisk", Offset(-10f, 102f), 6f)).forEach { (text, spot, turn) ->
                Text(text, style = hand(34), color = Color.White.copy(alpha = 0.12f), softWrap = false,
                    modifier = Modifier.offset(spot.x.dp, spot.y.dp).graphicsLayer { rotationZ = turn })
            }
        }
        AnimatedContent(step, transitionSpec = {
            (slideInVertically(spring(dampingRatio = 0.78f, stiffness = 300f)) { -it } + fadeIn(tween(250)))
                .togetherWith(fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.96f))
        }, label = "banner", modifier = Modifier.fillMaxWidth().height(96.dp + 34.dp)
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp)) { shown ->
            val word = words.getOrNull(shown % maxOf(words.size, 1)) ?: Catalog.featured
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.92f))
                .padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)).background(Palette.brandBlue),
                    contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.mascot_zen), null, contentScale = ContentScale.Fit,
                        modifier = Modifier.size(32.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row {
                        Text("Bovary", style = sans(13, FontWeight.Bold), color = Palette.ink)
                        Spacer(Modifier.weight(1f))
                        Text(tr("now"), style = sans(13), color = Palette.muted)
                    }
                    Text(word.text, style = sans(15, FontWeight.Bold), color = Palette.ink, maxLines = 1)
                    Text(word.meaning, style = sans(14), color = Color(0xFF3E4549), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** How many, from when, until when: three lines on one card. Shared with the reminders screen of Profile. */
@Composable
fun ReminderSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<String?>(null) }
    fun changed() = Notifications.scheduleWords(context)
    Column(modifier.fillMaxWidth().card(22.dp)) {
        Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("How many"), style = sans(16, FontWeight.Medium), color = Palette.ink, modifier = Modifier.weight(1f))
            StepButton(Icons.Filled.Remove, "Fewer") {
                Settings.remindersPerDay.value = maxOf(1, Settings.remindersPerDay.value - 1)
                changed()
            }
            Text("${Settings.remindersPerDay.value}", style = serif(22), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 36.dp))
            StepButton(Icons.Filled.Add, "More") {
                Settings.remindersPerDay.value = minOf(30, Settings.remindersPerDay.value + 1)
                changed()
            }
        }
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Palette.line))
        TimeRow("Start at", Settings.reminderStart.value) { editing = "start" }
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Palette.line))
        TimeRow("End at", Settings.reminderEnd.value) { editing = "end" }
    }
    editing?.let { which ->
        val setting = if (which == "start") Settings.reminderStart else Settings.reminderEnd
        TimeDialog(setting.value, onDismiss = { editing = null }) { minutes ->
            setting.value = minutes
            editing = null
            changed()
        }
    }
}

@Composable
private fun TimeRow(label: String, minutes: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(58.dp).pressable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(tr(label), style = sans(16, FontWeight.Medium), color = Palette.ink, modifier = Modifier.weight(1f))
        Text(clock(minutes), style = sans(16, FontWeight.Medium), color = Palette.ink,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.line.copy(alpha = 0.6f))
                .padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60 % 24, minutes % 60, uses24Hours())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.cream,
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) {
                Text(tr("OK"), color = Palette.brandBlue)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = Palette.muted) } },
        text = {
            TimePicker(state, colors = TimePickerDefaults.colors(
                selectorColor = Palette.brandBlue,
                timeSelectorSelectedContainerColor = Palette.blueTint,
                timeSelectorSelectedContentColor = Palette.brandBlue,
                periodSelectorSelectedContainerColor = Palette.blueTint,
                periodSelectorSelectedContentColor = Palette.brandBlue,
            ))
        },
    )
}

@Composable
private fun StepButton(icon: ImageVector, label: String, action: () -> Unit) {
    val text = tr(label)
    // 48 dp to touch, a 38 dp circle to see.
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.clip(CircleShape)
        .pressable { Haptics.select(); action() }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
        }
    }
}
