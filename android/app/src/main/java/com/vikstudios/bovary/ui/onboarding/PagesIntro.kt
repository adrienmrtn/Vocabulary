package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.FlameView
import com.vikstudios.bovary.ui.components.IconTile
import com.vikstudios.bovary.ui.components.Mascot
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.OnboardingPage
import com.vikstudios.bovary.ui.components.PageDots
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.TapToContinue
import com.vikstudios.bovary.ui.components.WeekDays
import com.vikstudios.bovary.ui.components.WeekRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import java.text.NumberFormat
import kotlin.math.roundToInt

// Shared helpers of the onboarding pages.

/**
 * A sentence of which only the first `shown` words can be seen. The others
 * already hold their place, so nothing moves while it is written out.
 */
internal fun written(words: List<String>, shown: Int, color: Color = Palette.ink): AnnotatedString =
    buildAnnotatedString {
        words.forEachIndexed { index, word ->
            withStyle(SpanStyle(color = if (index < shown) color else Color.Transparent)) { append("$word ") }
        }
    }

internal fun split(sentence: String): List<String> = sentence.split(" ").filter { it.isNotEmpty() }

/** A number in the app's language, with its grouping. */
internal fun formatted(number: Int): String = NumberFormat.getIntegerInstance(Translations.language.locale).format(number)

/** The whole page answers a tap (pages that play themselves). */
internal fun Modifier.tapAnywhere(onTap: () -> Unit): Modifier =
    this.clickable(interactionSource = MutableInteractionSource(), indication = null, onClick = onTap)

/** The weekly goal: any number of words from 10 to 50, chosen on a slider. */
object WeeklyGoal {
    const val QUESTION = "How many words do you want to learn per week?"
    val range = 10..50
    const val STANDARD = 30

    /** What the member chose, or the standard goal before they have. */
    val current: Int
        get() {
            val answer = UserStore.state.onboarding[QUESTION]?.firstOrNull() ?: ""
            val number = answer.takeWhile { it.isDigit() }.toIntOrNull() ?: return STANDARD
            return number.coerceIn(range)
        }
}

// Launch

/** What the app opens on, the very first time: its icon, then its name. */
@Composable
internal fun LaunchSplash() {
    Box(Modifier.fillMaxSize().background(Palette.cream).clearAndSetSemantics { contentDescription = "Bovary" },
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            IconTile(0, 0, Modifier.size(132.dp).pop(0.15).softShadow(24.dp, RoundedCornerShape(30.dp), 0.3f))
            Text("Bovary", style = serif(44), color = Palette.ink, modifier = Modifier.rise(0.55))
        }
    }
}

// Welcome

/** The first page: words of the day dealt one after the other. */
@Composable
internal fun WelcomePage(next: () -> Unit) {
    val words = remember { Catalog.showcase }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // The cards turn in silence: a tick every two seconds would never end.
        if (words.size <= 1) return@LaunchedEffect
        while (true) {
            delay(2300)
            step++
        }
    }
    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        bottom = OnboardingLayout.bottom), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(300.dp).clearAndSetSemantics {}, contentAlignment = Alignment.TopCenter) {
            val count = maxOf(words.size, 1)
            // Drawn from the back to the front.
            val order = words.indices.sortedByDescending { ((it - step) % count + count) % count }
            for (index in order) {
                val spot = ((index - step) % count + count) % count
                val gone = words.size > 3 && spot == words.size - 1
                val depth = minOf(spot, 3)
                val spring = spring<Float>(dampingRatio = 0.76f, stiffness = 120f)
                val scale by animateFloatAsState(if (gone) 1f else 1f - depth * 0.07f, spring, label = "s")
                val x by animateFloatAsState(if (gone) -460f else 0f, spring, label = "x")
                val y by animateFloatAsState(if (gone) -70f else depth * 20f, spring, label = "y")
                val turn by animateFloatAsState(
                    if (gone) -14f else when (depth) { 1 -> 2.5f; 2 -> -2.5f; else -> 0f }, spring, label = "r")
                val alpha by animateFloatAsState(if (gone || spot > 2) 0f else 1f, spring, label = "a")
                val density = LocalDensity.current.density
                DayCard(words[index], Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = x * density
                    translationY = y * density
                    rotationZ = turn
                    this.alpha = alpha.coerceIn(0f, 1f)
                })
            }
        }
        Text(tr("One word a day."), style = serif(40), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 34.dp).rise(0.2))
        Text(tr("Discover the richness of your language at last"), style = serif(20, bold = false),
            color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp).padding(top = 10.dp).rise(0.3))
        Spacer(Modifier.weight(1f))
        PrimaryButton("Get started", Modifier.rise(0.45), haptic = false, onClick = next)
    }
}

