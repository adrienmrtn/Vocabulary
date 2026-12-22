package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.WeekDays
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// Weekly goal

/**
 * How many words a week: a big handwritten number in a mint disc, with a
 * button on each side and a slider under it.
 */
@Composable
internal fun WeeklyGoalPage(weekly: Int, setWeekly: (Int) -> Unit, next: () -> Unit) {
    fun change(step: Int) {
        val number = (weekly + step).coerceIn(WeeklyGoal.range)
        if (number == weekly) return
        Haptics.select()
        setWeekly(number)
    }
    OnboardingPage(cta = "Continue", next = next, title = tr(WeeklyGoal.QUESTION),
        subtitle = tr("Even ten words a week add up.")) {
        Column(Modifier.fillMaxWidth().rise(0.15), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                RoundStep(Icons.Filled.Remove, "Fewer words") { change(-5) }
                Column(Modifier.weight(1f, fill = false).widthIn(max = 190.dp).aspectRatio(1f).clip(CircleShape).background(Palette.blueTint),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    AnimatedContent(weekly, transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                        label = "weekly") { value ->
                        Text("$value", style = hand(92), color = Palette.brandBlue)
                    }
                    FitText(tr("words\na week").replace("\n", " "), sans(16, FontWeight.Bold), Palette.deepTeal,
                        Modifier.offset(y = (-10).dp).padding(horizontal = 12.dp), smallest = 0.7f)
                }
                RoundStep(Icons.Filled.Add, "More words") { change(5) }
            }
            GoalSlider(weekly, WeeklyGoal.range, tr(WeeklyGoal.QUESTION), setWeekly,
                Modifier.padding(horizontal = 14.dp).padding(top = 34.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 4.dp).clearAndSetSemantics {}) {
                Text("${WeeklyGoal.range.first} · ${tr("relaxed")}", style = sans(14), color = Palette.muted)
                Spacer(Modifier.weight(1f))
                Text("${WeeklyGoal.range.last} · ${tr("intense")}", style = sans(14), color = Palette.muted)
            }
        }
    }
}

/** A round white button with a sign, to step a number up or down. */
@Composable
private fun RoundStep(icon: ImageVector, label: String, action: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(52.dp).semantics { contentDescription = text }.clip(CircleShape).background(Color.White)
        .border(2.dp, Palette.line, CircleShape).pressable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Palette.deepTeal, modifier = Modifier.size(22.dp))
    }
}

/**
 * A slider for whole numbers: a teal bar and a white knob ringed in deep
 * teal. The knob follows the finger; the value is the nearest number, with a
 * tick each time it changes. Left to right in every language.
 */
@Composable
internal fun GoalSlider(value: Int, range: IntRange, label: String, onChange: (Int) -> Unit, modifier: Modifier) {
    val span = (range.last - range.first).coerceAtLeast(1)
    val fraction by animateFloatAsState((value - range.first).toFloat() / span,
        spring(dampingRatio = 0.85f, stiffness = 1200f), label = "knob")
    var dragging by remember { mutableStateOf(false) }
    val knobScale by animateFloatAsState(if (dragging) 1.15f else 1f, spring(dampingRatio = 0.7f), label = "scale")
    val knob = 28.dp
    // Read by the gestures, which outlive a recomposition.
    val latest by rememberUpdatedState(value)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                // Taller than the knob: 48 dp to touch.
                .height(48.dp)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), span / 5 - 1)
                    setProgress { target ->
                        onChange((((target - range.first) / 5f).roundToInt() * 5 + range.first).coerceIn(range))
                        true
                    }
                }
                .pointerInput(range) {
                    fun pick(x: Float) {
                        val spot = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val number = range.first + (spot * span).roundToInt()
                        if (number != latest) {
                            onChange(number)
                            Haptics.select()
                        }
                    }
                    detectDragGestures(
                        onDragStart = { dragging = true; pick(it.x) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ -> pick(change.position.x) }
                }
                .pointerInput(range) { detectTapGestures { offset ->
                    val number = range.first + ((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * span).roundToInt()
                    if (number != latest) {
                        onChange(number)
                        Haptics.select()
                    }
                } },
            contentAlignment = Alignment.CenterStart,
        ) {
            val width = maxWidth
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Palette.line))
            Box(Modifier.width(maxOf(10.dp, width * fraction)).height(10.dp).clip(CircleShape).background(Palette.brandBlue))
            Box(Modifier.offset(x = width * fraction - knob / 2).size(knob)
                .graphicsLayer { scaleX = knobScale; scaleY = knobScale }
                .clip(CircleShape).background(Color.White).border(3.dp, Palette.deepTeal, CircleShape))
        }
    }
}

// A year of words

/**
 * Turns the weekly goal into a line through time: today, a week, a month,
 * six months, then the year in pink handwriting. The stops light up one
 * after the other, and Bovary looks on.
 */
