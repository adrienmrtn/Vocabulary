package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelQuestion
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans

// The pieces shared by the levels and the games: a question on its page, Emma
// beside it, and the bar that goes on once the answer was read.

/** Emma's three moods. */
enum class EmmaPose(val art: String) {
    THINK("mascot_think"),
    CHEER("mascot_cheer"),
    KIND("mascot_zen"),
}

/** A question as it stands: asked, answered, then its answer in full. */
data class QuizTurn(
    val question: LevelQuestion,
    /** The option chosen; null while the question waits. */
    val picked: String?,
    val revealed: Boolean,
    val right: Boolean,
    /** Its place in the round: the praise changes with it. */
    val number: Int,
) {
    val pose: EmmaPose
        get() = if (picked == null) EmmaPose.THINK else if (right) EmmaPose.CHEER else EmmaPose.KIND

    /** What Emma says. */
    val bubble: String
        get() = when {
            picked == null -> question.bubble
            right -> tr(listOf("Exactly!", "Well done!", "Spot on!")[number % 3])
            question.kind == LevelKind.MATCH -> tr("Almost. Here they are, side by side.")
            else -> tr("The answer was “%@”.", question.answer)
        }
}

/**
 * The page of a question: Emma, the card and its answers, then the answer in
 * full with the button to go on. A new question slides in from the side.
 */
@Composable
fun QuizPager(
    turn: QuizTurn,
    modifier: Modifier = Modifier,
    emmaHeight: Dp = 104.dp,
    onChoose: (String) -> Unit,
    onMatched: (Boolean) -> Unit,
    onContinue: () -> Unit,
) {
    LaunchedEffect(turn.question.serial, turn.picked) {
        if (turn.picked != null) if (turn.right) Haptics.success() else Haptics.error()
    }
    val ahead = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    // The page leaving keeps its own turn, so its answer does not close as it slides away.
    AnimatedContent(turn, modifier.fillMaxSize(), contentKey = { it.question.serial }, transitionSpec = {
        (slideInHorizontally(tween(320)) { it * ahead } + fadeIn(tween(320))) togetherWith
            (slideOutHorizontally(tween(280)) { -it * ahead } + fadeOut(tween(220)))
    }, label = "question") { shown ->
        val scroll = rememberScrollState()
        LaunchedEffect(shown.revealed) { if (shown.revealed) scroll.scrollTo(0) }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                EmmaSays(shown.pose, shown.bubble, emmaHeight)
                AnimatedContent(shown.revealed, transitionSpec = {
                    (slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(260))) togetherWith fadeOut(tween(140))
                }, label = "answer") { revealed ->
                    if (revealed) QuizRevealCard(shown.question, shown.right)
                    else QuizQuestionView(shown.question, shown.picked, onChoose, onMatched)
                }
            }
            AnimatedVisibility(shown.revealed, enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
                exit = fadeOut(tween(100))) {
                ContinueButton(shown.right, Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp), onContinue)
            }
        }
    }
}

