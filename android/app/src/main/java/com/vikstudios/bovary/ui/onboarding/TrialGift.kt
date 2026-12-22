package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.ConfettiOnce
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.rememberSeconds
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import io.github.jan.supabase.postgrest.from
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// The gift of the end of the onboarding (TrialFlow.swift): a box that waits
// closed among rays that fill the page, and the free trial inside it.

private val gifts = listOf("obj_book" to "Every word", "obj_books" to "Every topic", "obj_trophy" to "Every game")

/**
 * "And the best for last… I have a gift for you." A tap on the
 * box, or on the button, lifts the lid: light pours out, the rays turn gold,
 * confetti bursts once and is gone, and the free trial shows.
 */
@Composable
internal fun TrialGiftPage(days: Int, next: () -> Unit) {
    var opened by rememberSaveable { mutableStateOf(false) }
    // The confetti only bursts as the box opens, not when the page comes back.
    var burst by remember { mutableStateOf(false) }
    val seconds = rememberSeconds()
    val level by animateFloatAsState(if (opened) 1f else 0f,
        if (reducedMotion) tween(200) else spring(dampingRatio = 0.68f, stiffness = 110f), label = "gift")
    val small = LocalConfiguration.current.screenHeightDp < 700
    LaunchedEffect(Unit) { Analytics.track("trial_gift_shown") }
    fun open() {
        if (opened) return
        opened = true
        burst = true
        Haptics.heavy()
        Haptics.success()
        Analytics.track("trial_gift_opened")
    }
    Box(Modifier.fillMaxSize()) {
        GiftRays({ level }, seconds)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = OnboardingLayout.side).padding(bottom = 4.dp)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = maxHeight)
                    .padding(top = if (small) 6.dp else 20.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                    AnimatedContent(opened, transitionSpec = {
                        (fadeIn(tween(350)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(150))
                    }, label = "heading") { open ->
                        Box(Modifier.fillMaxWidth().heightIn(min = if (small) 150.dp else 190.dp)) {
                            if (open) GiftHeading(days) else GiftAnnouncement()
                        }
                    }
                    GiftScene({ level }, seconds, if (small) 0.78f else 1f,
                        label = if (opened) tr("All of Bovary free for %@ days", "$days") else tr("Tap to open your gift"),
                        onOpen = if (opened) null else fun() { open() })
                    AnimatedVisibility(opened, enter = fadeIn(tween(400)) + slideInVertically { it / 4 }) { GiftContents() }
                }
            }
            PrimaryButton(if (opened) "Claim my gift" else "Open my surprise", haptic = false,
                onClick = { if (opened) next() else open() })
            Box(Modifier.fillMaxWidth().heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                if (opened) Text(tr("No commitment. Cancel anytime."), style = sans(14), color = Palette.muted,
                    textAlign = TextAlign.Center)
            }
        }
        if (burst) ConfettiOnce(Modifier.fillMaxSize(), origin = Offset(0.5f, 0.42f))
    }
}

/** Before: Bovary announces the gift. */
@Composable
private fun GiftAnnouncement() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Mascot(104.dp, "gift")
        Column(Modifier.rise(0.05), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("And the best for last…"), style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Text(tr("I have a gift for you."), style = sans(19).copy(lineHeight = 26.sp), color = Palette.muted,
                textAlign = TextAlign.Center)
        }
    }
}

/** After: what the box held. */
@Composable
private fun GiftHeading(days: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("BOVARY PREMIUM"), style = sans(13, FontWeight.Bold).tracked(1f), color = Palette.brandBlue)
        Text(tr("All of Bovary free for %@ days", "$days"), style = slab(34).copy(lineHeight = 41.sp), color = Palette.ink,
            textAlign = TextAlign.Center, modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            })
    }
}

/** What the trial opens, in three pictures. */
@Composable
private fun GiftContents() {
    val shape = RoundedCornerShape(24.dp)
    Row(Modifier.fillMaxWidth().softShadow(14.dp, shape, 0.1f).background(Color.White, shape)
        .padding(horizontal = 14.dp, vertical = 16.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        gifts.forEach { (art, title) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FitImage(art, Modifier.size(46.dp))
                FitText(tr(title), sans(13, FontWeight.SemiBold), Palette.ink, smallest = 0.7f)
            }
        }
    }
}

