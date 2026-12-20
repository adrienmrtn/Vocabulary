package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.AcquisitionSource
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Fonts
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.WeekDays
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.HandText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.MascotDisc
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.Slate
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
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

/** The pink of the highlighter strokes under a word. */
internal val Highlighter = Color(0xFFFFC2DF)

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

// Welcome

/**
 * The first page: Bovary sets off with her book, the name, the promise, and
 * two ways in: start the onboarding, or log in to an account made before.
 * The mint wash behind it is drawn by OnboardingView, up to the top of the screen.
 */
@Composable
internal fun WelcomePage(next: () -> Unit, login: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        bottom = OnboardingLayout.bottom), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.heightIn(min = 8.dp).weight(1f))
        Image(painterResource(R.drawable.mascot_explore), null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(300.dp, 288.dp).rise(0.05))
        Box(Modifier.offset(y = (-10).dp).size(220.dp, 16.dp).clip(CircleShape)
            .background(Palette.deepTeal.copy(alpha = 0.08f)))
        Text("Bovary", style = slab(56, FontWeight.ExtraBold), color = Palette.ink,
            modifier = Modifier.padding(top = 16.dp).rise(0.15))
        Text(buildAnnotatedString {
            append(tr("Your path"))
            append("\n")
            withStyle(SpanStyle(color = Palette.brandBlue)) { append(tr("to a richer vocabulary.")) }
        }, style = sans(25, FontWeight.Bold).copy(lineHeight = 32.sp), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp).rise(0.25))
        Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
        PrimaryButton("Get started", Modifier.rise(0.4), haptic = false, onClick = next)
        Box(Modifier.padding(top = 8.dp).rise(0.45).fillMaxWidth().height(48.dp).clip(CircleShape)
            .pressable { Haptics.tap(); login() }, contentAlignment = Alignment.Center) {
            Text(tr("Log in"), style = sans(16, FontWeight.Bold), color = Palette.ink)
        }
    }
}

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
            // The title and the line under it each keep a fixed place, outside the
            // list: a new language changes their length, and nothing else moves.
            Box(Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 12.dp).padding(top = 4.dp),
                contentAlignment = Alignment.Center) {
                FitText(tr("Which language do you want to enrich?"), serif(28), Palette.ink, maxLines = 3,
                    textAlign = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.TopCenter) {
                FitText(tr("Your words and the app will be in this language."), sans(15), Palette.ink, smallest = 0.7f,
                    maxLines = 2, textAlign = TextAlign.Center)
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

/** Bovary peeks in on these questions. */
private val peeking = setOf("How old are you?", "Which option represents you best?", "What's your vocabulary level?")

/** The picture of each topic offered. */
private val topicImages = mapOf(
    "Emotions" to "iso_emotions", "Literature" to "iso_literature", "Nature" to "iso_nature",
    "Science" to "iso_science", "Travel" to "iso_travel", "Business" to "iso_business",
    "Society" to "iso_society",
)

/**
 * A question and its answers. An answer is always needed, and it is always
 * confirmed with the button. Some questions take a layout of their own: a
 * grid of chips for where the member heard of Bovary, picture tiles for the
 * topics, and word cards for the test.
 */
@Composable
internal fun ChoicePage(
    title: String,
    subtitle: String?,
    options: List<String>,
    multiple: Boolean,
    /** The last option means "none of the above": choosing it clears the others. */
    exclusiveLast: Boolean,
    selection: Set<Int>,
    onSelection: (Set<Int>) -> Unit,
    next: () -> Unit,
) {
    // Read through states: a tap handled by a card drawn before the last
    // change must still add to what is ticked now, not to what was ticked then.
    val ticked by rememberUpdatedState(selection)
    val select by rememberUpdatedState(onSelection)
    fun toggle(index: Int) {
        Haptics.select()
        val current = ticked
        val on = index in current
        val none = if (exclusiveLast) options.size - 1 else -1
        select(
            if (!multiple || index == none) {
                if (on && multiple) emptySet() else setOf(index)
            } else {
                val set = current - none
                if (on) set - index else set + index
            }
        )
    }
    if (exclusiveLast) {
        TestPage(title, subtitle, options, selection, { toggle(it) }, next)
        return
    }
    val isSource = title == AcquisitionSource.QUESTION
    val isTopics = options.all { topicImages[it] != null }
    OnboardingPage(cta = "Continue", next = next, title = tr(title), subtitle = subtitle?.let { tr(it) },
        accent = if (isTopics) tr("Let's fill your shelves") else null, peek = title in peeking,
        enabled = selection.isNotEmpty()) {
        when {
            isSource -> SourceGrid(options, selection) { toggle(it) }
            isTopics -> TopicGrid(options, selection) { toggle(it) }
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEachIndexed { index, option ->
                    val on = index in selection
                    // The rise sits outside the pill, which clips its ripple to its shape.
                    Box(Modifier.rise(0.14 + index * 0.05)) {
                        ChoicePill(
                            tr(option),
                            Modifier.semantics { selected = on }.pressable { toggle(index) },
                            hint = OnboardingStep.hints[option]?.let { tr(it) },
                            // Emojis belong to the source chips only, never to a question's rows.
                            emoji = null,
                            fill = if (on) Palette.blueTint else Color.White,
                            stroke = if (on) Palette.brandBlue else Palette.line,
                        ) { ChoiceMark(on, multiple) }
                    }
                }
            }
        }
    }
}

/** Where the member heard of Bovary: two columns of chips, the last one alone. */
@Composable
private fun SourceGrid(options: List<String>, selection: Set<Int>, toggle: (Int) -> Unit) {
    val last = options.size - 1
    Column(Modifier.rise(0.14), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (0 until last).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index -> SourceChip(options[index], index in selection, Modifier.weight(1f)) { toggle(index) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        SourceChip(options[last], last in selection, Modifier.fillMaxWidth()) { toggle(last) }
    }
}

@Composable
private fun SourceChip(option: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.heightIn(min = 52.dp).clip(shape).background(if (on) Palette.blueTint else Color.White)
            .border(2.dp, if (on) Palette.brandBlue else Palette.line, shape)
            .semantics { selected = on }.pressable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        AcquisitionSource.emojis[option]?.let { Text(it, fontSize = 17.sp) }
        FitText(tr(option), sans(15, FontWeight.Medium), if (on) Palette.deepTeal else Palette.ink, smallest = 0.85f,
            maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** The topics: a picture and a name, two by two, with a tick in the corner once chosen. */
@Composable
private fun TopicGrid(options: List<String>, selection: Set<Int>, toggle: (Int) -> Unit) {
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        options.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { index ->
                    val on = index in selection
                    Box(Modifier.weight(1f).rise(0.14 + index * 0.04)) {
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            Modifier.fillMaxWidth().height(72.dp).clip(shape)
                                .background(if (on) Palette.blueTint else Color.White)
                                .border(2.dp, if (on) Palette.brandBlue else Palette.line, shape)
                                .semantics { selected = on }.pressable { toggle(index) }
                                .padding(start = 8.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // The drawings sit on white: on the tint of a chosen tile they take its colour.
                            Image(painterResource(Images.res(topicImages[options[index]] ?: "iso_emotions")), null,
                                contentScale = ContentScale.Fit, modifier = Modifier.size(54.dp),
                                colorFilter = if (on) ColorFilter.tint(Palette.blueTint, BlendMode.Multiply) else null)
                            FitText(tr(options[index]), sans(15, FontWeight.Bold), Palette.ink, smallest = 0.8f, maxLines = 2)
                        }
                        val tick by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f), label = "tick")
                        Box(Modifier.align(Alignment.TopEnd).offset(7.dp, (-7).dp).size(22.dp)
                            .graphicsLayer { scaleX = tick; scaleY = tick; alpha = tick }
                            .clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape)
                            .background(Palette.brandBlue), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One round of the word test: the words as cards that sink in teal when known. */
@Composable
private fun TestPage(
    title: String,
    subtitle: String?,
    options: List<String>,
    selection: Set<Int>,
    toggle: (Int) -> Unit,
    next: () -> Unit,
) {
    val none = options.size - 1
    val round = subtitle?.let { tr(it) } ?: ""
    OnboardingPage(cta = "Continue", next = next, enabled = selection.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            Text(round.uppercase(Translations.language.locale),
                style = sans(14, FontWeight.Bold).copy(letterSpacing = 0.4.sp), color = Palette.brandBlue)
            Text(tr(title), style = slab(27), color = Palette.ink, modifier = Modifier.padding(top = 10.dp))
            HandText(tr("no dictionary!"), Modifier.padding(top = 2.dp), size = 24, color = Palette.accentPink)
            Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                (0 until none).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { index ->
                            WordCard(tr(options[index]), index in selection,
                                Modifier.weight(1f).rise(0.12 + index * 0.04)) { toggle(index) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            val on = none in selection
            Box(Modifier.padding(top = 20.dp).fillMaxWidth().height(52.dp).clip(CircleShape)
                .background(if (on) Palette.blueTint else Color.White)
                .border(2.dp, if (on) Palette.brandBlue else Palette.line, CircleShape)
                .semantics { selected = on }.pressable { toggle(none) }, contentAlignment = Alignment.Center) {
                Text(tr(options[none]), style = sans(16, FontWeight.Medium), color = if (on) Palette.deepTeal else Palette.muted)
            }
        }
    }
}

@Composable
private fun WordCard(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.height(87.dp).semantics { selected = on }) {
        // The edge under the card, that makes it look pressed into the page.
        Box(Modifier.fillMaxWidth().height(82.dp).offset(y = 5.dp).clip(shape)
            .background(if (on) Palette.deepTeal else Palette.line))
        Box(Modifier.fillMaxWidth().height(82.dp).clip(shape).background(if (on) Palette.brandBlue else Color.White)
            .then(if (on) Modifier else Modifier.border(2.dp, Palette.line, shape))
            .pressable(onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            FitText(text, slab(19), if (on) Color.White else Palette.ink, textAlign = TextAlign.Center)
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
        Column(Modifier.fillMaxWidth().padding(top = 6.dp).rise(0.15), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Your name"), style = sans(14, FontWeight.Bold), color = Palette.deepTeal)
            val shape = RoundedCornerShape(16.dp)
            BasicTextField(
                value = name,
                onValueChange = setName,
                singleLine = true,
                textStyle = sans(20, FontWeight.Medium).copy(color = Palette.ink),
                cursorBrush = SolidColor(Palette.brandBlue),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false,
                    imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) next() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { field ->
                    Box(Modifier.fillMaxSize().clip(shape).background(if (focused) Palette.blueTint else Color.White)
                        .border(2.dp, if (focused) Palette.brandBlue else Palette.line, shape)
                        .padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) {
                            Text(tr("Your name"), style = sans(20, FontWeight.Medium), color = Palette.muted.copy(alpha = 0.6f))
                        }
                        field()
                    }
                },
            )
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                MascotDisc("peek", 170.dp)
            }
        }
    }
}

// Hello

/**
 * Right after the name: Bovary, in a mint disc, greets the member by it in
 * handwriting, then says, one word at a time, what she is here for. A tap
 * finishes the writing at once.
 */
@Composable
internal fun HelloPage(next: () -> Unit) {
    val name = remember { UserStore.state.displayName.trim() }
    val words = remember { split(tr("Every day, a few new words to speak better and understand your language.")) }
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
        OnboardingPage(cta = "Let's get acquainted", next = next) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                MascotDisc("cheer", 240.dp, modifier = Modifier.padding(top = 26.dp))
                FitText(if (name.isEmpty()) tr("Delighted!") else tr("Delighted, %@.", name),
                    hand(50).copy(lineHeight = 56.sp), Palette.brandBlue, Modifier.padding(top = 34.dp).rise(0.2),
                    maxLines = 2, textAlign = TextAlign.Center)
                Text(tr("I'm Bovary."), style = slab(26), color = Palette.ink, modifier = Modifier.padding(top = 8.dp).rise(0.3))
                Text(written(words, shown), style = sans(16).copy(lineHeight = 24.sp), textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp).padding(top = 14.dp)
                        .semantics { contentDescription = words.joinToString(" ") })
            }
        }
    }
}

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
                horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                RoundStep(Icons.Filled.Remove, "Fewer words") { change(-5) }
                Column(Modifier.size(190.dp).clip(CircleShape).background(Palette.blueTint),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    AnimatedContent(weekly, transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                        label = "weekly") { value ->
                        Text("$value", style = hand(92), color = Palette.brandBlue)
                    }
                    Text(tr("words\na week").replace("\n", " "), style = sans(16, FontWeight.Bold), color = Palette.deepTeal,
                        textAlign = TextAlign.Center, modifier = Modifier.offset(y = (-10).dp))
                }
                RoundStep(Icons.Filled.Add, "More words") { change(5) }
            }
            GoalSlider(weekly, WeeklyGoal.range, setWeekly, Modifier.padding(horizontal = 14.dp).padding(top = 44.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 14.dp).clearAndSetSemantics {}) {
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
private fun GoalSlider(value: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier) {
    val span = (range.last - range.first).coerceAtLeast(1)
    val fraction by animateFloatAsState((value - range.first).toFloat() / span,
        spring(dampingRatio = 0.85f, stiffness = 1200f), label = "knob")
    var dragging by remember { mutableStateOf(false) }
    val knobScale by animateFloatAsState(if (dragging) 1.15f else 1f, spring(dampingRatio = 0.7f), label = "scale")
    val knob = 28.dp
    val label = tr(WeeklyGoal.QUESTION)
    // Read by the gestures, which outlive a recomposition.
    val latest by androidx.compose.runtime.rememberUpdatedState(value)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .fillMaxWidth()
                .height(knob)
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
                Text(formatted(value), style = if (last) hand(52) else slab(24, FontWeight.ExtraBold),
                    color = if (last) Palette.accentPink else Palette.ink, maxLines = 1,
                    modifier = Modifier.alignByBaseline())
                Text(tr("words"), style = sans(15, FontWeight.Medium), color = Palette.muted,
                    modifier = Modifier.alignByBaseline())
            }
        }
    }
}

