package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import io.github.jan.supabase.postgrest.from
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The word test, played with cards, and what it says of the member (OnboardingStory.swift).

private val levelNames = listOf("Everyday word", "Literary word", "Rare word")
private val levelArt = listOf("obj_bubble", "obj_quill", "obj_lorgnette")

/** How far a card is pulled before it counts as an answer, in dp. */
private const val PULL = 90f

/**
 * "Do you know this word?": the words come as a stack of cards. Swipe toward
 * the end of the line for a word you know, the other way for one you don't, or
 * use the buttons.
 */
@Composable
internal fun WordTestPage(next: () -> Unit) {
    val cards = remember { WordTest.cards }
    var index by remember { mutableIntStateOf(0) }
    var known by remember { mutableStateOf(emptySet<String>()) }
    val scope = rememberCoroutineScope()
    // The card pulled by the finger, in pixels.
    var pull by remember { mutableStateOf(Offset.Zero) }
    // The side of "I know it": the right, or the left in Arabic and Hebrew.
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val exits = remember { mutableStateMapOf<Int, Int>() }

    fun answer(knows: Boolean) {
        val card = cards.getOrNull(index) ?: return
        if (knows) {
            known = known + card.word
            Haptics.success()
        } else {
            Haptics.tap()
        }
        exits[index] = if (knows) side else -side
        index++
        if (index == cards.size) {
            WordTest.save(known)
            scope.launch {
                delay(300)
                next()
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        top = OnboardingLayout.top, bottom = OnboardingLayout.bottom), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.rise(0.05), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TagPill(tr("Word %@ of %@", "${minOf(index + 1, cards.size)}", "${cards.size}"),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text(tr("Do you know this word?"), style = slab(28).copy(lineHeight = 34.sp), color = Palette.ink,
                modifier = Modifier.semantics { heading() })
            Text(tr("Be honest. Swipe the card, or use the buttons."), style = sans(16), color = Palette.muted)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 34.dp).rise(0.15), contentAlignment = Alignment.Center) {
            // The card that leaves, the one on top, and the two under it.
            for (item in minOf(index + 2, cards.size - 1) downTo maxOf(index - 1, 0)) {
                key(item) {
                    val top = item == index
                    TestCard(cards[item], depth = maxOf(item - index, 0), exit = exits[item] ?: 0, side = side,
                        pull = if (top) pull else Offset.Zero, modifier = if (!top) Modifier else Modifier
                            .pointerInput(item) {
                                val threshold = PULL.dp.toPx()
                                var armed = false
                                detectDragGestures(
                                    onDragEnd = {
                                        val way = pull.x * side
                                        if (abs(way) > threshold) {
                                            answer(way > 0)
                                            pull = Offset.Zero
                                        } else {
                                            scope.launch {
                                                animate(Offset.VectorConverter, pull, Offset.Zero) { value, _ -> pull = value }
                                            }
                                        }
                                    },
                                    onDragCancel = { pull = Offset.Zero },
                                ) { change, amount ->
                                    change.consume()
                                    pull += amount
                                    if ((abs(pull.x) > threshold) != armed) {
                                        armed = !armed
                                        Haptics.select()
                                    }
                                }
                            })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnswerButton("I don't know", filled = false, Modifier.weight(1f).testTag("test_unknown")) { answer(false) }
            AnswerButton("I know it", filled = true, Modifier.weight(1f).testTag("test_known")) { answer(true) }
        }
    }
}

/** A word on its card, `depth` cards under the top one. `exit` is the side it left from, 0 while it is there. */
@Composable
private fun TestCard(card: WordTest.Card, depth: Int, exit: Int, side: Int, pull: Offset, modifier: Modifier) {
    val under by animateFloatAsState(depth.toFloat(), tween(280), label = "depth")
    // A card leaves from where the finger let it go.
    val leaving = remember { Animatable(0f) }
    var from by remember { mutableFloatStateOf(0f) }
    if (exit == 0) from = pull.x
    LaunchedEffect(exit) { if (exit != 0) leaving.animateTo(1f, tween(280, easing = LinearOutSlowInEasing)) }
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.zIndex(if (exit != 0) 10f else 5f - depth).graphicsLayer {
            val x = if (exit == 0) pull.x else from + (exit * 520.dp.toPx() - from) * leaving.value
            translationX = x
            translationY = under * 16.dp.toPx() + pull.y * 0.15f
            val scale = 1f - under * 0.05f
            scaleX = scale
            scaleY = scale
            // The cards under the top one lean, each its own way.
            val lean = if (under <= 1f) 2.5f * under else 2.5f - 5f * (under - 1f)
            rotationZ = x / density / 22f + lean
            alpha = 1f - leaving.value
        }.then(modifier).fillMaxWidth().heightIn(max = 300.dp).fillMaxHeight().softShadow(12.dp, shape)
            .background(Color.White, shape).border(2.dp, Palette.line, shape)
            .then(if (depth == 0 && exit == 0) Modifier.semantics(mergeDescendants = true) {}
            else Modifier.clearAndSetSemantics {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FitImage(levelArt[card.level], Modifier.height(70.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FitText(card.word, slab(36), Palette.ink, smallest = 0.5f, textAlign = TextAlign.Center)
                card.reading?.let { Text(it, style = sans(16), color = Palette.muted) }
            }
            TagPill(tr(levelNames[card.level]), fill = if (card.level == 2) Palette.sunYellow else Palette.blueTint)
        }
        if (depth == 0 && exit == 0) {
            val way = pull.x * side / (PULL * LocalDensity.current.density)
            Stamp("I know it", Color(0xFF2E9E5B), way, Modifier.align(Alignment.TopStart))
            Stamp("I don't know", Palette.ink, -way, Modifier.align(Alignment.TopEnd))
        }
    }
}

/** The answer a pulled card is about to give. */
@Composable
private fun Stamp(text: String, color: Color, amount: Float, modifier: Modifier) {
    Text(tr(text), style = sans(17, FontWeight.Bold), color = Color.White,
        modifier = modifier.padding(16.dp).graphicsLayer { alpha = amount.coerceIn(0f, 1f) }.clearAndSetSemantics {}
            .background(color, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 7.dp))
}

@Composable
private fun AnswerButton(title: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 56.dp).clip(CircleShape).background(if (filled) Palette.brandBlue else Color.White)
        .border(2.dp, if (filled) Color.Transparent else Palette.line, CircleShape)
        .semantics { role = Role.Button }.pressable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center) {
        FitText(tr(title), sans(17, FontWeight.SemiBold), if (filled) Color.White else Palette.ink, smallest = 0.7f)
    }
}

// The result

/** "Bravo, Max!": the fifteen words fan out, those known in blue, the others greyed, and the count goes up. */
@Composable
internal fun WordTestResultPage(next: () -> Unit) {
    val cards = remember { WordTest.cards }
    val known = remember { WordTest.known }
    val score = remember { WordTest.score }
    val name = remember { UserStore.state.displayName.trim() }
    var count by remember { mutableIntStateOf(0) }
    var fanned by remember { mutableStateOf(false) }
    var told by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400)
        fanned = true
        delay(400)
        // The count goes up one notch at a time, with a tick.
        for (step in 1..score) {
            delay(120)
            count = step
            Haptics.select()
        }
        delay(300)
        told = true
        Haptics.success()
    }
    val fan by animateFloatAsState(if (fanned) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 110f), label = "fan")
    OnboardingPage(cta = "Continue", next = next, spoken = true,
        title = if (name.isEmpty()) tr("Bravo!") else tr("Bravo, %@!", name)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(110.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                // Each card shows this much of the one under it: less on a narrow screen.
                val step = min(14.dp, (maxWidth - 60.dp) / cards.size.coerceAtLeast(1))
                cards.forEachIndexed { index, card ->
                    val on = card.word in known
                    val spread = index - (cards.size - 1) / 2f
                    val shape = RoundedCornerShape(8.dp)
                    Box(Modifier.graphicsLayer {
                        translationX = spread * step.toPx()
                        rotationZ = spread * 4.5f * fan
                        translationY = abs(spread) * 3.dp.toPx() * fan
                    }.size(40.dp, 58.dp).softShadow(4.dp, shape, 0.14f)
                        .background(if (on) Palette.brandBlue else Palette.mist, shape).border(2.dp, Color.White, shape),
                        contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        else Text("?", style = sans(14, FontWeight.Bold), color = Palette.muted)
                    }
                }
            }
            Column(Modifier.padding(top = 16.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$count", style = sans(72, FontWeight.Bold), color = Palette.brandBlue, modifier = Modifier.alignByBaseline())
                    Text(tr("of %@", "${cards.size}"), style = sans(28, FontWeight.SemiBold), color = Palette.ink,
                        modifier = Modifier.alignByBaseline())
                }
                Text(tr("words known"), style = sans(15, FontWeight.SemiBold), color = Palette.muted)
                Text(tr(when {
                    score >= 10 -> "You already have a good vocabulary."
                    score >= 5 -> "You already have a solid base to build on."
                    else -> "Everyone starts somewhere. That's exactly why I'm here."
                }), style = sans(17).copy(lineHeight = 24.sp), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp).reveal(told))
            }
        }
    }
}