// The drawing

/** The box among its sparkles: it rocks a little while it waits, and opens at a tap. */
@Composable
private fun GiftScene(level: () -> Float, seconds: FloatState, scale: Float, label: String, onOpen: (() -> Unit)?) {
    Box(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .then(if (onOpen != null) Modifier.pressable(ripple = false, haptic = false, onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = label
                if (onOpen != null) {
                    role = Role.Button
                    onClick { onOpen(); true }
                }
            }
            .padding(top = 64.dp * scale),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(190.dp * scale, 200.dp * scale).graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationZ = 2.4f * sin(seconds.floatValue * PI.toFloat() / 0.55f) * (1 - level()).coerceIn(0f, 1f)
        }) { drawGiftBox(level()) }
        Canvas(Modifier.matchParentSize()) {
            val open = level().coerceIn(0f, 1f)
            val color = lerp(Palette.brandBlue.copy(alpha = 0.45f), Palette.sunYellow, open)
            val beat = 0.95f + 0.2f * sin(seconds.floatValue * PI.toFloat() / 1.3f)
            for ((side, x, y) in sparkles) {
                drawSparkle(center + Offset(x.dp.toPx(), y.dp.toPx()) * scale, side.dp.toPx() * beat / 2, color)
            }
        }
    }
}

/** The side of each sparkle around the box, and its place from the middle of it, in dp. */
private val sparkles = listOf(Triple(22f, -122f, -66f), Triple(16f, 112f, -92f), Triple(14f, 126f, 12f), Triple(12f, -106f, 40f))

/** A four-pointed star with hollow sides. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(center.x, center.y - radius)
        for (quarter in 1..4) {
            val angle = quarter * PI.toFloat() / 2 - PI.toFloat() / 2
            quadraticTo(center.x, center.y, center.x + radius * cos(angle), center.y + radius * sin(angle))
        }
        close()
    }, color)
}

/** A corner of the box in the space of a unit cube. */
private class Corner(val x: Float, val y: Float, val z: Float)

private val boxLine = Color(0xFF14264D)
private val ribbon = Color(0xFFE2574C)
private val ribbonShade = Color(0xFFB93F37)

/** How tall the box is, the height of its lid and how far the lid reaches past it, for a side of 1. */
private const val BODY = 0.82f
private const val TOP = 1.02f
private const val RIM = 0.07f

/** Where a corner falls, in isometric view: (1, 1, 0), the nearest one, is at the bottom. */
private fun DrawScope.spot(corner: Corner): Offset {
    val unit = size.width / 1.732f
    return Offset(size.width / 2 + (corner.x - corner.y) * 0.866f * unit,
        size.height - unit + (corner.x + corner.y) * 0.5f * unit - corner.z * unit)
}

/** A flat face of the box, outlined. */
private fun DrawScope.face(color: Color, vararg corners: Corner) {
    val path = Path().apply {
        corners.forEachIndexed { index, corner ->
            val spot = spot(corner)
            if (index == 0) moveTo(spot.x, spot.y) else lineTo(spot.x, spot.y)
        }
        close()
    }
    drawPath(path, color)
    drawPath(path, boxLine, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
}

/** The two sides the eye sees between two heights, `reach` past the unit square, each with its ribbon. */
private fun DrawScope.sides(from: Float, to: Float, reach: Float, left: Color, right: Color) {
    val near = 1 + reach
    val far = -reach
    fun leftSide(color: Color, a: Float, b: Float) =
        face(color, Corner(a, near, from), Corner(b, near, from), Corner(b, near, to), Corner(a, near, to))
    fun rightSide(color: Color, a: Float, b: Float) =
        face(color, Corner(near, a, from), Corner(near, b, from), Corner(near, b, to), Corner(near, a, to))
    leftSide(left, far, near)
    rightSide(right, near, far)
    leftSide(ribbon, 0.4f, 0.6f)
    rightSide(ribbonShade, 0.6f, 0.4f)
}

/** The gift, navy with a red ribbon. Closed (0), it waits; opened (1), the lid is up and light comes out. */
private fun DrawScope.drawGiftBox(open: Float) {
    val foot = spot(Corner(0.5f, 0.5f, 0f))
    val reach = size.width * 0.62f
    // Its shadow: a soft round one, flattened by the view.
    scale(1f, 0.55f, foot) {
        drawCircle(Brush.radialGradient(listOf(Palette.blueDark.copy(alpha = 0.3f), Color.Transparent), foot, reach), reach, foot)
    }
    // The inside, then the two sides.
    face(boxLine, Corner(0f, 0f, BODY), Corner(1f, 0f, BODY), Corner(1f, 1f, BODY), Corner(0f, 1f, BODY))
    sides(0f, BODY, 0f, Palette.brandBlue, Palette.blueDark)
    if (open > 0f) {
        // Screened: light on the navy walls instead of a muddy yellow veil.
        val lamp = center - Offset(0f, size.height * 0.22f)
        val glow = size.width * 0.44f
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFF1C9), 0.5f to Palette.sunYellow.copy(alpha = 0.55f),
            1f to Palette.sunYellow.copy(alpha = 0f), center = lamp, radius = glow), glow, lamp,
            alpha = open.coerceIn(0f, 1f), blendMode = BlendMode.Screen)
    }
    withTransform({
        translate(size.width * 0.053f * open, -size.height * 0.42f * open)
        rotate(-11f * open)
    }) { drawLid() }
}

