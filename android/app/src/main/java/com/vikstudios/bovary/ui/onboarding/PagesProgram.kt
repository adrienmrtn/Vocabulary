package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.SmallCaps
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// Loading

/** What Bovary says she is doing, each with its drawing. */
private val loadingSteps = listOf(
    "Reading your answers" to "obj_letter", "Measuring your vocabulary" to "obj_magnifier",
    "Choosing your first words" to "obj_openbook", "Picking speeches and quotes for you" to "obj_bubble",
    "Planning your words of the day" to "obj_idea",
)

/**
 * A short wait between the questions and the program. Nothing is computed
 * here: a ring fills around Bovary, who thinks, and five steps are ticked;
 * then the button wakes up.
 */
@Composable
internal fun LoadingPage(next: () -> Unit) {
    val steps = loadingSteps
    var progress by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 50 small steps over about five seconds, with a tick as each line completes.
        for (tick in 1..50) {
            delay(100)
            progress = tick / 50f
            val finished = tick * steps.size / 50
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
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(ready, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
            label = "title", modifier = Modifier.padding(top = 30.dp).rise(0.1)) { isReady ->
            Text(tr(if (isReady) "Your program is ready" else "Building your program"), style = slab(24),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        }
        val label = tr("Progress")
        Box(Modifier.padding(top = 28.dp).size(230.dp).clearAndSetSemantics { contentDescription = "$label $percent %" },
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
                key(ready) { Mascot(104.dp, if (ready) "cheer" else "think") }
                Text("$percent%", style = hand(40), color = Palette.brandBlue, modifier = Modifier.offset(y = (-8).dp))
            }
        }
        Column(Modifier.padding(top = 24.dp).padding(horizontal = 6.dp).fillMaxWidth()) {
            steps.forEachIndexed { index, (step, icon) ->
                Row(Modifier.heightIn(min = 42.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepMark(index, done, progress)
                    FitImage(icon, Modifier.size(28.dp).graphicsLayer { alpha = if (index <= done) 1f else 0.35f })
                    Text(tr(step), style = sans(16), color = if (index < done) Palette.ink else Palette.muted)
                }
            }
        }
        }
        PrimaryButton("See my program", enabled = ready, haptic = false, onClick = next)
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

/** Words known in the test, and a score where harder words weigh more (0 to 30 for fifteen words). */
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
            WordTest.keys.forEachIndexed { weight, title ->
                val ticked = (answers[title] ?: emptyList()).count { it != WordTest.NONE }
                count += ticked
                score += ticked * (weight + 1)
            }
            return TestResult(count, score)
        }
    }
}

private val levels = listOf("Beginner", "Intermediate", "Advanced")

private class WeekDayPlan(val icon: String, val title: String, val detail: String)

/** The first week, day by day: what each day brings. */
private val firstWeek = listOf(
    WeekDayPlan("obj_openbook", "Your first word lesson", "A word, its meaning, its story"),
    WeekDayPlan("obj_bubble", "A great speech", "Who spoke, and the words that carried the crowd"),
    WeekDayPlan("obj_quill", "A famous quotation, explained", "Who said it, and why it lasted"),
    WeekDayPlan("obj_idea", "Your first game", "Play with the words you've met"),
    WeekDayPlan("obj_books", "Words from your topics", "Chosen from what you like"),
    WeekDayPlan("obj_magnifier", "Test yourself", "The words of the week, on cards"),
    WeekDayPlan("obj_trophy", "One week in a row", "Your first streak, and your first badge"),
)

/**
 * What the answers add up to: the program. The plan in three figures, the
 * level on a bar, the topics picked, the first week and the first words.
 */
