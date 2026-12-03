package com.vikstudios.bovary.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.FloatingArt
import com.vikstudios.bovary.ui.components.IconTile
import com.vikstudios.bovary.ui.components.Mascot
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.OnboardingPage
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.Speech
import com.vikstudios.bovary.ui.components.TapToContinue
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.widget.WidgetSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The activity behind a Compose context, for sign-in and permission requests. */
internal fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** A time of day, kept as minutes since midnight, in the app's language. */
internal fun clock(minutes: Int): String =
    LocalTime.of(minutes / 60 % 24, minutes % 60)
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Translations.language.locale))

/** Whether the app's language writes times on 24 hours. */
internal fun uses24Hours(): Boolean =
    !LocalTime.of(15, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(Translations.language.locale)).contains("3")

// Words through the day

/**
 * Where the daily words are planned. A row of marks stands for the day: one
 * mark per word, between the two hours chosen. The button asks for the right
 * to notify (Android 13 and later), then plans the words either way.
 */
@Composable
internal fun RemindersPage(next: () -> Unit) {
    val context = LocalContext.current
    val words = remember { Catalog.showcase }
    var step by remember { mutableIntStateOf(0) }
    val perDay = Settings.remindersPerDay.value
    val active = step % maxOf(perDay, 1)
    fun logPermission(granted: Boolean) {
        Analytics.track("notification_permission", mapOf(
            "granted" to granted,
            "per_day" to Settings.remindersPerDay.value,
            "start" to Settings.reminderStart.value,
            "end" to Settings.reminderEnd.value,
        ))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        logPermission(granted)
        Notifications.scheduleWords(context)
        next()
    }
    LaunchedEffect(Unit) {
        // In silence: there are controls to set on this page.
        while (true) {
            delay(1700)
            step++
        }
    }
    OnboardingPage(
        cta = "Allow and Save",
        next = {
            val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
                logPermission(true)
                Notifications.scheduleWords(context)
                next()
            } else {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        title = tr("Get words throughout the day"),
        subtitle = tr("Only words, never ads."),
        mascot = 60.dp,
        footnote = tr("No strings attached: you can change this anytime."),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (words.isNotEmpty()) NotificationBanner(words[step % words.size], minutes(active))
            DayMarks(active, Modifier.rise(0.15))
            ReminderSettings(Modifier.rise(0.25))
        }
    }
}

/** Minutes since midnight of a given mark. An end before the start means the small hours of the next day. */
internal fun minutes(slot: Int): Int {
    val perDay = Settings.remindersPerDay.value
    val start = Settings.reminderStart.value
    val endSetting = Settings.reminderEnd.value
    val end = if (endSetting > start) endSetting else endSetting + 24 * 60
    return if (perDay <= 1) start else start + (end - start) * slot / (perDay - 1)
}