@Composable
internal fun YearPage(next: () -> Unit) {
    val weekly = remember { WeeklyGoal.current }
    val total = weekly * 52
    val month = (total / 12.0).roundToInt()
    val daily = weekly / 7.0
    val perDay = if (daily < 2) tr("more than one new word") else tr("about %@ new words", "${daily.roundToInt()}")
    val stops = listOf("Today" to 0, "This week" to weekly, "In a month" to month, "In six months" to weekly * 26,
        "In a year" to total)
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (step in 1..stops.size + 1) {
            delay(if (step == 1) 400 else 350)
            phase = step
            if (step == stops.size) Haptics.success() else Haptics.tap()
        }
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("With me, in a year..."),
        subtitle = tr("At your own pace, never forced.")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(start = 6.dp)) {
                    stops.forEachIndexed { index, (label, value) ->
                        YearStop(label, value, first = index == 0, last = index == stops.size - 1,
                            Modifier.reveal(phase > index))
                    }
                }
                Mascot(96.dp, "explore", Modifier.align(Alignment.TopEnd).padding(top = 70.dp).offset(x = 4.dp))
            }
            Text(tr("That's %@ every day, with your goal of %@ words a week.", perDay, "$weekly"),
                style = sans(15).copy(lineHeight = 20.sp), color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).reveal(phase > stops.size))
        }
    }
}

@Composable
private fun YearStop(label: String, value: Int, first: Boolean, last: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().height(if (last) 96.dp else 74.dp)
            .drawBehind {
                if (!last) {
                    // The line down to the next stop.
                    drawRect(Palette.brandBlue, Offset(21.dp.toPx(), size.height / 2), Size(4.dp.toPx(), size.height))
                }
            }
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
            if (last) {
                Box(Modifier.size(68.dp).border(6.dp, Color(0xFFFFE6F2), CircleShape))
            }
            Box(Modifier.size(if (last) 56.dp else 46.dp).clip(CircleShape)
                .background(if (last) Palette.accentPink else if (first) Palette.blueTint else Palette.brandBlue),
                contentAlignment = Alignment.Center) {
                Icon(if (last) Icons.Filled.Star else Icons.Filled.Check, null,
                    tint = if (first) Palette.deepTeal else Color.White, modifier = Modifier.size(if (last) 26.dp else 20.dp))
            }
        }
        Column {
            Text(tr(label), style = sans(14, FontWeight.Bold), color = Palette.muted)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(value.localized(), style = if (last) hand(52) else slab(24, FontWeight.ExtraBold),
                    color = if (last) Palette.accentPink else Palette.ink, maxLines = 1,
                    modifier = Modifier.alignByBaseline())
                Text(tr("words"), style = sans(15, FontWeight.Medium), color = Palette.muted,
                    modifier = Modifier.alignByBaseline())
            }
        }
    }
}

// Streak

/**
 * The streak page plays itself: the flame, the title, then
 * the week, whose first day catches fire. Only then does the button appear.
 */
@Composable
internal fun StreakPage(next: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }
    val finished = phase >= 5
    val days = remember { WeekDays.firstDay.map { it.label } }
    val name = remember { UserStore.state.displayName.trim() }
    LaunchedEffect(Unit) {
        listOf(200L, 600L, 600L, 900L, 1100L).forEachIndexed { step, wait ->
            delay(wait)
            phase = step + 1
            if (step + 1 == 4) Haptics.success() else Haptics.tap()
        }
    }
    val lit = phase >= 4
    val footer by animateFloatAsState(if (finished) 1f else 0f, tween(300), label = "footer")
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally) {
            // The flame, as a picture in a rounded frame.
            FitImage("obj_flame", Modifier.padding(top = OnboardingLayout.top).reveal(phase >= 1).fillMaxWidth()
                .height(260.dp).background(Palette.brandBlue.copy(alpha = 0.1f), RoundedCornerShape(28.dp)).padding(28.dp).clearAndSetSemantics {})
            Text(if (name.isEmpty()) tr("Your learning starts today") else tr("%@, your learning starts today", name), style = slab(30).copy(lineHeight = 37.sp),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 22.dp).reveal(phase >= 2))
            Column(Modifier.padding(top = 22.dp).reveal(phase >= 3).fillMaxWidth()
                .background(Palette.mist, RoundedCornerShape(20.dp))
                .padding(horizontal = 10.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    days.forEachIndexed { index, label ->
                        val on = index == 0 && lit
                        val scale by animateFloatAsState(if (on) 1.08f else 1f, spring(dampingRatio = 0.45f), label = "day")
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(38.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
                                .background(if (on) Palette.brandBlue else Color.White), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.LocalFireDepartment, null, tint = if (on) Color.White else Palette.lip,
                                    modifier = Modifier.size(20.dp))
                            }
                            Text(label, style = sans(13, FontWeight.Bold), color = if (index == 0) Palette.ink else Palette.muted,
                                maxLines = 1)
                        }
                    }
                }
                Text(tr("One lesson a day, and the flame keeps burning."), style = sans(15, FontWeight.SemiBold), color = Palette.blueDark,
                    textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(OnboardingLayout.gap))
        }
        Box(Modifier.graphicsLayer { alpha = footer }) {
            OnboardingFooter("Continue", enabled = finished, onClick = { if (finished) next() })
        }
    }
}