@Composable
internal fun ProfilePage(next: () -> Unit) {
    val answers = remember { UserStore.state.onboarding }
    val name = remember { UserStore.state.displayName.trim() }
    val known = remember { TestResult.of(answers) }
    val level = known.level
    val topics = answers[FeedFilter.TOPICS_ANSWER].orEmpty()
    val focus = answers["Where does your vocabulary feel weakest?"].orEmpty()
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
            delay(400)
            phase = step
            Haptics.tap()
        }
    }
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.fillMaxWidth().rise(0.05), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Mascot(110.dp, "cheer")
                Text(if (name.isEmpty()) tr("Your program is ready!") else tr("Your program is ready, %@!", name),
                    style = slab(28).copy(lineHeight = 35.sp), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Text(tr("Built from your answers and your test. You can change it anytime."),
                    style = sans(16).copy(lineHeight = 22.sp), color = Palette.muted, textAlign = TextAlign.Center)
            }
            Section("Your plan", Modifier.reveal(phase >= 1)) {
                val weekly = WeeklyGoal.current
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val tile = Modifier.weight(1f).fillMaxHeight()
                    Metric("obj_flame", weekly.localized(), "words a week", tile)
                    Metric("obj_trophy", tr(levels[level]), "your level", tile)
                    Metric("obj_books", "+${(weekly * 52).localized()}", "words in a year", tile)
                }
            }
            ProfileHero(name, known, Modifier.reveal(phase >= 1))
            if (topics.isNotEmpty()) TopicChips(topics, Modifier.reveal(phase >= 2))
            if (focus.isNotEmpty()) FocusChips(focus, Modifier.reveal(phase >= 2))
            FirstWeek(Modifier.reveal(phase >= 3))
            FirstWords(firstWords, Modifier.reveal(phase >= 3))
        }
    }
}

/** A part of the program under its small capitals. */
@Composable
private fun Section(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallCaps(title, Modifier.semantics { heading() })
        content()
    }
}

/** One of the three figures of the plan. */
@Composable
private fun Metric(icon: String, value: String, label: String, modifier: Modifier) {
    Column(modifier.heightIn(min = 124.dp).clip(RoundedCornerShape(20.dp)).background(Palette.blueTint)
        .padding(horizontal = 6.dp, vertical = 14.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FitImage(icon, Modifier.height(34.dp))
        FitText(value, sans(19, FontWeight.Bold), Palette.ink)
        Text(tr(label), style = sans(12), color = Palette.muted, textAlign = TextAlign.Center)
    }
}

/** The first week as a timeline: a numbered disc and a line, one day per row. */
@Composable
private fun FirstWeek(modifier: Modifier) {
    Section("Your first week", modifier) {
        val shape = RoundedCornerShape(22.dp)
        Column(Modifier.fillMaxWidth().softShadow(14.dp, shape, 0.1f).background(Color.White, shape).padding(16.dp)) {
            firstWeek.forEachIndexed { day, plan ->
                val last = day == firstWeek.size - 1
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.drawBehind {
                    // The line down to the next day.
                    val center = if (layoutDirection == LayoutDirection.Rtl) size.width - 14.dp.toPx() else 14.dp.toPx()
                    if (!last) drawLine(Palette.blueTint, Offset(center, 28.dp.toPx()), Offset(center, size.height), 3.dp.toPx())
                }.padding(bottom = if (last) 0.dp else 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(if (day == 0) Palette.brandBlue else Palette.blueTint)
                        .clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        Text("${day + 1}", style = sans(13, FontWeight.Bold), color = if (day == 0) Color.White else Palette.brandBlue)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (day == 0) tr("Today") else tr("Day %@", "${day + 1}"), style = sans(12, FontWeight.Bold),
                            color = Palette.brandBlue)
                        Text(tr(plan.title), style = sans(16, FontWeight.Bold), color = Palette.ink)
                        Text(tr(plan.detail), style = sans(13), color = Palette.muted)
                    }
                    FitImage(plan.icon, Modifier.size(34.dp))
                }
            }
        }
    }
}

/** Where the member wants the right word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusChips(places: List<String>, modifier: Modifier) {
    Section("Where you'll improve", modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            places.forEach { place ->
                Text(tr(place), style = sans(14, FontWeight.Medium), color = Palette.ink,
                    modifier = Modifier.clip(CircleShape).background(Palette.mist).padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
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
        SmallCaps("YOUR LEVEL", size = 12, color = Palette.brandBlue)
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
        Text(tr("%@ of %@ test words known", "${known.count}", "${WordTest.cards.size}"), style = sans(15, FontWeight.Medium), color = Palette.ink,
            modifier = Modifier.padding(top = 8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicChips(topics: List<String>, modifier: Modifier) {
    Section("What you'll read about", modifier) {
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
    Section("Your first words", modifier) {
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