@Composable
private fun DayCard(word: Word, modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.fillMaxWidth().height(250.dp).softShadow(16.dp, shape, 0.1f).clip(shape).background(Color.White)
            .border(1.5.dp, Palette.line, shape).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        Text(tr("WORD OF THE DAY"), style = sans(11, FontWeight.Bold).copy(letterSpacing = 1.5.sp), color = Palette.brandBlue)
        Text(word.text, style = serif(40), color = Palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (word.pronunciation.isNotEmpty()) {
            Text(tr("/%@/", word.pronunciation), style = sans(14), color = Palette.muted)
        }
        Text(word.definition, style = serif(19, bold = false), color = Palette.ink, textAlign = TextAlign.Center,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

private val Double.sp get() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)

// Language

/** Which language the member wants to enrich. Choosing one switches the catalogue and the interface straight away. */
@Composable
internal fun LanguagePage(next: () -> Unit) {
    val current = Translations.language
    val list = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(AppLanguage.entries.indexOf(current) - 2, 0))
    // Arabic and Hebrew would mirror the page under the finger.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
            bottom = OnboardingLayout.bottom)) {
            Box(Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 12.dp).padding(top = 4.dp),
                contentAlignment = Alignment.Center) {
                Text(tr("Which language do you want to enrich?"), style = serif(28), color = Palette.ink,
                    textAlign = TextAlign.Center, maxLines = 3)
            }
            Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.TopCenter) {
                Text(tr("Your words and the app will be in this language."), style = sans(15), color = Palette.ink,
                    textAlign = TextAlign.Center, maxLines = 2)
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f).rise(0.1), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(AppLanguage.entries) { _, language ->
                    val on = current == language
                    ChoicePill(language.displayName, Modifier.semantics { selected = on }.pressable {
                        Haptics.select()
                        LanguageStore.choose(language)
                    }, emoji = language.flag, fill = if (on) Palette.blueTint else Color.White,
                        stroke = if (on) Palette.brandBlue else Palette.line,
                        strokeWidth = if (on) 2.dp else 1.5.dp) { ChoiceMark(on) }
                }
            }
            PrimaryButton("Continue", Modifier.padding(top = 8.dp), haptic = false, onClick = next)
        }
    }
}

// Questions

/** A question and its answers. An answer is always needed, and it is always confirmed with the button. */
@Composable
internal fun ChoicePage(
    title: String,
    subtitle: String?,
    options: List<String>,
    multiple: Boolean,
    exclusiveLast: Boolean,
    selection: Set<Int>,
    onSelection: (Set<Int>) -> Unit,
    next: () -> Unit,
) {
    OnboardingPage(cta = "Continue", next = next, title = tr(title), subtitle = subtitle?.let { tr(it) },
        mascot = 64.dp, enabled = selection.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEachIndexed { index, option ->
                val on = index in selection
                // The rise sits outside the pill, which clips its ripple to its shape.
                Box(Modifier.rise(0.14 + index * 0.05)) { ChoicePill(
                    tr(option),
                    Modifier.semantics { selected = on }.pressable {
                        Haptics.select()
                        val none = if (exclusiveLast) options.size - 1 else -1
                        onSelection(
                            if (!multiple || index == none) {
                                if (on && multiple) emptySet() else setOf(index)
                            } else {
                                val set = selection - none
                                if (on) set - index else set + index
                            }
                        )
                    },
                    hint = OnboardingStep.hints[option]?.let { tr(it) },
                    fill = if (on) Palette.blueTint else Color.White,
                    stroke = if (on) Palette.brandBlue else Palette.line,
                    strokeWidth = if (on) 2.dp else 1.5.dp,
                ) { ChoiceMark(on, multiple) } }
            }
        }
    }
}