// The word of the day, page by page

/**
 * What a day with Bovary holds, shown on today's featured word, as pages of a
 * ruled notebook: the word, its story, a quotation from a book when there is
 * one, and how it is used. Tabs at the top say where the member is.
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
    fun tab(card: String) = when (card) {
        "word" -> "Word"
        "story" -> "Story"
        "quote" -> "Quote"
        else -> "Use"
    }
    val cta = if (index == cards.size - 1) "All that, every day?" else if (index == 0) "And that's not all" else "What else?"
    OnboardingPage(cta = cta, next = {
        if (index + 1 < cards.size) {
            Haptics.page()
            index++
        } else {
            next()
        }
    }, title = tr(title), background = { NotebookPaper() }) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cards.forEachIndexed { item, card ->
                    Box(Modifier.weight(1f).height(34.dp).clip(CircleShape).background(when {
                        item == index -> Palette.brandBlue
                        item < index -> Palette.blueTint
                        else -> Color(0xFFF1F4F3)
                    }), contentAlignment = Alignment.Center) {
                        FitText(tr(tab(card)), sans(14, FontWeight.Bold), when {
                            item == index -> Color.White
                            item < index -> Palette.deepTeal
                            else -> Palette.muted
                        }, smallest = 0.7f)
                    }
                }
            }
            AnimatedContent(index, transitionSpec = {
                (fadeIn(tween(300)) + slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 300f)) { it / 12 })
                    .togetherWith(fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 12 })
            }, label = "face", modifier = Modifier.padding(start = 30.dp, top = 34.dp).fillMaxWidth()) { shown ->
                Face(cards[shown], word)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Face(card: String, word: Word) {
    Column(Modifier.fillMaxWidth()) {
        when (card) {
            "word" -> {
                Row(Modifier.fillMaxWidth().offset(y = 6.dp)) {
                    Spacer(Modifier.weight(1f))
                    HandText(tr("new!"), Modifier.padding(end = 20.dp).graphicsLayer { rotationZ = -6f },
                        size = 26, color = Palette.accentPink)
                }
                FitText(word.text, slab(52, FontWeight.ExtraBold), Palette.ink, smallest = 0.5f)
                WavyLine(Modifier.size(230.dp, 12.dp))
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitText(if (word.pronunciation.isEmpty()) word.partOfSpeech
                        else "${word.partOfSpeech} · /${word.pronunciation}/", sans(17), Palette.muted, smallest = 0.7f,
                        modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
                }
                Text(word.meaning, style = sans(24).copy(lineHeight = 34.sp), color = Palette.ink,
                    modifier = Modifier.padding(top = 30.dp))
            }
            "story" -> {
                val roots = WordRoots.featured(word)
                if (roots != null) {
                    WordRootsView(roots, Modifier.padding(top = 6.dp))
                } else {
                    HandText(tr("Where it comes from…"), size = 28)
                    FitText(word.text, slab(30, FontWeight.ExtraBold), Palette.ink, Modifier.padding(top = 8.dp))
                }
                Text(word.origin, style = sans(17).copy(lineHeight = 28.sp), color = Slate, modifier = Modifier.padding(top = 26.dp))
            }
            "quote" -> {
                Box(Modifier.padding(top = 10.dp).height(60.dp).wrapContentHeight(Alignment.Top, unbounded = true)) {
                    Text("“", style = hand(120), color = Palette.accentPink)
                }
                Text(word.quote ?: "", style = hand(31).copy(lineHeight = 36.sp), color = Palette.ink,
                    modifier = Modifier.padding(top = 6.dp))
                if (!word.quoteSource.isNullOrEmpty()) {
                    Row(Modifier.padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = Palette.deepTeal, modifier = Modifier.size(20.dp))
                        }
                        Text(word.quoteSource, style = sans(15, FontWeight.Bold), color = Palette.ink, maxLines = 2)
                    }
                }
            }
            else -> {
                Text(highlighted(word.example, word.text), style = sans(22).copy(lineHeight = 32.sp), color = Palette.ink)
                if (word.synonyms.isNotEmpty()) {
                    HandText(tr("Same idea, other words:"), Modifier.padding(top = 30.dp), size = 26)
                    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        word.synonyms.take(4).forEach { synonym ->
                            val shape = RoundedCornerShape(14.dp)
                            Box(Modifier.height(44.dp).clip(shape).background(Color.White).border(2.dp, Palette.brandBlue, shape)
                                .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(synonym, style = slab(17), color = Palette.deepTeal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The example, with the word itself on a pink highlighter stroke. */