/** One notification at a time, as it would land on the screen. */
@Composable
private fun NotificationBanner(word: Word, at: Int) {
    Box(Modifier.fillMaxWidth().height(72.dp).clearAndSetSemantics {}) {
        AnimatedContent(word to at, transitionSpec = {
            (slideInVertically { -it } + fadeIn()).togetherWith(fadeOut() + scaleOut(targetScale = 0.96f))
        }, label = "banner") { (shown, time) ->
            val shape = RoundedCornerShape(22.dp)
            Row(Modifier.fillMaxWidth().height(68.dp).softShadow(12.dp, shape, 0.1f).clip(shape).background(Color.White)
                .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(0, 0, Modifier.size(40.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row {
                        Text(shown.headword, style = sans(15, FontWeight.SemiBold), color = Palette.ink, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(clock(time), style = sans(13), color = Palette.muted)
                    }
                    Text(shown.definition, style = sans(14), color = Palette.muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The day as a row of marks, from the first hour to the last. */
@Composable
private fun DayMarks(active: Int, modifier: Modifier) {
    val perDay = Settings.remindersPerDay.value
    val label = tr("%@ a day", "$perDay")
    Column(modifier.fillMaxWidth().card(22.dp).padding(16.dp).clearAndSetSemantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(tr("Your day, word by word"), style = serif(19), color = Palette.ink, modifier = Modifier.weight(1f))
            Text(label, style = sans(14, FontWeight.SemiBold), color = Palette.brandBlue)
        }
        // Time runs from left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.CenterStart) {
                val travel = (maxWidth - 8.dp).coerceAtLeast(1.dp)
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Palette.line))
                for (slot in 0 until maxOf(perDay, 1)) {
                    val on = slot == active
                    val height by animateFloatAsState(if (on) 30f else 18f, spring(dampingRatio = 0.7f), label = "mark")
                    Box(Modifier
                        .offset(x = if (perDay <= 1) 0.dp else travel * slot / (perDay - 1))
                        .size(8.dp, height.dp)
                        .clip(CircleShape)
                        .background(if (on) Palette.gold else Palette.brandBlue))
                }
            }
            Row {
                Text(clock(Settings.reminderStart.value), style = sans(13, FontWeight.Medium), color = Palette.muted)
                Spacer(Modifier.weight(1f))
                Text(clock(Settings.reminderEnd.value), style = sans(13, FontWeight.Medium), color = Palette.muted)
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
    Box(Modifier.size(38.dp).clip(CircleShape).background(Palette.blueTint)
        .semantics { contentDescription = text }
        .pressable { Haptics.select(); action() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
    }
}

// Widgets

/**
 * A phone drawn in the page, its Home Screen holding the widget. Android
 * phones have no Lock Screen widgets, so unlike iOS there is one picture only.
 */
@Composable
internal fun WidgetPage(next: () -> Unit) {
    val word = remember { Catalog.featured }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1400)
        ready = true
    }
    Column(
        Modifier.fillMaxSize().tapAnywhere { if (ready) next() }
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 12.dp).padding(top = OnboardingLayout.top),
            contentAlignment = Alignment.TopCenter) {
            Text(tr("With widgets, you learn words without even opening the app"), style = serif(26),
                color = Palette.ink, textAlign = TextAlign.Center, maxLines = 4)
        }
        // The phone shrinks to the room there is.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            val scale = ((maxHeight.value - 16f) / 462f).coerceIn(0.5f, 1f)
            Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.pop(0.1)) { Phone(word) }
        }
        TapToContinue(ready, next)
    }
}

@Composable
private fun Phone(word: Word) {
    val apps = listOf(0xFFF54B40, 0xFF145E61, 0xFFFFD84A, 0xFF762C89, 0xFF0A5CFF, 0xFFFF8A1F, 0xFF1B1A2E, 0xFF5FB37C)
    val shape = RoundedCornerShape(40.dp)
    val style = WidgetSettings.style(Settings.widgetColor.value)
    Box(Modifier.size(226.dp, 462.dp).softShadow(22.dp, shape, 0.18f).clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFFCFE0FF), Color(0xFFFFE9DC))))
        .border(7.dp, Palette.ink, shape)) {
        // A punch-hole camera, as on most Android phones.
        Box(Modifier.align(Alignment.TopCenter).padding(top = 16.dp).size(12.dp).clip(CircleShape).background(Palette.ink))
        Column(Modifier.fillMaxSize().padding(top = 56.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val widget = RoundedCornerShape(22.dp)
            Column(Modifier.size(186.dp, 96.dp).softShadow(10.dp, widget, 0.2f).clip(widget).background(style.background)
                .padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("WORD OF THE DAY"), style = sans(8, FontWeight.Bold), color = style.text.copy(alpha = 0.8f))
                Text(word.text, style = serif(24), color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(word.definition, style = sans(10.5), color = style.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (column in 0 until 4) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(apps[row * 4 + column]).copy(alpha = 0.85f)))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (index in 0 until 4) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(apps[index])))
                    }
                }
            }
            // The navigation handle.
            Box(Modifier.size(70.dp, 4.dp).clip(CircleShape).background(Palette.ink.copy(alpha = 0.5f)))
        }
    }
}