// Name

@Composable
internal fun NamePage(name: String, setName: (String) -> Unit, valid: Boolean, next: () -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Once the page has settled, so the keyboard does not fight the transition.
        delay(550)
        runCatching { focus.requestFocus() }
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("What do you want to be called?"),
        subtitle = tr("Your first name is all I need."), enabled = valid) {
        val shape = RoundedCornerShape(20.dp)
        BasicTextField(
            value = name,
            onValueChange = setName,
            singleLine = true,
            textStyle = serif(22, bold = false).copy(color = Palette.ink, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(Palette.brandBlue),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false,
                imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (valid) next() }),
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .rise(0.15),
            decorationBox = { field ->
                Box(Modifier.fillMaxSize().clip(shape).background(Color.White)
                    .border(if (focused) 2.dp else 1.5.dp, if (focused) Palette.brandBlue else Palette.line, shape)
                    .padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    if (name.isEmpty()) {
                        Text(tr("Your name"), style = serif(22, bold = false), color = Palette.muted.copy(alpha = 0.6f))
                    }
                    field()
                }
            },
        )
    }
}

// Hello

/**
 * Right after the name: Bovary greets the member by it and says, one word at a
 * time, what she is here for. A tap finishes the writing at once.
 */
@Composable
internal fun HelloPage(next: () -> Unit) {
    val name = remember { UserStore.state.displayName }
    val words = remember { split(tr("Every day, I teach you new words, so that you grow more eloquent and truly understand your language.")) }
    var shown by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1000)
        for (index in words.indices) {
            if (finished) break
            shown = index + 1
            if (index % 3 == 0) Haptics.select()
            delay(100)
        }
        finished = true
    }
    Box(Modifier.fillMaxSize().tapAnywhere {
        if (!finished) {
            finished = true
            shown = words.size
        }
    }) {
        OnboardingPage(cta = "Let's get acquainted", next = next, centered = true) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Mascot(148.dp)
                Bubble(Modifier.rise(0.3)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (name.isEmpty()) tr("Delighted. I'm Bovary.") else tr("Delighted, %@. I'm Bovary.", name),
                            style = serif(28), color = Palette.ink, textAlign = TextAlign.Center)
                        Text(written(words, shown), style = serif(20, bold = false), textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { contentDescription = words.joinToString(" ") })
                    }
                }
            }
        }
    }
}

// Weekly goal

/** How many words a week. The number follows the slider as it moves. */
@Composable
internal fun WeeklyGoalPage(weekly: Int, setWeekly: (Int) -> Unit, next: () -> Unit) {
    OnboardingPage(cta = "Continue", next = next, title = tr(WeeklyGoal.QUESTION),
        subtitle = tr("Even ten words a week add up."), mascot = 64.dp) {
        Box(Modifier.padding(top = 8.dp).rise(0.15).glassPanel()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(weekly, transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                    label = "weekly") { value ->
                    Text("$value", style = serif(76), color = Palette.brandBlue)
                }
                Text(tr("words\na week").replace("\n", " "), style = sans(16, FontWeight.Medium), color = Palette.muted)
                GlassSlider(weekly, WeeklyGoal.range, setWeekly, Modifier.padding(top = 22.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 8.dp).clearAndSetSemantics {}) {
                    Text("${WeeklyGoal.range.first}", style = sans(13, FontWeight.SemiBold), color = Palette.muted)
                    Spacer(Modifier.weight(1f))
                    Text("${WeeklyGoal.range.last}", style = sans(13, FontWeight.SemiBold), color = Palette.muted)
                }
            }
        }
    }
}