/** "Continue", in the colour of the answer. */
@Composable
private fun ContinueButton(right: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = if (right) Palette.lagoon else Palette.brandBlue
    Box(modifier.fillMaxWidth().softShadow(10.dp, CircleShape).clip(CircleShape).background(color)
        .heightIn(min = 58.dp).semantics { role = Role.Button }.pressable(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(tr("Continue"), style = sans(18, FontWeight.SemiBold), color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

/** The point of the bubble, turned to Emma on the leading side. */
private val Tail = GenericShape { size, direction ->
    val tip = if (direction == LayoutDirection.Rtl) size.width else 0f
    moveTo(size.width - tip, 0f)
    lineTo(tip, size.height / 2)
    lineTo(size.width - tip, size.height)
    close()
}

/** Emma, with what she says in a bubble beside her. A new pose makes her hop; a new line slides in. */
@Composable
fun EmmaSays(pose: EmmaPose, text: String, height: Dp = 128.dp, modifier: Modifier = Modifier) {
    val hop = remember { Animatable(0f) }
    var last by remember { mutableStateOf(pose) }
    LaunchedEffect(pose) {
        if (pose == last) return@LaunchedEffect
        last = pose
        hop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
        hop.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(Images.res(pose.art)), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.height(height).widthIn(max = 128.dp).graphicsLayer { translationY = -10.dp.toPx() * hop.value })
        Box(Modifier.weight(1f)) {
            val shape = RoundedCornerShape(20.dp)
            Box(Modifier.fillMaxWidth().softShadow(8.dp, shape).background(Color.White, shape)
                .animateContentSize().padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }) {
                AnimatedContent(text, transitionSpec = {
                    (slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(260))) togetherWith fadeOut(tween(90))
                }, label = "bubble") { line ->
                    Text(line, style = sans(17, FontWeight.SemiBold), color = Palette.ink, modifier = Modifier.fillMaxWidth())
                }
            }
            Box(Modifier.align(Alignment.CenterStart).offset(x = (-8).dp).size(9.dp, 14.dp).background(Color.White, Tail))
        }
    }
}

/** The hearts left, in a soft pill: a number, or the infinity of a subscriber. It beats when one is lost. */
@Composable
fun LivesPill(modifier: Modifier = Modifier, light: Boolean = false) {
    val label = if (Lives.unlimited) tr("Unlimited lives") else tr("%@ lives left", "${Lives.count}")
    val beat = remember { Animatable(1f) }
    var last by remember { mutableStateOf(Lives.count) }
    LaunchedEffect(Lives.count) {
        val lost = Lives.count < last
        last = Lives.count
        if (!lost) return@LaunchedEffect
        beat.animateTo(1.45f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
        beat.animateTo(1f, spring(dampingRatio = 0.6f))
    }
    Row(modifier.clip(CircleShape).background(if (light) Color.White.copy(alpha = 0.18f) else Palette.coral.copy(alpha = 0.1f))
        .heightIn(min = 32.dp).padding(horizontal = 11.dp).clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        FitImage("bonus_heart", Modifier.size(18.dp).graphicsLayer { scaleX = beat.value; scaleY = beat.value })
        Text(if (Lives.unlimited) "∞" else "${Lives.count}", style = sans(16, FontWeight.Bold),
            color = if (light) Color.White else Palette.ink, maxLines = 1)
    }
}

/** The cross of a page that fills the screen. */
@Composable
fun CloseCross(onClose: () -> Unit) {
    val label = tr("Close")
    IconButton(onClick = { Haptics.tap(); onClose() }, modifier = Modifier.semantics { contentDescription = label }) {
        Icon(Icons.Filled.Close, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

/** The way done through a round, with a shine along its top when it is a level's. */
@Composable
fun RoundBar(fraction: Float, fill: Brush, modifier: Modifier = Modifier, shine: Boolean = false) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "round")
    Box(modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(Palette.line).clearAndSetSemantics {}) {
        Box(Modifier.fillMaxHeight().widthIn(min = 14.dp).fillMaxWidth(shown.coerceIn(0f, 1f)).clip(CircleShape).background(fill)) {
            if (shine) {
                Box(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 3.dp).height(3.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f)))
            }
        }
    }
}

/** A number of the result page: its symbol, the number, what it counts. */
@Composable
fun ResultStat(value: String, label: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.card(20.dp).padding(horizontal = 6.dp, vertical = 14.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        IconDisc(icon, color, 30.dp)
        FitText(value, sans(22, FontWeight.Bold), Palette.ink, minScale = 0.6f)
        FitText(label, sans(12, FontWeight.Medium), Palette.muted, minScale = 0.7f)
    }
}

/** A quiet second choice under the main button ("Later", "Done"). */
@Composable
fun QuietButton(title: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).semantics { role = Role.Button }
        .pressable(haptic = true, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(tr(title), style = sans(16, FontWeight.SemiBold), color = Palette.muted, textAlign = TextAlign.Center)
    }
}

/** A side-to-side shake each time `on` turns true: a wrong answer. */
@Composable
fun Modifier.shake(on: Boolean): Modifier {
    val travel = remember { Animatable(0f) }
    LaunchedEffect(on) {
        travel.snapTo(0f)
        if (on) travel.animateTo(1f, tween(400))
    }
    return graphicsLayer { translationX = 8.dp.toPx() * kotlin.math.sin(travel.value * Math.PI.toFloat() * 4) }
}

/** A symbol on a soft disc of its colour: the icon of a row or a counter (`IconDisc` on iOS). */
@Composable
fun IconDisc(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.48f))
    }
}