private fun highlighted(sentence: String, word: String): AnnotatedString = buildAnnotatedString {
    append(sentence)
    val start = sentence.indexOf(word, ignoreCase = true)
    if (start >= 0) {
        addStyle(SpanStyle(background = Highlighter, fontWeight = FontWeight.Bold, fontFamily = Fonts.roboto),
            start, start + word.length)
    }
}

/**
 * The featured word taken apart: its roots, each with what it meant, and
 * what they make together. Written for the word each language features,
 * from the origin in its catalogue; the others keep the plain story.
 */
private class WordRoots(val from: String, val parts: List<Pair<String, String?>>, val result: Pair<String, String?>) {
    companion object {
        fun featured(word: Word): WordRoots? {
            val entry = table[Translations.language.code] ?: return null
            return if (entry.first == word.text) entry.second else null
        }

        private val table: Map<String, Pair<String, WordRoots>> = mapOf(
            "en" to ("mercurial" to WordRoots("From Latin…", listOf("Mercurius" to "the god Mercury", "-alis" to "of"),
                "mercurialis" to "of the god Mercury")),
            "fr" to ("acariâtre" to WordRoots("Du nom d'un saint…", listOf("saint Acaire" to "évêque de Noyon"),
                "acariâtre" to "on l'invoquait contre la folie")),
            "es" to ("efímero" to WordRoots("Del griego…", listOf("epí" to "sobre", "hēméra" to "día"),
                "ephḗmeros" to "de un solo día")),
            "it" to ("effimero" to WordRoots("Dal greco…", listOf("epí" to "sopra", "hēméra" to "giorno"),
                "ephḗmeros" to "che dura un giorno")),
            "pt-BR" to ("efêmero" to WordRoots("Do grego…", listOf("epi" to "sobre", "hêmera" to "dia"),
                "ephêmeros" to "que dura um dia")),
            "el" to ("εφήμερος" to WordRoots("Από τα αρχαία…", listOf("ἐπί" to "πάνω", "ἡμέρα" to "μέρα"),
                "ἐφήμερος" to "που διαρκεί μία μέρα")),
            "da" to ("vemod" to WordRoots("Fra middelnedertysk…", listOf("we" to "smerte", "mod" to "sind"), "wemod" to null)),
            "nb" to ("vemod" to WordRoots("Fra middelnedertysk…", listOf("wē" to "smerte, ve", "mōt" to "sinn"),
                "wēmōt" to null)),
            "nl" to ("weemoed" to WordRoots("Uit twee woorden…", listOf("wee" to "pijn, smart", "moed" to "gemoed"),
                "weemoed" to null)),
            "pt-PT" to ("desassossego" to WordRoots("De…", listOf("des-" to null, "sossego" to "de sossegar"),
                "desassossego" to null)),
            "cs" to ("pomíjivý" to WordRoots("Od slovesa…", listOf("po-" to null, "míjet" to "minout"),
                "pomíjet" to "co přejde a zmizí")),
            "ru" to ("мимолётный" to WordRoots("Из двух слов…", listOf("мимо" to null, "лететь" to null),
                "мимолётный" to "пролетающий мимо")),
            "ja" to ("儚い" to WordRoots("語源…", listOf("はか" to "目当て", "無い" to null), "儚い" to null)),
        )
    }
}