/** Frosted glass over two soft lights, so there is something for it to blur. */
private fun Modifier.glassPanel(): Modifier = this
    .softShadow(20.dp, RoundedCornerShape(32.dp), 0.08f)
    .clip(RoundedCornerShape(32.dp))
    .background(Palette.cream)
    .drawBehind {
        val blue = Offset(size.width / 2 - 96.dp.toPx(), size.height / 2 - 34.dp.toPx())
        val orange = Offset(size.width / 2 + 104.dp.toPx(), size.height / 2 + 44.dp.toPx())
        drawCircle(Brush.radialGradient(listOf(Palette.brandBlue.copy(alpha = 0.42f), Color.Transparent), blue,
            141.dp.toPx()), 141.dp.toPx(), blue)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFF9E6B).copy(alpha = 0.5f), Color.Transparent), orange,
            131.dp.toPx()), 131.dp.toPx(), orange)
        drawRect(Color.White.copy(alpha = 0.55f))
    }
    .border(1.5.dp, Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0.25f))), RoundedCornerShape(32.dp))

/**
 * A slider for whole numbers. The thumb follows the finger exactly, from left
 * to right in every language; the value is the nearest number, with a tick
 * each time it changes.
 */
@Composable
private fun GlassSlider(value: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier) {
    val span = (range.last - range.first).coerceAtLeast(1)
    fun place(number: Int) = (number - range.first).toFloat() / span
    var position by remember { mutableFloatStateOf(place(value)) }
    var dragging by remember { mutableStateOf(false) }
    val shown by animateFloatAsState(position, spring(dampingRatio = 0.86f, stiffness = 1500f), label = "thumb")
    val thumbScale by animateFloatAsState(if (dragging) 1.08f else 1f, label = "scale")
    val thumb = 52.dp
    val inset = 6.dp
    val label = tr(WeeklyGoal.QUESTION)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                .height(64.dp)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), span / 5 - 1)
                    setProgress { target ->
                        val number = (((target - range.first) / 5f).roundToInt() * 5 + range.first).coerceIn(range)
                        onChange(number)
                        position = place(number)
                        true
                    }
                }
                .pointerInput(range) {
                    val thumbPx = thumb.toPx()
                    val insetPx = inset.toPx()
                    fun pick(x: Float) {
                        val travel = (size.width - thumbPx - insetPx * 2).coerceAtLeast(1f)
                        val spot = ((x - insetPx - thumbPx / 2) / travel).coerceIn(0f, 1f)
                        position = spot
                        val number = range.first + (spot * span).roundToInt()
                        if (number != value) {
                            onChange(number)
                            Haptics.select()
                        }
                    }
                    detectDragGestures(
                        onDragStart = { dragging = true; pick(it.x) },
                        onDragEnd = { dragging = false; position = place(currentValue(range, position, span)) },
                        onDragCancel = { dragging = false },
                    ) { change, _ -> pick(change.position.x) }
                }
                .pointerInput(range) {
                    detectTapGestures { offset ->
                        val thumbPx = thumb.toPx()
                        val insetPx = inset.toPx()
                        val travel = (size.width - thumbPx - insetPx * 2).coerceAtLeast(1f)
                        val spot = ((offset.x - insetPx - thumbPx / 2) / travel).coerceIn(0f, 1f)
                        val number = range.first + (spot * span).roundToInt()
                        if (number != value) Haptics.select()
                        onChange(number)
                        position = place(number)
                    }
                },
        ) {
            val travel = (maxWidth - thumb - inset * 2).coerceAtLeast(1.dp)
            val x = inset + travel * shown
            val shape = CircleShape
            Box(Modifier.fillMaxSize().clip(shape).background(Color.White.copy(alpha = 0.55f))
                .border(1.5.dp, Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.3f))), shape))
            Box(Modifier.width(x + thumb + inset).fillMaxHeight()
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF7FAAFF), Palette.brandBlue))))
            Box(
                Modifier
                    .offset(x = x, y = (64.dp - thumb) / 2)
                    .size(thumb)
                    .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
                    .softShadow(if (dragging) 10.dp else 6.dp, CircleShape, 0.22f)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Palette.blueTint))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.CompareArrows, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun currentValue(range: IntRange, position: Float, span: Int) = range.first + (position * span).roundToInt()

// A year of words

