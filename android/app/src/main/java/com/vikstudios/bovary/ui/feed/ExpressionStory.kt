package com.vikstudios.bovary.ui.feed

import android.content.Intent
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay

/**
 * The story of an expression, told one chapter at a time: each tap brings
 * the next, the bar on top fills, and a question closes it.
 * (`ExpressionStoryView` on iOS.)
 */
@Composable
fun ExpressionStoryView(item: Idiom, onClose: () -> Unit) {
    var chaptersShown by rememberSaveable(item.id) { mutableIntStateOf(1) }
    var picked by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val allShown = chaptersShown >= item.story.size
    // The chapters, then the question: what the bar on top counts.
    val steps = item.story.size + (if (item.quiz == null) 0 else 1)
    val done = chaptersShown + (if (picked == null) 0 else 1)
    val scroll = rememberScrollState()
    val tops = remember { mutableStateMapOf<Int, Float>() }
    var chaptersTop by remember { mutableStateOf(0f) }
    val shownNow by rememberUpdatedState(chaptersShown)

    DisposableEffect(item.id) {
        val opened = System.currentTimeMillis()
        Analytics.track("expression_story_opened", mapOf("id" to item.id, "level" to item.level))
        if (item.story.size <= 1) ExpressionProgress.markRead(item.id)
        onDispose {
            Analytics.track("expression_story_closed", mapOf("id" to item.id, "chapters" to shownNow,
                "seconds" to ((System.currentTimeMillis() - opened) / 1000).toInt()))
        }
    }
    // A new chapter comes to the top of the page.
    LaunchedEffect(chaptersShown) {
        if (chaptersShown <= 1) return@LaunchedEffect
        delay(150)
        tops[chaptersShown - 1]?.let { scroll.animateScrollTo((chaptersTop + it).toInt(), tween(500)) }
    }

    Column(Modifier.fillMaxSize().background(Palette.cream)) {
        // The way out, and how far into the story the member is.
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val close = tr("Close")
            Box(Modifier.size(40.dp).semantics { contentDescription = close }.clip(CircleShape).background(Color.White)
                .border(1.dp, Palette.line, CircleShape).pressable { Haptics.tap(); onClose() },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, null, tint = Palette.ink, modifier = Modifier.size(20.dp))
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(maxOf(steps, 1)) { index ->
                    val fill by animateColorAsState(if (index < done) item.color else Palette.line, tween(300), label = "step")
                    Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(fill))
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Hero(item)
            Column(Modifier.onGloballyPositioned { chaptersTop = it.positionInParent().y },
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item.story.take(chaptersShown).forEachIndexed { index, chapter ->
                    Column(
                        Modifier.fillMaxWidth().rise().card(18.dp).padding(18.dp)
                            .onGloballyPositioned { tops[index] = it.positionInParent().y },
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(item.color), contentAlignment = Alignment.Center) {
                                Text("${index + 1}", style = sans(14, FontWeight.Bold), color = Color.White)
                            }
                            Text(chapter.title, style = serif(22), color = Palette.ink)
                        }
                        Text(chapter.text, style = serif(19, bold = false).copy(lineHeight = 28.sp),
                            color = Palette.ink.copy(alpha = 0.88f))
                    }
                }
            }
            if (allShown) {
                After(item, picked, Modifier.rise(), onPick = { picked = it }, onClose = onClose)
            } else {
                PrimaryButton("Continue the story", Modifier.padding(top = 4.dp), haptic = false) {
                    Haptics.page()
                    chaptersShown += 1
                    if (chaptersShown >= item.story.size) {
                        ExpressionProgress.markRead(item.id)
                        Analytics.track("expression_story_finished", mapOf("id" to item.id))
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(item: Idiom) {
    Column(Modifier.rise().padding(bottom = 6.dp).semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconDisc(item.icon, item.color, 46.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (item.era.isNotEmpty()) {
                    Text(item.era.uppercase(Translations.language.locale),
                        style = sans(12, FontWeight.Bold).copy(letterSpacing = 1.2.sp), color = item.color)
                }
                Text(tr(when (item.level) { 1 -> "Everyday"; 2 -> "Refined"; else -> "Rare" }),
                    style = sans(13, FontWeight.SemiBold), color = Palette.muted)
            }
        }
        Text(item.expression, style = serif(38), color = Palette.ink)
        Text(item.meaning, style = serif(19, bold = false), color = Palette.ink.copy(alpha = 0.72f))
    }
}

/** What the expression means today, examples, the closing question, and the ways out. */
@Composable
private fun After(item: Idiom, picked: Int?, modifier: Modifier, onPick: (Int) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth().card(18.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.FormatQuote, null, tint = item.color, modifier = Modifier.size(16.dp))
                Text(tr("Today"), style = sans(13, FontWeight.Bold), color = item.color)
            }
            Text(item.today, style = serif(19, bold = false), color = Palette.ink)
            item.examples.forEach { example ->
                Row(Modifier.padding(top = 2.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(item.color))
                    Text(example, style = serif(18, bold = false).copy(fontStyle = FontStyle.Italic), color = Palette.ink)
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
            Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(Color.White)
                .border(1.5.dp, Palette.line, CircleShape)
                .pressable {
                    val text = "${item.expression} — ${item.meaning}\n\n${item.story.firstOrNull()?.text ?: ""}"
                    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(intent, null))
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Filled.Share, null, tint = Palette.ink, modifier = Modifier.size(18.dp))
            Text(tr("Share"), style = sans(16, FontWeight.SemiBold), color = Palette.ink)
        }
        PrimaryButton("Done") { onClose() }
    }
}

/** Emma's three moods at the end of a story. */
enum class EmmaPose(val image: Int) {
    THINK(R.drawable.emma_think),
    CHEER(R.drawable.emma_cheer),
    KIND(R.drawable.emma_kind),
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