@Composable
private fun WordRootsView(roots: WordRoots, modifier: Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier) {
            HandText(roots.from, size = 26)
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                roots.parts.forEachIndexed { index, (text, gloss) ->
                    if (index > 0) Text("+", style = slab(28, FontWeight.ExtraBold), color = Palette.ink,
                        modifier = Modifier.padding(top = 8.dp))
                    RootPiece(text, gloss, Palette.brandBlue, Modifier.weight(1f, fill = false))
                }
            }
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("=", style = slab(28, FontWeight.ExtraBold), color = Palette.ink, modifier = Modifier.padding(top = 8.dp))
                RootPiece(roots.result.first, roots.result.second, Palette.violet, Modifier.weight(1f, fill = false))
            }
        }
    }
}

@Composable
private fun RootPiece(text: String, gloss: String?, fill: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val shape = RoundedCornerShape(14.dp)
        Box {
            Box(Modifier.matchParentSize().offset(y = 4.dp).clip(shape).background(Color.Black.copy(alpha = 0.15f)))
            Box(Modifier.clip(shape).background(fill).padding(horizontal = 14.dp, vertical = 12.dp)) {
                FitText(text, slab(20), Color.White)
            }
        }
        if (gloss != null) HandText(gloss, size = 22, color = Palette.accentPink, textAlign = TextAlign.Center)
    }
}