/** Turns the weekly goal into a week, a month and a year; then the year counts up. */
@Composable
internal fun YearPage(next: () -> Unit) {
    val weekly = remember { WeeklyGoal.current }
    val total = weekly * 52
    val month = (total / 12.0).roundToInt()
    val daily = weekly / 7.0
    val perDay = if (daily < 2) tr("more than one new word") else tr("about %@ new words", "${daily.roundToInt()}")
    var phase by remember { mutableIntStateOf(0) }
    var counted by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (step in 1..3) {
            delay(if (step == 1) 500 else 450)
            phase = step
            Haptics.tap()
        }
        for (tick in 1..24) {
            delay(45)
            counted = total * tick / 24
            if (tick % 6 == 0) Haptics.select()
        }
        delay(250)
        Haptics.success()
        phase = 4
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("With me, in a year..."),
        subtitle = tr("At your own pace, never forced."), mascot = 64.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YearRow("This week", weekly, Modifier.reveal(phase >= 1))
            YearRow("In a month", month, Modifier.reveal(phase >= 2))
            val shape = RoundedCornerShape(26.dp)
            Column(
                Modifier.reveal(phase >= 3).fillMaxWidth().softShadow(14.dp, shape, 0.2f).clip(shape)
                    .background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.deepBlue)))
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .clearAndSetSemantics { contentDescription = "${tr("In a year")}, ${formatted(total)} ${tr("more words")}" },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(tr("In a year"), style = sans(17, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.85f))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(formatted(counted), style = serif(64), color = Color.White, maxLines = 1)
                    Text(tr("more words"), style = sans(17, FontWeight.Medium), color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2, modifier = Modifier.padding(bottom = 12.dp))
                }
            }
            Text(tr("That's %@ every day, with your goal of %@ words a week.", perDay, "$weekly"), style = sans(15),
                color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp).padding(top = 6.dp).reveal(phase >= 4))
        }
    }
}

@Composable
private fun YearRow(label: String, value: Int, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(72.dp).card(22.dp).padding(horizontal = 20.dp)
        .semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr(label), style = sans(17, FontWeight.Medium), color = Palette.ink, maxLines = 1, modifier = Modifier.weight(1f))
        Text(formatted(value), style = serif(34), color = Palette.ink)
        Text(tr("words"), style = sans(15), color = Palette.muted)
    }
}

// The word of the day, card by card

/**
 * What a day with Bovary holds, shown on today's featured word: the word, its
 * story, a quotation from a book when there is one, and how it is used.
 */
@Composable
internal fun DailyPage(next: () -> Unit) {
    val word = remember { Catalog.featured }
    val cards = remember {
        buildList {
            add("word")
            if (word.origin.isNotEmpty()) add("story")
            if (!word.quote.isNullOrEmpty()) add("quote")
            add("use")
        }
    }
    var index by remember { mutableIntStateOf(0) }
    val title = when (cards[index]) {
        "word" -> "Here is your word of the day."
        "story" -> "And the story it tells."
        "quote" -> "In the words of great authors."
        else -> "And how to make it yours."
    }
    val cta = if (index == cards.size - 1) "All that, every day?" else if (index == 0) "And that's not all" else "What else?"
    OnboardingPage(cta = cta, next = {
        if (index + 1 < cards.size) {
            Haptics.page()
            index++
        } else {
            next()
        }
    }, title = tr(title), mascot = 64.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().height(324.dp).rise(0.15), contentAlignment = Alignment.TopCenter) {
                val density = LocalDensity.current.density
                for (item in cards.indices.reversed()) {
                    val gone = item < index
                    val depth = (item - index).coerceIn(0, 2)
                    val spring = spring<Float>(dampingRatio = 0.82f, stiffness = 140f)
                    val scale by animateFloatAsState(if (gone) 1f else 1f - depth * 0.05f, spring, label = "s")
                    val x by animateFloatAsState(if (gone) -460f else 0f, spring, label = "x")
                    val y by animateFloatAsState(if (gone) -40f else depth * 12f, spring, label = "y")
                    val turn by animateFloatAsState(if (gone) -12f else 0f, spring, label = "r")
                    val alpha by animateFloatAsState(if (gone || item - index > 2) 0f else 1f, spring, label = "a")
                    val shape = RoundedCornerShape(26.dp)
                    Box(
                        Modifier
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                scaleX = scale
                                scaleY = scale
                                translationX = x * density
                                translationY = y * density
                                rotationZ = turn
                                this.alpha = alpha.coerceIn(0f, 1f)
                            }
                            .fillMaxWidth()
                            .height(300.dp)
                            .softShadow(12.dp, shape, 0.07f)
                            .clip(shape)
                            .background(Color.White)
                            .border(1.5.dp, Palette.line, shape)
                            .padding(22.dp)
                            .then(if (item != index) Modifier.clearAndSetSemantics {} else Modifier),
                    ) {
                        // The cards underneath are blank until their turn comes.
                        if (item <= index) Face(cards[item], word)
                    }
                }
            }
            PageDots(cards.size, index)
        }
    }
}

