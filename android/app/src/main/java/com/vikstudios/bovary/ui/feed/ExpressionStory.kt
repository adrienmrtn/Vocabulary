package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.GlossaryNotes
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.ReadingFooter
import com.vikstudios.bovary.ui.components.ReadingRoom
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.link
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.readingPassage
import com.vikstudios.bovary.ui.components.rememberReadingScroll
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * The story of an expression: first a guess at what it means, then the story,
 * told one chapter at a time. Each tap brings the next, the bar on top fills, and a question closes it.
 * (`ExpressionStoryView` on iOS.)
 */
@Composable
fun ExpressionStoryView(item: Idiom, onClose: () -> Unit) {
    // None at first: the member guesses the meaning before the story begins.
    var chaptersShown by rememberSaveable(item.id) { mutableIntStateOf(0) }
    var picked by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val allShown = chaptersShown >= item.story.size
    // The chapters, then the question: what the bar on top counts.
    val steps = item.story.size + (if (item.quiz == null) 0 else 1)
    val done = chaptersShown + (if (picked == null) 0 else 1)
    val scroll = rememberReadingScroll(top = 8.dp)
    val shownNow by rememberUpdatedState(chaptersShown)

    DisposableEffect(item.id) {
        val opened = System.currentTimeMillis()
        Analytics.track("expression_story_opened", mapOf("id" to item.id, "level" to item.level))
        if (item.story.isEmpty()) ExpressionProgress.markRead(item.id)
        onDispose {
            Analytics.track("expression_story_closed", mapOf("id" to item.id, "chapters" to shownNow,
                "seconds" to ((System.currentTimeMillis() - opened) / 1000).toInt()))
        }
    }
    // The question's answer grows its card: it comes into view.
    LaunchedEffect(picked) { if (picked != null) scroll.follow(item.story.size + 1) }

    fun advance() {
        Haptics.page()
        if (scroll.readOn()) return
        if (allShown) return onClose()
        chaptersShown += 1
        scroll.follow(chaptersShown)
        if (chaptersShown >= item.story.size) {
            ExpressionProgress.markRead(item.id)
            Analytics.track("expression_story_finished", mapOf("id" to item.id))
        }
    }

    GlossaryNotes { Column(Modifier.fillMaxSize().background(Palette.cream)) {
        StoryHeader(steps, done, onClose)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll.state).wideMargins()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = ReadingRoom),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.readingPassage(0, scroll), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Hero(item)
                    Guess(item)
                }
                item.story.take(chaptersShown).forEachIndexed { index, chapter ->
                    key(index) { ChapterCard(index + 1, chapter, Modifier.readingPassage(index + 1, scroll)) }
                }
                if (allShown) After(item, picked, Modifier.readingPassage(item.story.size + 1, scroll), onPick = { picked = it })
            }
            ReadingFooter(
                when {
                    allShown -> if (scroll.moreBelow) "Continue" else "Done"
                    chaptersShown == 0 -> "Read the story"
                    else -> "Continue the story"
                },
                scroll, Modifier.align(Alignment.BottomCenter), Modifier.testTag("story_next"), ground = Palette.cream,
            ) { advance() }
        }
    } }
}

/** The way out, and how far into the story the member is. */
@Composable
internal fun StoryHeader(steps: Int, done: Int, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().wideMargins().padding(start = 16.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val close = tr("Close")
        Box(Modifier.size(48.dp).semantics { contentDescription = close; role = Role.Button }.clip(CircleShape)
            .background(Color.White).border(1.dp, Palette.line, CircleShape).pressable { Haptics.tap(); onClose() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, null, tint = Palette.ink, modifier = Modifier.size(20.dp))
        }
        Row(Modifier.weight(1f).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(maxOf(steps, 1)) { index ->
                val fill by animateColorAsState(if (index < done) Palette.brandBlue else Palette.line, tween(300), label = "step")
                Box(Modifier.weight(1f).height(6.dp).background(fill, CircleShape))
            }
        }
    }
}

/** One chapter of a story or of an answer, numbered. Its text marks foreign words and titles in *italics*. */
@Composable
internal fun ChapterCard(number: Int, chapter: Idiom.Chapter, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).background(Palette.brandBlue, CircleShape), contentAlignment = Alignment.Center) {
                Text("$number", style = sans(14, FontWeight.Bold), color = Color.White, maxLines = 1)
            }
            Text(chapter.title, style = serif(22).copy(lineHeight = 28.sp), color = Palette.ink,
                modifier = Modifier.semantics { heading() })
        }
        Text(remember(chapter) { Glossary.link(LessonText.styled(chapter.text)) }, style = serif(19, bold = false).copy(lineHeight = 28.sp),
            color = Palette.ink.copy(alpha = 0.88f))
    }
}

@Composable
private fun Hero(item: Idiom) {
    Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FitImage(item.art, Modifier.size(50.dp).background(Palette.blueTint, CircleShape).padding(7.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (item.era.isNotEmpty()) {
                    Text(item.era.capitals(), style = sans(12, FontWeight.Bold).tracked(1.2), color = Palette.brandBlue)
                }
                Text(tr(when (item.level) { 1 -> "Everyday"; 2 -> "Refined"; else -> "Rare" }),
                    style = sans(13, FontWeight.SemiBold), color = Palette.muted)
            }
        }
        TagPill(tr("Expression"), fill = Palette.blueTint)
        Text(Quotes.ensure(item.expression), style = slab(32).copy(lineHeight = 39.sp), color = Palette.ink,
            modifier = Modifier.semantics { heading() })
        if (item.hook.isNotEmpty()) {
            Text(item.hook, style = serif(20, bold = false).copy(lineHeight = 27.sp).readingItalic(),
                color = Palette.ink.copy(alpha = 0.75f))
        }
    }
}