/** A ruled page: pale teal lines and a pink margin. */
@Composable
private fun NotebookPaper() {
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        var y = 150.dp.toPx()
        val step = 35.dp.toPx()
        val rule = 2.dp.toPx()
        while (y < size.height) {
            drawRect(Color(0xFFDDF1EE), Offset(0f, y), Size(size.width, rule))
            y += step
        }
        drawRect(Highlighter, Offset(40.dp.toPx(), 0f), Size(rule, size.height))
    }
}

/** A wavy underline, drawn under the word of the day. */
@Composable
private fun WavyLine(modifier: Modifier) {
    Canvas(modifier) {
        val step = 20.dp.toPx()
        val path = Path()
        val middle = size.height / 2 + 3.dp.toPx()
        path.moveTo(0f, middle)
        var x = 0f
        var up = true
        while (x < size.width) {
            val end = minOf(x + step, size.width)
            path.quadraticTo((x + end) / 2, if (up) 0f else size.height, end, middle)
            up = !up
            x = end
        }
        drawPath(path, Palette.brandBlue, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

// Streak

/**
 * The streak page plays itself: a pink flame in a pink disc, the title, then
 * the week, whose first day catches fire. Only then does the button appear.
 */
@Composable
internal fun StreakPage(next: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }
    val finished = phase >= 5
    val days = remember { WeekDays.firstDay.map { it.label } }
    LaunchedEffect(Unit) {
        listOf(200L, 600L, 600L, 900L, 1100L).forEachIndexed { step, wait ->
            delay(wait)
            phase = step + 1
            if (step + 1 == 4) Haptics.success() else Haptics.tap()
        }
    }
    val lit = phase >= 4
    val flame by animateFloatAsState(if (lit) 1f else 0.9f, spring(dampingRatio = 0.8f), label = "flame")
    val footer by animateFloatAsState(if (finished) 1f else 0f, tween(300), label = "footer")
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 34.dp).reveal(phase >= 1).size(200.dp).clip(CircleShape).background(Color(0xFFFFE6F2))
                .clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.LocalFireDepartment, null, tint = if (lit) Palette.accentPink else Color(0xFFF5B5D5),
                    modifier = Modifier.size(140.dp).graphicsLayer { scaleX = flame; scaleY = flame })
                val one by animateFloatAsState(if (lit) 1f else 0f, tween(300), label = "one")
                Text("1", style = slab(40, FontWeight.ExtraBold), color = Color.White,
                    modifier = Modifier.offset(y = 22.dp).graphicsLayer { alpha = one })
            }
            Text(tr("Create a consistent daily learning routine"), style = slab(26), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 30.dp).reveal(phase >= 2))
            val shape = RoundedCornerShape(20.dp)
            Column(Modifier.padding(top = 26.dp).reveal(phase >= 3).fillMaxWidth().border(2.dp, Palette.line, shape)
                .padding(horizontal = 10.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    days.forEachIndexed { index, label ->
                        val on = index == 0 && lit
                        val scale by animateFloatAsState(if (on) 1.08f else 1f, spring(dampingRatio = 0.45f), label = "day")
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(38.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
                                .background(if (on) Palette.accentPink else Color(0xFFF1F4F3)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.LocalFireDepartment, null, tint = if (on) Color.White else Color(0xFFC9CFCE),
                                    modifier = Modifier.size(20.dp))
                            }
                            Text(label, style = sans(13, FontWeight.Bold), color = if (index == 0) Palette.ink else Palette.muted,
                                maxLines = 1)
                        }
                    }
                }
                HandText(tr("Build a streak, one day at a time"), size = 24, textAlign = TextAlign.Center)
            }
        }
        Box(Modifier.graphicsLayer { alpha = footer }) {
            OnboardingFooter("Continue", enabled = finished, onClick = { if (finished) next() })
        }
    }
}
