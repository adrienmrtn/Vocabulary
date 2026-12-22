package com.vikstudios.bovary.ui.duels.kit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// What two players face to face are drawn with, and the waits (`DuelElevateKit.swift`).

/** The tints of the play screen (`DuelTheme` on iOS). */
object DuelTheme {
    /** The ground of the score block, and of the band under the question. */
    val scoreBlock = Palette.mist
    val scoreRule = Palette.line
    val timerTrack = Palette.lip
    /** A question still to come. */
    val stripIdle = Palette.line
    val stripRight = DS.success
    val stripWrong = DS.danger
    val scrim = Palette.ink
    val confetti = listOf(DuelPalette.saffron, DuelPalette.coral, DS.accent, stripRight, Palette.plum)
}

/** Seconds since the wait appeared, at each frame; stays at 0 with reduced motion. */
@Composable
private fun waitingTime(): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (reducedMotion) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1e9f }
    }
    return time
}

/** The search around an avatar: waves that widen, an arc that sweeps and a dot in orbit. */
@Composable
fun DuelSearchRadar(modifier: Modifier = Modifier, color: Color = DS.accent, size: Dp = 104.dp) {
    val time by waitingTime()
    Canvas(modifier.size(size)) {
        val radius = this.size.minDimension / 2
        repeat(3) { index ->
            val phase = (time / 2.1f + index / 3f) % 1f
            drawCircle(color.copy(alpha = 0.42f * (1 - phase)), radius * (1 + 0.5f * phase), style = Stroke(2.dp.toPx()))
        }
        val around = radius + 7.dp.toPx()
        drawArc(color, (time * 210) % 360 - 90, 72f, false, Offset(center.x - around, center.y - around),
            Size(around * 2, around * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val turn = -(time * 95) / 180 * PI.toFloat() - PI.toFloat() / 2
        val orbit = radius + 16.dp.toPx()
        drawCircle(color, 4.dp.toPx(), Offset(center.x + orbit * cos(turn), center.y + orbit * sin(turn)))
    }
}

/** Three dots that hop one after the other: "waiting". */
@Composable
fun DuelWaitingDots(modifier: Modifier = Modifier, color: Color = DS.accent, size: Dp = 6.dp) {
    val time by waitingTime()
    Canvas(modifier.size(size * 4.4f, size * 1.7f)) {
        val dot = size.toPx()
        repeat(3) { index ->
            val lift = max(0f, sin(time * 5.2f - index * 0.9f))
            drawCircle(color.copy(alpha = 0.45f + 0.55f * lift), dot / 2,
                Offset(dot / 2 + index * dot * 1.7f, this.size.height - dot / 2 - dot * 0.7f * lift))
        }
    }
}

/** Rings that widen while someone thinks. Still with reduced motion. */
@Composable
fun DuelPulseRings(modifier: Modifier = Modifier, color: Color = DS.accent) {
    val time by waitingTime()
    Canvas(modifier) {
        val radius = size.minDimension / 2
        repeat(3) { index ->
            val life = (time - index * 0.6f).coerceAtLeast(0f) % 1.8f / 1.8f
            drawCircle(color.copy(alpha = 0.35f * (1 - life)), radius * (1 + 1.1f * life), style = Stroke(2.dp.toPx()))
        }
    }
}

/** The disc between two players: "VS", then a number (the seconds left to answer, or 3, 2, 1). */
@Composable
fun DuelVersusBadge(
    modifier: Modifier = Modifier,
    number: Int? = null,
    /** The number is the countdown of the start: it lands from large. */
    counting: Boolean = false,
    /** Turned off: a challenge declined, no opponent. */
    muted: Boolean = false,
    size: Dp = 68.dp,
) {
    // Drawn at its own size whatever the text size: the disc does not grow.
    val scale = LocalDensity.current.fontScale
    fun fitted(share: Float) = (size.value * share / scale).sp
    Box(modifier.size(size).background(if (muted) DS.hairline else DS.accent, CircleShape), Alignment.Center) {
        AnimatedContent(number, transitionSpec = {
            if (counting && targetState != null && !reducedMotion) {
                (scaleIn(tween(220), initialScale = 2.2f) + fadeIn(tween(160))) togetherWith fadeOut(tween(90))
            } else fadeIn(tween(120)) togetherWith fadeOut(tween(90))
        }, contentAlignment = Alignment.Center, label = "versus") { value ->
            Text(value?.toString() ?: "VS", style = sans(20, FontWeight.Bold).copy(
                fontSize = fitted(if (value == null) 0.32f else if (counting) 0.5f else 0.42f), fontFeatureSettings = "tnum"),
                color = if (muted && value == null) DS.inkSecondary else Color.White)
        }
    }
}

/** The green dot of a friend who has the app open. */
@Composable
fun DuelOnlineDot(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(modifier.size(size).background(DS.success, CircleShape).border(maxOf(size * 0.16f, 1.5.dp), DS.surface, CircleShape))
}

/** A player's name, flag and trophies, under the avatar. */
@Composable
fun DuelVersusLabels(handle: String, modifier: Modifier = Modifier, suffix: String = "", trophies: Int? = null) {
    Column(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText("@$handle", slab(20), DS.ink, Modifier.weight(1f, fill = false), minScale = 0.7f)
            if (suffix.isNotEmpty()) Text(suffix, fontSize = 20.sp)
        }
        if (trophies != null) DuelTrophyCount(trophies, color = DS.inkSecondary)
    }
}

/** A player facing another: the ringed avatar, the name and the trophies. */
@Composable
fun DuelVersusCard(avatarId: String?, initial: String, handle: String, modifier: Modifier = Modifier, trophies: Int? = null,
                   ring: Color = DS.accent, online: Boolean = false) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Box {
            DuelAvatar(avatarId, initial, size = 104.dp, ring = ring, ringWidth = 4.dp)
            if (online) DuelOnlineDot(Modifier.align(Alignment.BottomEnd).offset((-4).dp, (-4).dp), 20.dp)
        }
        DuelVersusLabels(handle, trophies = trophies)
    }
}

/** The crown of the winner. */
@Composable
fun DuelCrown(modifier: Modifier = Modifier, color: Color = DuelPalette.saffron) {
    Canvas(modifier.size(28.dp, 21.dp)) {
        val (w, h) = size
        val crown = Path().apply {
            moveTo(w * 0.12f, h * 0.92f)
            lineTo(w * 0.04f, h * 0.24f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.96f, h * 0.24f)
            lineTo(w * 0.88f, h * 0.92f)
            close()
        }
        drawPath(crown, color)
        drawPath(crown, color, style = Stroke(2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

/** The beat of the last seconds of the clock: 1 at rest. */
@Composable
fun duelBeat(active: Boolean): Float {
    if (!active || reducedMotion) return 1f
    val scale by rememberInfiniteTransition(label = "beat").animateFloat(1f, 1.09f,
        infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse), label = "beat")
    return scale
}