private fun DrawScope.drawLid() {
    val far = -RIM
    val near = 1 + RIM
    sides(BODY, TOP, RIM, Color(0xFF3F69C2), Color(0xFF2A4C99))
    fun top(color: Color, x: ClosedFloatingPointRange<Float>, y: ClosedFloatingPointRange<Float>) = face(color,
        Corner(x.start, y.start, TOP), Corner(x.endInclusive, y.start, TOP),
        Corner(x.endInclusive, y.endInclusive, TOP), Corner(x.start, y.endInclusive, TOP))
    top(Color(0xFF5580D6), far..near, far..near)
    top(ribbon, far..near, 0.4f..0.6f)
    top(ribbon, 0.4f..0.6f, far..near)
    // The bow: two loops, two tails and the knot.
    val knot = spot(Corner(0.5f, 0.5f, TOP))
    val unit = size.width / 190f
    val bow = Path()
    for (side in listOf(-1, 1)) {
        bow.moveTo(knot.x, knot.y)
        bow.cubicTo(knot.x + side * 62 * unit, knot.y - 58 * unit, knot.x + side * 74 * unit, knot.y + 6 * unit, knot.x, knot.y)
        bow.close()
        bow.moveTo(knot.x, knot.y)
        bow.lineTo(knot.x + side * 26 * unit, knot.y + 26 * unit)
        bow.lineTo(knot.x + side * 9 * unit, knot.y + 23 * unit)
        bow.close()
    }
    bow.addOval(Rect(knot.x - 10 * unit, knot.y - 9 * unit, knot.x + 10 * unit, knot.y + 8 * unit))
    drawPath(bow, Color(0xFFF27A6E))
    drawPath(bow, boxLine, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
}

private const val RAYS = 14

/** Wide rays over the whole page, one turn in seventy seconds, blue then gold once the box is open. */
@Composable
private fun GiftRays(level: () -> Float, seconds: FloatState) {
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        val open = level().coerceIn(0f, 1f)
        val color = lerp(Palette.brandBlue.copy(alpha = 0.12f), Palette.sunYellow.copy(alpha = 0.24f), open)
        // Past the corners, so that the rays reach the edges at any angle.
        val radius = hypot(size.width, size.height)
        val half = PI.toFloat() / RAYS * 0.42f
        val rays = Path()
        for (index in 0 until RAYS) {
            val angle = index * 2 * PI.toFloat() / RAYS
            rays.moveTo(center.x, center.y)
            rays.lineTo(center.x + radius * cos(angle - half), center.y + radius * sin(angle - half))
            rays.lineTo(center.x + radius * cos(angle + half), center.y + radius * sin(angle + half))
            rays.close()
        }
        rotate(seconds.floatValue * 360f / 70f) {
            drawPath(rays, Brush.radialGradient(0f to color, 0.5f to color.copy(alpha = color.alpha * 0.85f),
                1f to color.copy(alpha = 0f), center = center, radius = 480.dp.toPx()))
        }
    }
}