@Composable
private fun Face(card: String, word: Word) {
    Column(Modifier.fillMaxSize()) {
        when (card) {
            "word" -> {
                CardLabel("Word of the day")
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(word.headword, style = serif(40), color = Palette.ink, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(word.partOfSpeech, style = serif(17, bold = false), color = Palette.muted, maxLines = 1,
                        modifier = Modifier.padding(bottom = 6.dp))
                }
                if (word.pronunciation.isNotEmpty()) {
                    Text("/${word.pronunciation}/", style = sans(14), color = Palette.muted, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(Palette.line))
                Text(word.meaning, style = sans(18), color = Palette.ink, overflow = TextOverflow.Ellipsis)
            }
            "story" -> {
                CardLabel("Its story")
                Text(word.headword, style = serif(26), color = Palette.ink, maxLines = 1, modifier = Modifier.padding(top = 10.dp))
                Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(Palette.line))
                Text(word.origin, style = serif(21, bold = false), color = Palette.ink, overflow = TextOverflow.Ellipsis)
            }
            "quote" -> {
                CardLabel("In literature")
                Icon(Icons.Filled.FormatQuote, null, tint = Palette.brandBlue.copy(alpha = 0.35f),
                    modifier = Modifier.padding(top = 12.dp).size(24.dp))
                Text(word.quote ?: "", style = serif(20, bold = false), color = Palette.ink, maxLines = 6,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                if (!word.quoteSource.isNullOrEmpty()) {
                    Text(word.quoteSource, style = sans(14), color = Palette.muted, maxLines = 2,
                        modifier = Modifier.padding(top = 10.dp))
                }
            }
            else -> {
                CardLabel("In a sentence")
                Text(word.example, style = serif(20, bold = false), color = Palette.ink, maxLines = 5,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                if (word.synonyms.isNotEmpty()) {
                    Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(Palette.line))
                    Text(tr("Synonyms"), style = sans(13, FontWeight.Medium), color = Palette.muted)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        word.synonyms.take(3).forEach { synonym ->
                            Text(synonym, style = sans(13, FontWeight.Medium), color = Palette.synonymText, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).clip(CircleShape).background(Palette.blueTint)
                                    .padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

// Streak

/**
 * The streak page plays itself: the flame, the title and the week arrive one
 * after the other, then the first day unlocks and the flame catches. Only then
 * does "Tap to continue" appear.
 */
@Composable
internal fun StreakPage(next: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }
    val finished = phase >= 5
    LaunchedEffect(Unit) {
        listOf(200L, 600L, 600L, 900L, 1100L).forEachIndexed { step, wait ->
            delay(wait)
            phase = step + 1
            if (step + 1 == 4) Haptics.success() else Haptics.tap()
        }
    }
    Column(
        Modifier.fillMaxSize().tapAnywhere { if (finished) next() }
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            FlameView(1, lit = phase >= 4, modifier = Modifier.size(200.dp).reveal(phase >= 1))
            Text(tr("Create a consistent daily learning routine"), style = serif(28), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.reveal(phase >= 2))
            Column(Modifier.reveal(phase >= 3).card().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WeekRow(if (phase >= 4) WeekDays.firstDay else WeekDays.notStarted, Modifier.fillMaxWidth())
                Text(tr("Build a streak, one day at a time"), style = sans(14), color = Palette.ink)
            }
        }
        Spacer(Modifier.weight(1f))
        TapToContinue(finished, next)
    }
}