// Where the member stands

/** "You're in the top 46% of Bovary readers", on a bell curve of readers with the member's place marked on it. */
@Composable
internal fun WordTestRankingPage(next: () -> Unit) {
    val top = remember { WordTest.topPercent(WordTest.score, WordTest.cards.size) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        Analytics.track("onboarding_ranking", mapOf("top" to top))
        delay(300)
        shown = true
        delay(600)
        Haptics.success()
    }
    val title = tr("You're in the top %@%% of Bovary readers", "$top")
    OnboardingPage(cta = "Continue", next = next, title = title, spoken = true) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            ReaderCurve(1f - top / 100f, shown, Modifier.padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = title })
            Text(tr("Every word you learn moves you further to the right."), style = sans(17).copy(lineHeight = 24.sp),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.reveal(shown))
            Row(Modifier.reveal(shown).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.blueTint).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FitImage("obj_trophy", Modifier.size(40.dp))
                Text(tr("Learn new words every day to join the top 10%!"), style = sans(17, FontWeight.Bold),
                    color = Palette.brandBlue, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The curve's height at a place, both from 0 to 1. */
private fun bell(x: Float): Float = ((x - 0.5f) / 0.18f).let { exp(-it * it / 2) }

/** The bell over the canvas between two places, closed at its foot or as a bare line. */
private fun bellPath(size: Size, from: Float, closed: Boolean): Path = Path().apply {
    val steps = 80
    val start = (from * steps).toInt()
    if (closed) moveTo(start / 80f * size.width, size.height)
    for (step in start..steps) {
        val x = step / steps.toFloat()
        val y = size.height * (1 - bell(x) * 0.92f)
        if (!closed && step == start) moveTo(x * size.width, y) else lineTo(x * size.width, y)
    }
    if (closed) {
        lineTo(size.width, size.height)
        close()
    }
}

/**
 * The readers of Bovary as a bell curve: the share ahead of the member in blue,
 * a pin with "You" where they stand. Drawn left to right in every language:
 * more words is always to the right.
 */
@Composable
private fun ReaderCurve(place: Float, shown: Boolean, modifier: Modifier) {
    val reach by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 50f), label = "reach")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.padding(top = 12.dp)) {
            Box(Modifier.fillMaxWidth().height(162.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawPath(bellPath(size, 0f, closed = true), Palette.mist)
                    clipRect(right = size.width * (place + (1 - place) * reach.coerceIn(0f, 1f))) {
                        drawPath(bellPath(size, place, closed = true), Palette.brandBlue.copy(alpha = 0.85f))
                    }
                    drawPath(bellPath(size, 0f, closed = false), Palette.brandBlue, style = Stroke(2.5.dp.toPx()))
                }
                // The pin stands with its dot on the curve.
                Column(Modifier.align(BiasAlignment(place * 2 - 1, 1f)).layout { measurable, constraints ->
                    val pin = measurable.measure(constraints)
                    val width = constraints.maxWidth
                    // Laid out from the middle of the pin, not from its edge.
                    layout(pin.width, pin.height) {
                        val drift = (pin.width * (place - 0.5f)).roundToInt()
                        val rise = (162.dp.toPx() * bell(place) * 0.92f).roundToInt()
                        pin.place(if (width > pin.width) drift else 0, 8.dp.roundToPx() - rise)
                    }
                }.graphicsLayer {
                    val scale = 0.3f + 0.7f * reach
                    scaleX = scale
                    scaleY = scale
                    alpha = reach.coerceIn(0f, 1f)
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("You"), style = sans(14, FontWeight.Bold), color = Color.White,
                        modifier = Modifier.clip(CircleShape).background(Palette.ink).padding(horizontal = 10.dp, vertical = 4.dp))
                    Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White).border(4.dp, Palette.ink, CircleShape))
                }
            }
            Row(Modifier.padding(top = 8.dp)) {
                Text(tr("Fewer words"), style = sans(13, FontWeight.SemiBold), color = Palette.muted, modifier = Modifier.weight(1f))
                Text(tr("More words"), style = sans(13, FontWeight.SemiBold), color = Palette.muted)
            }
        }
    }
}
