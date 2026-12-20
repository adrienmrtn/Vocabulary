package com.vikstudios.bovary.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ReviewPrompt
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.ArcBottom
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.HandText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.MascotDisc
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.Slate
import com.vikstudios.bovary.ui.onboarding.kit.SmallCaps
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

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
 * Where the daily words are planned: one notification at a time drops onto a
 * teal panel, and under it how many words and when. The button shows the
 * system's request (Android 13 and later); "Not now" goes on without it. The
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
        secondary = if (asking) "Not now" else null,
        onSecondary = {
            log(false, asked = false, skipped = true)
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

// Theme

/** The themes as six small word cards, three by two, each with its name. */
@Composable
internal fun OnboardingThemeCards() {
    val chosen = Settings.theme.value
    val word = remember { Catalog.featured }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppTheme.all.chunked(3).forEachIndexed { row, items ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items.forEachIndexed { column, item ->
                        val index = row * 3 + column
                        val on = index == chosen
                        val label = tr(item.name)
                        Column(
                            Modifier.weight(1f).rise(0.06 + index * 0.04)
                                .semantics(mergeDescendants = true) { contentDescription = label; selected = on }
                                .pressable {
                                    Haptics.select()
                                    Analytics.track("theme_changed", mapOf("theme" to index, "before" to chosen))
                                    Settings.theme.value = index
                                    UserStore.settingsChanged()
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val shape = RoundedCornerShape(18.dp)
                            val ring by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f), label = "ring")
                            Column(
                                Modifier.fillMaxWidth().height(150.dp)
                                    .border(6.dp * ring, Palette.brandBlue.copy(alpha = ring), RoundedCornerShape(21.dp))
                                    .padding(3.dp * ring)
                                    .clip(shape).background(item.ground)
                                    .border(if (on) 3.dp else 1.dp, if (on) Color.White else Palette.line, shape)
                                    .padding(12.dp),
                            ) {
                                FitText(tr("WORD OF THE DAY"), sans(8, FontWeight.Bold).copy(letterSpacing = 0.6.sp),
                                    item.text.copy(alpha = 0.7f))
                                Spacer(Modifier.weight(1f))
                                FitText(word.text, slab(17, FontWeight.ExtraBold), item.text, smallest = 0.5f)
                                Text(word.meaning, style = sans(10), color = item.text.copy(alpha = 0.85f), maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                            }
                            Text(label, style = sans(14, if (on) FontWeight.Bold else FontWeight.Medium),
                                color = if (on) Palette.ink else Palette.muted, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

// Loading

/**
 * A short wait between the questions and the profile. Nothing is computed
 * here: a teal ring fills around Bovary, who meditates on a mint disc, and
 * names three steps; then a button appears.
 */
@Composable
internal fun LoadingPage(next: () -> Unit) {
    val steps = listOf("Reading your answers", "Estimating your level", "Building your word plan")
    var progress by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 40 small steps over about four seconds, with a tick as each line completes.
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
    val percent = (progress * 100).toInt()
    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        bottom = OnboardingLayout.bottom), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(ready, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
            label = "title", modifier = Modifier.padding(top = 30.dp).rise(0.1)) { isReady ->
            Text(tr(if (isReady) "Your profile is ready" else "Creating your profile"), style = slab(24),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        }
        val label = tr("Progress")
        Box(Modifier.padding(top = 40.dp).size(250.dp).clearAndSetSemantics { contentDescription = "$label $percent %" },
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawCircle(Palette.line, radius = size.minDimension / 2 - inset, style = Stroke(stroke))
                drawArc(Palette.brandBlue, -90f, 360f * shown, false, Offset(inset, inset), arc,
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Box(Modifier.padding(14.dp).fillMaxSize().clip(CircleShape).background(Palette.blueTint))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Mascot(104.dp, "zen")
                Text("$percent%", style = hand(40), color = Palette.brandBlue, modifier = Modifier.offset(y = (-8).dp))
            }
        }
        Column(Modifier.padding(top = 34.dp).padding(horizontal = 14.dp).fillMaxWidth()) {
            steps.forEachIndexed { index, step ->
                Row(Modifier.height(46.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepMark(index, done, progress)
                    Text(tr(step), style = sans(17), color = if (index < done) Palette.ink else Palette.muted)
                }
            }
        }
        Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
        PrimaryButton("See my profile", enabled = ready, haptic = false, onClick = next)
    }
}

/** A step of the loading list: ticked once done, a turning arc while under way, an empty ring before. */
@Composable
private fun StepMark(index: Int, done: Int, progress: Float) {
    val pop by animateFloatAsState(if (index < done) 1f else 0f, spring(dampingRatio = 0.6f), label = "tick")
    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        when {
            index < done -> Box(Modifier.fillMaxSize().graphicsLayer { scaleX = 0.6f + 0.4f * pop; scaleY = 0.6f + 0.4f * pop }
                .clip(CircleShape).background(Palette.brandBlue), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            index == done -> Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                drawCircle(Palette.line, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                rotate((progress * 40).toInt() * 36f) {
                    drawArc(Palette.brandBlue, -90f, 252f, false, Offset(stroke / 2, stroke / 2),
                        Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            else -> Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                drawCircle(Palette.line, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            }
        }
    }
}

// Profile

/** Words ticked in the three tests, out of 18, and a score where harder words weigh more (0 to 36). */
data class TestResult(val count: Int, val score: Int) {
    /** 0 beginner, 1 intermediate, 2 advanced. */
    val level: Int get() = if (score < 10) 0 else if (score < 22) 1 else 2

    /**
     * Where the score puts the member on the profile's bar, from 0.04 to 0.96:
     * about the share of readers who score less. The steps come from the
     * answers of the first 106 members (Supabase, December 2026): median 14,
     * 90th percentile 21. Dividing by 36 left everyone in the left half, as
     * the rare words of the third round are rarely known.
     */
    val position: Float get() = positionOf(score)

    companion object {
        private val steps = listOf(0 to 0.04f, 6 to 0.12f, 8 to 0.25f, 14 to 0.5f, 18 to 0.75f, 21 to 0.88f,
            30 to 0.96f)

        fun positionOf(score: Int): Float {
            if (score <= steps.first().first) return steps.first().second
            for (i in 1 until steps.size) {
                val (s1, f1) = steps[i]
                if (score <= s1) {
                    val (s0, f0) = steps[i - 1]
                    return f0 + (f1 - f0) * (score - s0) / (s1 - s0)
                }
            }
            return steps.last().second
        }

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

/**
 * What the answers add up to: a picture that runs up behind the progress bar
 * (`bars` is the room the bars take), Bovary's bravo, the word profile on a
 * bar, the topics picked and the first words.
 */
@Composable
internal fun ProfilePage(bars: Dp, next: () -> Unit) {
    val answers = remember { UserStore.state.onboarding }
    val name = remember { UserStore.state.displayName }
    val known = remember { TestResult.of(answers) }
    val level = known.level
    val topics = answers[FeedFilter.TOPICS_ANSWER] ?: emptyList()
    // Three words of the member's level, as a taste of what comes first.
    val firstWords = remember {
        val match = Catalog.feed.filter { it.level == level + 1 }
        (match.ifEmpty { Catalog.feed }).take(3)
    }
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // Kept, so the feed can start with words of this level.
        UserStore.setOnboarding(FeedFilter.LEVEL_ANSWER, listOf("${level + 1}"))
        for (step in 1..3) {
            // A part that is not shown takes no time.
            if (step == 2 && topics.isEmpty()) {
                phase = step
                continue
            }
            delay(if (step == 1) 500 else 450)
            phase = step
            Haptics.tap()
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            // The picture starts behind the progress bar, at the top of the screen.
            FillImage("art_exam", Modifier.fillMaxWidth().height(bars + 216.dp).clip(ArcBottom()).clearAndSetSemantics {})
            Column(
                Modifier.fillMaxWidth().padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = 14.dp,
                    bottom = OnboardingLayout.gap),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).rise(0.05)
                    .semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TagPill(if (name.isEmpty()) tr("Bravo!") else tr("Bravo, %@!", name))
                    Text(tr("You already know %@ of the 18 words. The finest are still to come.", "${known.count}"),
                        style = sans(14), color = Slate)
                }
                ProfileHero(name, known, Modifier.reveal(phase >= 1))
                if (topics.isNotEmpty()) TopicChips(topics, Modifier.padding(top = 4.dp).reveal(phase >= 2))
                FirstWords(firstWords, Modifier.padding(top = 4.dp).reveal(phase >= 3))
            }
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

/**
 * The word profile: the name, and where the test puts the member on a bar
 * that runs from mint to deep teal.
 */
@Composable
private fun ProfileHero(name: String, known: TestResult, modifier: Modifier) {
    // In place from the start: the knob does not travel as the page arrives.
    val fraction = known.position
    val shape = RoundedCornerShape(24.dp)
    Column(modifier.fillMaxWidth().softShadow(18.dp, shape, 0.12f).background(Color.White, shape)
        .padding(horizontal = 18.dp, vertical = 16.dp)) {
        SmallCaps("WORD PROFILE", size = 12, color = Palette.brandBlue)
        FitText(name.ifEmpty { tr("Your profile") }, slab(26), Palette.ink, Modifier.padding(top = 2.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.padding(top = 16.dp).fillMaxWidth().height(24.dp).clearAndSetSemantics {},
                contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Palette.blueTint, Palette.brandBlue, Palette.deepTeal))))
                Box(Modifier.offset(x = maxWidth * fraction - 12.dp).size(24.dp).clip(CircleShape).background(Color.White)
                    .border(3.dp, Palette.deepTeal, CircleShape))
            }
        }
        Row(Modifier.padding(top = 8.dp)) {
            Text(tr("Beginner"), style = sans(13), color = Palette.muted)
            Spacer(Modifier.weight(1f))
            Text(tr("Advanced"), style = sans(13), color = Palette.muted)
        }
        Text(tr("%@ of 18 test words known", "${known.count}"), style = sans(15, FontWeight.Medium), color = Palette.ink,
            modifier = Modifier.padding(top = 8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicChips(topics: List<String>, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallCaps("What you'll read about")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.forEach { topic ->
                Row(Modifier.clip(CircleShape).background(Palette.blueTint).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FitImage(Topic.all.firstOrNull { it.name == topic }?.art ?: "iso_society",
                        Modifier.size(28.dp), ground = Palette.blueTint)
                    Text(tr(topic), style = sans(14, FontWeight.Medium), color = Palette.deepTeal, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun FirstWords(words: List<Word>, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallCaps("Your first words")
        Column {
            words.forEach { word ->
                Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.mist))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(word.text, style = slab(18), color = Palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(word.meaning, style = sans(13), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    LevelTag(word.level)
                }
            }
        }
    }
}

/** The word's level on a small tag: mint, violet or pink. */
@Composable
private fun LevelTag(value: Int) {
    val (name, ground, ink) = when {
        value <= 1 -> Triple("Beginner", Color(0xFFEAF2FF), Color(0xFF0045B5))
        value == 2 -> Triple("Intermediate", Color(0xFFFFE9B8), Color(0xFF7A5200))
        else -> Triple("Advanced", Color(0xFFFFE6F2), Color(0xFFD6247F))
    }
    Text(tr(name), style = sans(12, FontWeight.Bold), color = ink, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(ground).padding(horizontal = 10.dp, vertical = 4.dp))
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
    OnboardingPage(cta = "Continue", next = next, title = tr("A few minutes a day change everything.")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.rise(0.15).fillMaxWidth().card(24.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Time runs from left to right in every language.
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
            Column(Modifier.reveal(listed).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.blueTint)
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
                Text(tr("With Bovary, you sharpen"), style = slab(20), color = Palette.ink, modifier = Modifier.padding(bottom = 8.dp))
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
        FitText(tr(text), sans(14), Palette.ink, smallest = 0.8f)
    }
}

// Other languages

/** "hello" in each language of the app. */
private val hello = mapOf(
    AppLanguage.ENGLISH to "hello", AppLanguage.FRENCH to "bonjour", AppLanguage.SPANISH to "hola",
    AppLanguage.ITALIAN to "ciao", AppLanguage.GERMAN to "hallo", AppLanguage.PORTUGUESE_BRAZIL to "olá",
    AppLanguage.PORTUGUESE_PORTUGAL to "olá", AppLanguage.DUTCH to "hallo", AppLanguage.SWEDISH to "hej",
    AppLanguage.DANISH to "hej", AppLanguage.NORWEGIAN to "hei", AppLanguage.FINNISH to "hei",
    AppLanguage.POLISH to "cześć", AppLanguage.CZECH to "ahoj", AppLanguage.SLOVAK to "ahoj",
    AppLanguage.SLOVENIAN to "živjo", AppLanguage.CROATIAN to "bok", AppLanguage.HUNGARIAN to "szia",
    AppLanguage.ROMANIAN to "salut", AppLanguage.GREEK to "γεια", AppLanguage.RUSSIAN to "привет",
    AppLanguage.TURKISH to "merhaba", AppLanguage.ARABIC to "مرحبا", AppLanguage.HEBREW to "שלום",
    AppLanguage.JAPANESE to "こんにちは",
)

/**
 * Bovary teaches every language of the app: "hello" in six of them, in
 * handwriting, on tilted tiles. The language being learned comes first, in teal.
 */
@Composable
internal fun LanguagesPage(next: () -> Unit) {
    val current = Translations.language
    val others = listOf(AppLanguage.ENGLISH, AppLanguage.SPANISH, AppLanguage.ITALIAN, AppLanguage.GERMAN,
        AppLanguage.FRENCH, AppLanguage.PORTUGUESE_BRAZIL)
    val shown = (listOf(current) + others.filter { it != current }).take(6)
    val tilts = listOf(-3f, 2f, -2f, 3f, -1f, 2f)
    OnboardingPage(cta = "Continue", next = next, title = tr("I can teach you the languages you're learning, too."),
        subtitle = tr("English, Spanish, Italian, German… Switch anytime in your settings.")) {
        // The same order of tiles in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                shown.chunked(2).forEachIndexed { row, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        pair.forEachIndexed { column, language ->
                            val index = row * 2 + column
                            val first = index == 0
                            val ink = if (first) Color.White else Palette.deepTeal
                            Column(
                                Modifier.weight(1f).pop(0.25 + index * 0.06).graphicsLayer { rotationZ = tilts[index % tilts.size] }
                                    .height(104.dp).clip(RoundedCornerShape(20.dp))
                                    .background(if (first) Palette.brandBlue else Palette.blueTint)
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                            ) {
                                FitText(hello[language] ?: "hello", hand(36), ink)
                                FitText(language.displayName, sans(13, FontWeight.Bold), ink, smallest = 0.7f)
                            }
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
                            color = Slate, textAlign = TextAlign.Center)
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
                Text(tr("Sign in to find your progress on all your devices."), style = sans(16), color = Slate,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(28.dp))
                ProviderButton("Continue with Google", dark = false, enabled = !busy, onClick = ::signIn) {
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

// Why words matter

/**
 * What a richer vocabulary brings: "With Bovary," in handwriting, "you'll"
 * under it, then five benefits, all written out one word at a time. A tap
 * finishes the writing at once.
 */
@Composable
internal fun BenefitsPage(next: () -> Unit) {
    val title = remember { split(tr("With Bovary, you'll")) }
    // How many words of the title are written by hand: up to its last comma.
    val handCount = remember(title) {
        val last = title.indexOfLast { it.endsWith(",") || it.endsWith("،") || it.endsWith("、") }
        if (last < 0 || last >= title.size - 1) title.size else last + 1
    }
    val benefits = remember {
        listOf(
            Icons.Outlined.StarBorder to split(tr("Think more clearly")),
            Icons.Outlined.Language to split(tr("Understand your culture better")),
            Icons.Outlined.FavoriteBorder to split(tr("Put your emotions into words")),
            Icons.Outlined.Person to split(tr("Feel more confident in conversations")),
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
    ) {
        Column(Modifier.padding(top = 26.dp).semantics(mergeDescendants = true) {
            contentDescription = title.joinToString(" ")
            heading()
        }) {
            Text(written(title.take(handCount), shown, Palette.brandBlue), style = hand(46).copy(lineHeight = 50.sp))
            if (handCount < title.size) {
                Text(written(title.drop(handCount), shown - handCount), style = slab(27))
            }
        }
        Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            benefits.forEachIndexed { index, (icon, words) ->
                val tinted = index % 2 == 0
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier.reveal(shown > start(index)).fillMaxWidth().heightIn(min = 62.dp).clip(shape)
                        .background(if (tinted) Palette.blueTint else Palette.mist).border(2.dp, Palette.blueTint, shape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White)
                        .border(1.5.dp, if (tinted) Color.Transparent else Palette.blueTint, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
                    }
                    Text(written(words, shown - start(index)), style = sans(17, FontWeight.Medium),
                        modifier = Modifier.weight(1f).semantics { contentDescription = words.joinToString(" ") })
                }
            }
        }
        Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
        PrimaryButton("Continue", Modifier.reveal(finished), enabled = finished, haptic = false, onClick = next)
    }
}

/** The words that carry the conviction, as each language says them: "most useful" on pink, "simplest" on mint. */
private val convictionMarks = mapOf(
    "en" to ("most useful" to "simplest"), "ar" to ("أنفع" to "أبسطه"), "cs" to ("nejužitečnější" to "nejsnazší"),
    "da" to ("mest nyttige" to "enkleste"), "de" to ("Nützlichste" to "Einfachste"), "el" to ("πιο χρήσιμο" to "πιο απλό"),
    "es" to ("más útil" to "más sencillo"), "fi" to ("hyödyllisin" to "helpoin"), "fr" to ("plus utile" to "plus simple"),
    "he" to ("הכי שימושי" to "הכי פשוט"), "hr" to ("najkorisnije" to "najjednostavnije"),
    "hu" to ("leghasznosabb" to "legegyszerűbb"), "it" to ("più utile" to "più semplice"), "ja" to ("役に立ち" to "シンプル"),
    "nb" to ("nyttigste" to "enkleste"), "nl" to ("nuttigste" to "makkelijkste"), "pl" to ("najprzydatniejsza" to "najprostsza"),
    "pt-BR" to ("mais útil" to "mais simples"), "pt-PT" to ("mais útil" to "mais simples"),
    "ro" to ("cel mai util" to "cel mai simplu"), "ru" to ("самое полезное" to "самое простое"),
    "sk" to ("najužitočnejšie" to "najľahšie"), "sl" to ("najbolj uporabna" to "najpreprostejša"),
    "sv" to ("mest användbara" to "enklaste"), "tr" to ("en faydalı" to "en basit"),
)

/** `text` with each of `marks` (a phrase and its colour) on a highlighter stroke, where it is found. */
private fun marked(text: String, vararg marks: Pair<String, Color>): AnnotatedString = buildAnnotatedString {
    append(text)
    marks.forEach { (phrase, color) ->
        val start = text.indexOf(phrase)
        if (start >= 0) addStyle(SpanStyle(background = color), start, start + phrase.length)
    }
}

/**
 * Why Bovary exists, on two white pages: a sentence in Roboto Slab, then an
 * answer in teal handwriting. The second page shows the novel Bovary is named
 * after. The first sentence arrives, then the handwriting.
 */
@Composable
internal fun ManifestoPage(part: Int, next: () -> Unit) {
    val lead = part == 0
    val (statement, answer) = remember(part, Translations.language) {
        if (lead) {
            // One sentence in the translations: cut after its first full stop.
            val text = tr("Vocabulary is the most useful thing you can learn, and the simplest. Yet hardly anyone works on it.")
            val cut = text.indexOf(". ").takeIf { it >= 0 }?.let { it + 2 } ?: text.indexOf("。").takeIf { it >= 0 }?.let { it + 1 }
            if (cut != null) text.substring(0, cut).trim() to text.substring(cut).trim() else text to ""
        } else {
            tr("That's why we built Bovary, named after one of the most iconic novels of all time.") to
                tr("We want you to fall for your language again, like a game.")
        }
    }
    var phase by remember(part) { mutableIntStateOf(0) }
    val activity = LocalContext.current.findActivity()
    LaunchedEffect(part) {
        delay(400)
        phase = maxOf(phase, 1)
        Haptics.select()
        delay(1200)
        if (phase < 2) Haptics.success()
        phase = 2
        // The page that says why Bovary was made: the moment to ask for a rating, once.
        if (!lead) {
            delay(800)
            activity?.let { ReviewPrompt.askInOnboarding(it) }
        }
    }
    Box(Modifier.fillMaxSize().tapAnywhere { if (phase < 2) phase = 2 }) {
        Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side + 4.dp, end = OnboardingLayout.side + 4.dp,
            bottom = OnboardingLayout.bottom)) {
            Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
            if (lead) {
                val marks = convictionMarks[Translations.language.code]
                val text = if (marks == null) AnnotatedString(statement)
                else marked(statement, marks.first to Highlighter, marks.second to Color(0xFFDCEBFF))
                Text(text, style = slab(33, FontWeight.ExtraBold).copy(lineHeight = 46.sp), color = Palette.ink,
                    modifier = Modifier.reveal(phase >= 1))
            } else {
                Row(Modifier.reveal(phase >= 1), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    NovelCover()
                    Text(marked(statement, "Bovary" to Highlighter), style = slab(22).copy(lineHeight = 31.sp),
                        color = Palette.ink, modifier = Modifier.weight(1f))
                }
            }
            if (answer.isNotEmpty()) {
                Column(Modifier.padding(top = if (lead) 30.dp else 40.dp).reveal(phase >= 2),
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    HandText(answer, size = if (lead) 40 else 38)
                    if (lead) WavyUnderline(Modifier.size(250.dp, 14.dp))
                }
            }
            Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
            PrimaryButton("Continue", Modifier.reveal(phase >= 2), enabled = phase >= 2, haptic = false, onClick = next)
        }
        // Bovary peeks in at the corner, over the space under the text.
        if (lead) {
            Mascot(80.dp, "peek", Modifier.align(Alignment.BottomEnd).padding(end = 14.dp + OnboardingLayout.side,
                bottom = 84.dp + OnboardingLayout.bottom))
        }
    }
}

/** The cover of the novel, slightly tilted: deep teal, with a pink rule. */
@Composable
private fun NovelCover() {
    val pink = Color(0xFFFFD3EA)
    val shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 14.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.rotate(-5f).size(130.dp, 190.dp).shadow(12.dp, shape).clip(shape).background(Palette.deepTeal)
            .clearAndSetSemantics { contentDescription = "Madame Bovary, Gustave Flaubert, 1857" }) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(Color(0xFF0045B5)))
            Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(70.dp, 2.dp).background(pink))
                Text("Madame Bovary", style = slab(19, FontWeight.ExtraBold), color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 18.dp))
                Text("Gustave Flaubert", style = sans(11), color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.weight(1f))
                Text("1857", style = hand(20), color = pink)
            }
        }
    }
}

/** A loose hand-drawn underline. */
@Composable
private fun WavyUnderline(modifier: Modifier) {
    Canvas(modifier) {
        val path = Path().apply {
            moveTo(3.dp.toPx(), size.height * 0.65f)
            cubicTo(size.width * 0.23f, 0f, size.width * 0.54f, size.height, size.width - 3.dp.toPx(), size.height * 0.35f)
        }
        drawPath(path, Palette.brandBlue, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
    }
}

// Splash

/** The last page: Bovary and a welcome, for a moment, before the app opens. */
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