/** "What do you think it means?": three meanings to choose from, before the story tells the right one. */
@Composable
private fun Guess(item: Idiom) {
    val (options, answer) = remember(item.id) { ExpressionCatalog.choices(item) }
    var picked by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr("What do you think it means?"), style = sans(18, FontWeight.SemiBold), color = Palette.ink)
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            options.forEachIndexed { index, option ->
                AnswerRow(
                    option, revealed = picked != null, isAnswer = index == answer, isPicked = index == picked,
                    ink = Palette.ink, idleFill = Color.White, idleStroke = Palette.line,
                    style = sans(16, FontWeight.Medium), modifier = Modifier.testTag("expression_answer"),
                ) {
                    if (picked == null) {
                        val right = index == answer
                        if (right) Haptics.success() else Haptics.error()
                        picked = index
                        if (right) League.add(5)
                        Analytics.track("expression_guessed", mapOf("id" to item.id, "right" to right))
                    }
                }
            }
        }
    }
}

/** The small title of a card, with its icon. */
@Composable
internal fun CardHeading(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(16.dp))
        Text(tr(title), style = sans(13, FontWeight.Bold), color = Palette.brandBlue, modifier = Modifier.semantics { heading() })
    }
}

/** What the expression means, examples, the closing question, and the ways out. */
@Composable
private fun After(item: Idiom, picked: Int?, modifier: Modifier, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth().background(Palette.blueTint, RoundedCornerShape(20.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CardHeading(Icons.AutoMirrored.Filled.MenuBook, "What it means")
            Text(item.meaning, style = slab(21).copy(lineHeight = 27.sp), color = Palette.ink)
            if (item.today.isNotEmpty()) {
                Text(item.today, style = serif(18, bold = false).copy(lineHeight = 25.sp), color = Palette.ink.copy(alpha = 0.8f))
            }
        }
        if (item.examples.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardHeading(Icons.Filled.FormatQuote, "In a sentence")
                item.examples.forEach { example ->
                    Row(Modifier.padding(top = 2.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(Palette.brandBlue, CircleShape))
                        Text(example, style = serif(18, bold = false).copy(lineHeight = 25.sp).readingItalic(), color = Palette.ink)
                    }
                }
            }
        }
        item.quiz?.let { quiz ->
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val pose = when {
                    picked == null -> EmmaPose.THINK
                    picked == quiz.answer -> EmmaPose.CHEER
                    else -> EmmaPose.KIND
                }
                EmmaSays(pose, when {
                    picked == null -> quiz.question
                    picked == quiz.answer -> tr("Well done!")
                    else -> tr("Not quite. Now you know.")
                }, 96.dp)
                quiz.choices.forEachIndexed { index, choice ->
                    AnswerRow(
                        choice, revealed = picked != null, isAnswer = index == quiz.answer, isPicked = index == picked,
                        ink = Palette.ink, idleFill = Color.White, idleStroke = Palette.line,
                        style = sans(17, FontWeight.SemiBold), minHeight = 56.dp, maxLines = 4,
                        modifier = Modifier.testTag("story_answer"),
                    ) {
                        if (picked == null) {
                            val right = index == quiz.answer
                            if (right) Haptics.success() else Haptics.error()
                            onPick(index)
                            ExpressionProgress.quizAnswered(right)
                            Analytics.track("expression_quiz_answered", mapOf("id" to item.id, "right" to right))
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape)
                .pressable {
                    Haptics.tap()
                    context.shareText("${Quotes.wrap(item.expression)}\n${item.meaning}\n\n" +
                        "${LessonText.plain(item.story.firstOrNull()?.text ?: "")}\n\n$invitation")
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Filled.Share, null, tint = Palette.ink, modifier = Modifier.size(18.dp))
            Text(tr("Share"), style = sans(16, FontWeight.SemiBold), color = Palette.ink)
        }
    }
}

/** Emma's three moods at the end of a story. */
enum class EmmaPose(val image: Int) {
    THINK(R.drawable.mascot_think),
    CHEER(R.drawable.mascot_cheer),
    KIND(R.drawable.mascot_zen),
}

/** The little point of Emma's bubble, towards her. */
private val BubblePoint = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(0f, size.height / 2f)
    lineTo(size.width, size.height)
    close()
}

/** Emma standing, with what she says in a bubble beside her. A new pose makes her hop; a new line slides in. */
@Composable
fun EmmaSays(pose: EmmaPose, text: String, height: Dp = 128.dp) {
    val hop = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(pose) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        hop.animateTo(1f, spring(dampingRatio = 0.5f))
        hop.animateTo(0f, spring(dampingRatio = 0.6f))
    }
    val lift = with(LocalDensity.current) { 10.dp.toPx() }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(painterResource(pose.image), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.height(height).graphicsLayer { translationY = -lift * hop.value })
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            val shape = RoundedCornerShape(20.dp)
            Box(Modifier.offset(x = (-8).dp).size(10.dp, 16.dp).background(Color.White, BubblePoint))
            AnimatedContent(text, transitionSpec = {
                (slideInHorizontally(tween(300)) { it / 3 } + fadeIn(tween(300))) togetherWith fadeOut(tween(150))
            }, label = "emma") { line ->
                Text(line, style = sans(17, FontWeight.SemiBold), color = Palette.ink,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).softShadow(12.dp, shape, 0.08f)
                        .background(Color.White, shape).padding(horizontal = 16.dp, vertical = 14.dp))
            }
        }
    }
}