// Loading

/**
 * A short wait between the questions and the profile. Nothing is computed
 * here: the bar fills on a timer and names three steps, then a button appears.
 */
@Composable
internal fun LoadingPage(next: () -> Unit) {
    val steps = listOf("Reading your answers", "Estimating your level", "Building your word plan")
    var progress by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        for (tick in 1..40) {
            delay(100)
            progress = tick / 40f
            val finished = tick * steps.size / 40
            if (finished != done) {
                done = finished
                Haptics.tap()
            }
        }
        delay(400)
        Haptics.success()
        ready = true
    }
    val shown by animateFloatAsState(progress, tween(200), label = "progress")
    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        bottom = OnboardingLayout.bottom), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        FloatingArt("result", 190.dp)
        Text(tr(if (ready) "Your profile is ready" else "Creating your profile"), style = serif(28), color = Palette.ink,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 34.dp).rise(0.15))
        Text(tr("%@%%", "${(progress * 100).toInt()}"), style = serif(44), color = Palette.brandBlue,
            modifier = Modifier.padding(top = 14.dp))
        LinearProgressIndicator(progress = { shown }, color = Palette.brandBlue, trackColor = Palette.line,
            drawStopIndicator = {}, modifier = Modifier.padding(horizontal = 40.dp).padding(top = 10.dp).fillMaxWidth()
                .height(8.dp).clip(CircleShape))
        Column(Modifier.padding(top = 34.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (index < done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                        tint = if (index < done) Palette.brandBlue else Palette.line, modifier = Modifier.size(24.dp))
                    Text(tr(step), style = sans(16, if (index < done) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (index <= done) Palette.ink else Palette.muted)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("See my profile", Modifier.reveal(ready), enabled = ready, haptic = false, onClick = next)
    }
}

// Profile

/** Words ticked in the three tests, out of 18, and a score where harder words weigh more (0 to 36). */
data class TestResult(val count: Int, val score: Int) {
    /** 0 beginner, 1 intermediate, 2 advanced. */
    val level: Int get() = if (score < 10) 0 else if (score < 22) 1 else 2

    companion object {
        fun of(answers: Map<String, List<String>>): TestResult {
            var count = 0
            var score = 0
            listOf("Beginner words", "Intermediate words", "Advanced words").forEachIndexed { weight, title ->
                val ticked = (answers[title] ?: emptyList()).count { it != "None of these" }
                count += ticked
                score += ticked * (weight + 1)
            }
            return TestResult(count, score)
        }
    }
}

/** What the answers add up to: the member's character and a level dial, three figures, topics and first words. */
@Composable
internal fun ProfilePage(next: () -> Unit) {
    val answers = remember { UserStore.state.onboarding }
    val name = remember { UserStore.state.displayName }
    val known = remember { TestResult.of(answers) }
    val level = known.level
    val weekly = remember { WeeklyGoal.current }
    val topics = answers[FeedFilter.TOPICS_ANSWER] ?: emptyList()
    val focus = answers["Where does your vocabulary feel weakest?"] ?: emptyList()
    val firstWords = remember {
        val match = Catalog.feed.filter { it.level == level + 1 }
        (match.ifEmpty { Catalog.feed }).take(3)
    }
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // Kept, so the feed can start with words of this level.
        UserStore.setOnboarding(FeedFilter.LEVEL_ANSWER, listOf("${level + 1}"))
        for (step in 1..5) {
            // A part that is not shown takes no time.
            if ((step == 3 && topics.isEmpty()) || (step == 4 && focus.isEmpty())) {
                phase = step
                continue
            }
            delay(if (step == 1) 500 else 450)
            phase = step
            Haptics.tap()
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = OnboardingLayout.top,
                    bottom = OnboardingLayout.gap),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Speech(if (name.isEmpty()) tr("Bravo!") else tr("Bravo, %@!", name),
                tr("You already know %@ of the 18 words. The finest are still to come.", "${known.count}"),
                mascot = 64.dp, modifier = Modifier.padding(bottom = 6.dp))
            ProfileHero(name, known, level, phase >= 1, Modifier.reveal(phase >= 1))
            Row(Modifier.reveal(phase >= 2), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Figure("$weekly", "words\na week", Icons.Filled.TrackChanges, Modifier.weight(1f))
                Figure(formatted(weekly * 52), "new words\nin a year", Icons.AutoMirrored.Filled.TrendingUp, Modifier.weight(1f))
                Figure("1 min", "a day\nis enough", Icons.Filled.Schedule, Modifier.weight(1f))
            }
            if (topics.isNotEmpty()) {
                Column(Modifier.reveal(phase >= 3), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("What you'll read about"), style = sans(13, FontWeight.Medium), color = Palette.muted)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        topics.forEach { topic ->
                            val shape = RoundedCornerShape(18.dp)
                            Box(Modifier.size(132.dp, 92.dp).clip(shape)) {
                                FillImage(Topic.all.firstOrNull { it.name == topic }?.image ?: "tile_topics", Modifier.fillMaxSize())
                                Text(tr(topic), style = sans(13, FontWeight.Bold), color = Color.White,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape)
                                        .background(Palette.ink.copy(alpha = 0.75f)).padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
            if (focus.isNotEmpty()) {
                Row(Modifier.reveal(phase >= 4).fillMaxWidth().card(20.dp).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.GpsFixed, null, tint = Palette.brandBlue, modifier = Modifier.size(22.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tr("Where we'll help most"), style = sans(13, FontWeight.Medium), color = Palette.muted)
                        Text(focus.joinToString(", ") { tr(it) }, style = sans(16, FontWeight.SemiBold), color = Palette.ink)
                    }
                }
            }
            Column(Modifier.reveal(phase >= 5).fillMaxWidth().card(20.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Your first words"), style = sans(13, FontWeight.Medium), color = Palette.muted)
                firstWords.forEach { word ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(word.text, style = serif(21), color = Palette.ink)
                        Text(word.meaning, style = sans(14), color = Palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

@Composable
private fun ProfileHero(name: String, known: TestResult, level: Int, shown: Boolean, modifier: Modifier) {
    val levels = listOf("Beginner", "Intermediate", "Advanced")
    val fraction by animateFloatAsState(
        if (shown) maxOf(0.06f, known.score / 36f) else 0f,
        spring(dampingRatio = 0.75f, stiffness = 40f), label = "dial",
    )
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.fillMaxWidth().softShadow(16.dp, shape, 0.3f).clip(shape)
            .background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.deepBlue))).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(Settings.iconCharacter.value, Settings.iconBackground.value, Modifier.size(64.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("WORD PROFILE"), style = sans(11, FontWeight.Bold), color = Color.White.copy(alpha = 0.75f))
                Text(name.ifEmpty { tr("Your profile") }, style = serif(28), color = Color.White, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(236.dp, 126.dp), contentAlignment = Alignment.BottomCenter) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val inset = 8.dp.toPx()
                    val radius = minOf(size.width / 2, size.height) - inset
                    val topLeft = Offset(size.width / 2 - radius, size.height - inset - radius)
                    val arc = Size(radius * 2, radius * 2)
                    drawArc(Color.White.copy(alpha = 0.22f), 180f, 180f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(Color(0xFFFFD84A), 180f, 180f * fraction.coerceIn(0f, 1f), false, topLeft, arc,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
                // Narrower than the inside of the arc at this height, in any language.
                Text(tr(levels[level]), style = serif(30), color = Color.White, maxLines = 1, textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(150.dp).padding(bottom = 6.dp))
            }
            Row(Modifier.width(236.dp)) {
                Text(tr("Beginner"), style = sans(11, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text(tr("Advanced"), style = sans(11, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            }
        }
        Text(tr("%@ of 18 test words known", "${known.count}"), style = sans(14, FontWeight.Medium),
            color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Figure(value: String, label: String, icon: ImageVector, modifier: Modifier) {
    Column(modifier.card(18.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
        Text(tr(value), style = serif(24), color = Palette.ink, maxLines = 1)
        Text(tr(label), style = sans(12), color = Palette.muted)
    }
}

// A few minutes a day

/** Two curves drawn side by side: a few minutes a day with Bovary, and no routine at all. */
@Composable
internal fun GrowthPage(next: () -> Unit) {
    val orange = Color(0xFFFF8A1F)
    var start by remember { mutableStateOf(false) }
    var listed by remember { mutableStateOf(false) }
    val drawn by animateFloatAsState(if (start) 1f else 0f, tween(1500), label = "drawn")
    LaunchedEffect(Unit) {
        delay(700)
        start = true
        delay(1400)
        Haptics.success()
        listed = true
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("A few minutes a day change everything."), mascot = 64.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.rise(0.15).fillMaxWidth().card(24.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Canvas(Modifier.fillMaxWidth().height(150.dp).clearAndSetSemantics {}) {
                        for (line in 0 until 3) {
                            val y = size.height * line / 3f
                            drawLine(Palette.line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                        drawLine(Palette.line, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx())
                        drawPath(curve(size, 0.08f, closed = true), Brush.verticalGradient(
                            listOf(Palette.brandBlue.copy(alpha = 0.2f), Palette.brandBlue.copy(alpha = 0f))), alpha = drawn)
                        drawPath(trim(curve(size, 0.76f), drawn), orange, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx()))))
                        drawPath(trim(curve(size, 0.08f), drawn), Palette.brandBlue, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Row {
                        Text(tr("Today"), style = sans(14), color = Palette.muted)
                        Spacer(Modifier.weight(1f))
                        Text(tr("3 months"), style = sans(14, FontWeight.SemiBold), color = Palette.ink)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Legend(Palette.brandBlue, "With Bovary", dashed = false)
                    Legend(orange, "Without a routine", dashed = true)
                }
            }
            Column(Modifier.reveal(listed).fillMaxWidth().card(24.dp).padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp)) {
                Text(tr("With Bovary, you sharpen"), style = serif(21), color = Palette.ink, modifier = Modifier.padding(bottom = 8.dp))
                val gains = listOf("your vocabulary", "the way you write", "your conversations")
                gains.forEachIndexed { index, gain ->
                    Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(gain), style = sans(17), color = Palette.ink, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.CallMade, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                    if (index < gains.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.line))
                }
            }
        }
    }
}

/** A curve from the bottom left corner to the right edge at `end`, a share of the height from the top. */
private fun curve(size: Size, end: Float, closed: Boolean = false): Path {
    val start = 0.94f
    return Path().apply {
        moveTo(0f, size.height * start)
        cubicTo(size.width * 0.4f, size.height * (start - 0.04f), size.width * 0.7f,
            size.height * (end + (start - end) * 0.25f), size.width, size.height * end)
        if (closed) {
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
    }
}

/** The first `fraction` of a path's length. */
private fun trim(path: Path, fraction: Float): Path {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val out = Path()
    measure.getSegment(0f, measure.length * fraction.coerceIn(0f, 1f), out, true)
    return out
}

@Composable
private fun Legend(color: Color, text: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.width(24.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(if (dashed) 3 else 1) {
                Box(Modifier.size(if (dashed) 6.dp else 24.dp, 3.5.dp).clip(CircleShape).background(color))
            }
        }
        Text(tr(text), style = sans(14), color = Palette.ink, maxLines = 1)
    }
}

// Other languages

/** Bovary teaches every language of the app: the flags arrive one by one, and the current one wears a ring. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LanguagesPage(next: () -> Unit) {
    OnboardingPage(cta = "Continue", next = next, title = tr("I can teach you the languages you're learning, too."),
        subtitle = tr("English, Spanish, Italian, German... Switch language whenever you like, in your settings, and enrich your foreign languages as well."),
        mascot = 64.dp) {
        // The same order of flags in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), maxItemsInEachRow = 5,
                horizontalArrangement = Arrangement.SpaceEvenly, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppLanguage.entries.forEachIndexed { index, language ->
                    val current = language == Translations.language
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.pop(0.25 + index * 0.035).size(54.dp).clip(CircleShape).background(Color.White)
                            .border(if (current) 2.5.dp else 1.5.dp, if (current) Palette.brandBlue else Palette.line, CircleShape)
                            .semantics { contentDescription = language.displayName }, contentAlignment = Alignment.Center) {
                            Text(language.flag, style = sans(28))
                        }
                    }
                }
            }
        }
    }
}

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
        Spacer(Modifier.weight(1f))
        Speech(tr("Save your progress"),
            tr("Keep your words, streak and favorites safe, and find them on all your devices."), mascot = 112.dp)
        Spacer(Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProviderButton("Continue with Apple", dark = true, enabled = !busy, modifier = Modifier.rise(0.2),
                onClick = { signIn(Backend.Provider.APPLE) }) {
                Icon(painterResource(R.drawable.ic_apple), null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            ProviderButton("Continue with Google", dark = false, enabled = !busy, modifier = Modifier.rise(0.27),
                onClick = { signIn(Backend.Provider.GOOGLE) }) {
                androidx.compose.foundation.Image(painterResource(R.drawable.google_g), null, modifier = Modifier.size(20.dp))
            }
            Box(Modifier.rise(0.34).fillMaxWidth().height(48.dp).pressable(enabled = !busy) {
                Analytics.track("account_skipped", mapOf("screen" to "onboarding"))
                next()
            },
                contentAlignment = Alignment.Center) {
                Text(tr("Continue without an account"), style = sans(16, FontWeight.SemiBold), color = Palette.muted)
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
    Row(
        modifier.fillMaxWidth().height(60.dp).clip(CircleShape).background(if (dark) Palette.ink else Color.White)
            .border(1.5.dp, if (dark) Color.Transparent else Palette.line, CircleShape)
            .pressable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        Box(Modifier.size(24.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) { logo() }
        Text(tr(title), style = sans(17, FontWeight.SemiBold), color = if (dark) Color.White else Palette.ink, maxLines = 1)
    }
}

// Why words matter

/** What a richer vocabulary brings: a title, then five benefits, written out one word at a time. */
@Composable
internal fun BenefitsPage(next: () -> Unit) {
    val title = remember { split(tr("Thanks to Bovary, you will be able to")) }
    val benefits = remember {
        listOf(
            Icons.Filled.AutoAwesome to split(tr("Think more clearly")),
            Icons.Filled.Language to split(tr("Understand your culture better")),
            Icons.Filled.Favorite to split(tr("Put your emotions into words")),
            Icons.Filled.Groups to split(tr("Feel more confident in conversations")),
            Icons.Filled.FormatQuote to split(tr("Speak more eloquently")),
        )
    }
    fun start(index: Int) = title.size + benefits.take(index).sumOf { it.second.size }
    val total = start(benefits.size)
    var shown by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500)
        for (index in 0 until total) {
            if (finished) break
            shown = index + 1
            // One tick as each line begins, not one per word.
            if (index + 1 == title.size || benefits.indices.any { start(it) == index }) Haptics.select()
            delay(140)
        }
        delay(300)
        if (!finished) Haptics.success()
        finished = true
    }
    Column(
        Modifier.fillMaxSize().tapAnywhere { if (!finished) { shown = total; finished = true } }
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text(written(title, shown), style = serif(28), textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp).semantics { contentDescription = title.joinToString(" ") })
        Column(Modifier.padding(top = 30.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            benefits.forEachIndexed { index, (icon, words) ->
                val shape = RoundedCornerShape(28.dp)
                Row(
                    Modifier.reveal(shown > start(index)).fillMaxWidth().heightIn(min = 56.dp).clip(shape)
                        .background(Color.White).border(1.5.dp, Palette.line, shape)
                        .padding(start = 10.dp, end = 18.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                    Text(written(words, shown - start(index)), style = sans(17, FontWeight.SemiBold),
                        modifier = Modifier.weight(1f).semantics { contentDescription = words.joinToString(" ") })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("Continue", Modifier.reveal(finished), enabled = finished, haptic = false, onClick = next)
    }
}

/** Why Bovary exists, in short paragraphs written out one word at a time. */
@Composable
internal fun ManifestoPage(part: Int, next: () -> Unit) {
    val lead = part == 0
    val paragraphs = remember(part) {
        val texts = if (lead) {
            listOf("Vocabulary is the most important and the simplest thing you can learn. Yet most people never give it a thought.")
        } else {
            listOf("That's why we built Bovary, named after one of the most iconic novels of all time.",
                "We want to help you grow closer to your language, as if you were playing a game.")
        }
        texts.map { split(tr(it)) }
    }
    fun start(index: Int) = paragraphs.take(index).sumOf { it.size }
    val total = start(paragraphs.size)
    var shown by remember(part) { mutableIntStateOf(0) }
    var finished by remember(part) { mutableStateOf(false) }
    LaunchedEffect(part) {
        delay(700)
        for (index in 0 until total) {
            if (finished) break
            shown = index + 1
            if (paragraphs.indices.any { start(it) == index }) Haptics.select()
            delay(90)
        }
        delay(300)
        if (!finished) Haptics.success()
        finished = true
    }
    Column(
        Modifier.fillMaxSize().tapAnywhere { if (!finished) { shown = total; finished = true } }
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Mascot(88.dp)
        Bubble(Modifier.padding(top = 16.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                paragraphs.forEachIndexed { index, words ->
                    Text(written(words, shown - start(index)), style = serif(if (lead) 25 else 21, bold = lead),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { contentDescription = words.joinToString(" ") })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton("Continue", Modifier.reveal(finished), enabled = finished, haptic = false, onClick = next)
    }
}

// The gift

/** A present that opens quickly; what it holds is then written out one word at a time. */
@Composable
internal fun GiftPage(next: () -> Unit) {
    val ribbon = Color(0xFFFFD84A)
    val words = remember { split(tr("We're giving you full access to Bovary, free for 3 days.")) }
    var opening by remember { mutableStateOf(false) }
    var wobble by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }
    var shown by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val open by animateFloatAsState(if (opening) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 80f), label = "open")
    val tilt by animateFloatAsState(if (wobble) 3f else -3f, tween(120), label = "wobble")
    LaunchedEffect(Unit) {
        repeat(5) {
            wobble = !wobble
            delay(120)
        }
        delay(100)
        Haptics.success()
        opening = true
        delay(600)
        opened = true
        for (index in words.indices) {
            shown = index + 1
            delay(160)
        }
        delay(300)
        finished = true
    }
    Column(
        Modifier.fillMaxSize().tapAnywhere { if (finished) next() }
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(176.dp).padding(horizontal = 8.dp).padding(top = OnboardingLayout.top + 14.dp),
            contentAlignment = Alignment.TopCenter) {
            val titleAlpha by animateFloatAsState(if (opened) 0f else 1f, tween(300), label = "t")
            Text(tr("We have a gift for you"), style = serif(30), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = titleAlpha })
            Text(written(words, shown), style = serif(30), textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = 1f - titleAlpha }
                    .semantics { contentDescription = words.joinToString(" ") })
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(300.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Box(Modifier.offset(y = (-30).dp).size(320.dp).graphicsLayer {
                val scale = 0.5f + 0.6f * open
                scaleX = scale
                scaleY = scale
                alpha = open.coerceIn(0f, 1f)
            }.background(Brush.radialGradient(listOf(ribbon.copy(alpha = 0.85f), ribbon.copy(alpha = 0f))), CircleShape))
            for (index in 0 until 8) {
                val angle = index / 8.0 * 2 * PI
                Icon(Icons.Filled.AutoAwesome, null, tint = ribbon, modifier = Modifier
                    .offset(x = (cos(angle) * 130 * open).dp, y = (-50 + sin(angle) * 110 * open - 30 * open).dp)
                    .size((14 + (index % 3) * 7).dp)
                    .graphicsLayer {
                        alpha = open.coerceIn(0f, 1f)
                        val scale = 0.3f + 0.7f * open
                        scaleX = scale
                        scaleY = scale
                    })
            }
            Column(Modifier.graphicsLayer {
                rotationZ = if (opening) 0f else tilt
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }, horizontalAlignment = Alignment.CenterHorizontally) {
                // The lid, with its bow; it lifts and tilts as the present opens.
                Box(Modifier.graphicsLayer {
                    translationY = -96.dp.toPx() * open
                    rotationZ = -18f * open
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f)
                }, contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.padding(top = 22.dp).size(196.dp, 46.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0848CC)), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(30.dp).fillMaxHeight().background(ribbon))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                        Box(Modifier.size(46.dp, 30.dp).graphicsLayer { rotationZ = -24f }.clip(CircleShape).background(ribbon))
                        Box(Modifier.size(46.dp, 30.dp).graphicsLayer { rotationZ = 24f }.clip(CircleShape).background(ribbon))
                    }
                }
                Box(Modifier.size(172.dp, 132.dp).clip(RoundedCornerShape(12.dp)).background(Palette.brandBlue),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.width(30.dp).fillMaxHeight().background(ribbon))
                }
            }
        }
        Text(tr("We really want you to try Bovary for free."), style = serif(20, bold = false), color = Palette.muted,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp).reveal(finished))
        Spacer(Modifier.weight(1f))
        TapToContinue(finished, next)
    }
}

// The reminder promise

/** The promise that goes with the trial: Bovary says it, then the notification itself is shown. */
@Composable
internal fun ReminderPage(next: () -> Unit) {
    val words = remember { split(tr("We'll send you a notification 1 day before your free trial ends.")) }
    var shown by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(800)
        for (index in words.indices) {
            if (finished) break
            shown = index + 1
            delay(140)
        }
        delay(300)
        if (!finished) Haptics.success()
        finished = true
    }
    Box(Modifier.fillMaxSize().tapAnywhere { if (!finished) { shown = words.size; finished = true } }) {
        OnboardingPage(cta = "Continue", next = next, centered = true) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Mascot(96.dp)
                Bubble(Modifier.rise(0.2)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(written(words, shown), style = serif(25), textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { contentDescription = words.joinToString(" ") })
                        Text(tr("So you can try the app with complete peace of mind."), style = serif(18, bold = false),
                            color = Palette.muted, textAlign = TextAlign.Center, modifier = Modifier.reveal(finished))
                    }
                }
                val shape = RoundedCornerShape(22.dp)
                Row(Modifier.reveal(finished).fillMaxWidth().softShadow(12.dp, shape, 0.1f).clip(shape).background(Color.White)
                    .padding(14.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.brandBlue), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Notifications, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Bovary", style = sans(13, FontWeight.SemiBold), color = Palette.muted)
                        Text(tr("Your free trial ends tomorrow"), style = sans(15, FontWeight.SemiBold), color = Palette.ink)
                    }
                }
                Row(Modifier.reveal(finished).clip(CircleShape).background(Palette.blueTint)
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Verified, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
                    Text(tr("No commitment. Cancel anytime."), style = sans(15, FontWeight.SemiBold), color = Palette.ink,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// Splash

@Composable
internal fun SplashPage(next: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1500)
        next()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
        Mascot(112.dp)
        Text(tr("Welcome to Bovary"), style = serif(32), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.15))
    }
}
