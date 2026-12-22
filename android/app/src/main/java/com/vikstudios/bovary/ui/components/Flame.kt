package com.vikstudios.bovary.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Fonts
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import kotlin.math.min
import kotlin.math.sin

/** One day of the streak row: its short label and whether it was active. */
data class WeekDay(val label: String, val done: Boolean)

object WeekDays {
    /** The row shown in onboarding: a first day done, the week ahead. Labels are keys. */
    val firstDay get() = listOf("Tu", "We", "Th", "Fr", "Sa", "Su", "Mo").mapIndexed { index, label ->
        WeekDay(tr(label), index == 0)
    }

    val notStarted get() = firstDay.map { it.copy(done = false) }
}

/** Seven days, oldest first, each with a short label and a tick when it was active. */
@Composable
fun WeekRow(items: List<WeekDay>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { item ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(item.label, style = sans(11, if (item.done) FontWeight.Bold else FontWeight.Medium),
                    color = if (item.done) Palette.ink else Palette.muted, maxLines = 1)
                val scale by animateFloatAsState(if (item.done) 1f else 0.92f, spring(dampingRatio = 0.45f), label = "day")
                Box(Modifier.size(28.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
                    .background(if (item.done) Palette.brandBlue else Palette.line), contentAlignment = Alignment.Center) {
                    if (item.done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

/** Paints a glyph with a vertical gradient, bottom colour first. */
private fun Modifier.gradient(colors: List<Color>): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(colors.reversed()), blendMode = BlendMode.SrcIn)
    }

/**
 * The streak flame. Three layers flicker out of step with each other, a glow
 * breathes behind them and sparks rise. With `lit` false it is a cold grey
 * flame; turning `lit` on makes it catch.
 */
@Composable
fun FlameView(day: Int, lit: Boolean = true, modifier: Modifier = Modifier) {
    val night = Color(0xFF1B2637)
    val catch by animateFloatAsState(if (lit) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 130f), label = "lit")
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(lit) {
        if (!lit) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (true) withFrameMillis { clock.longValue = it - start }
    }
    BoxWithConstraints(modifier.aspectRatio(1f).clearAndSetSemantics {
        contentDescription = tr("Streak flame, day %@", "$day")
    }, contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value)
        val time = clock.longValue / 1000.0
        Box(Modifier.fillMaxSize().background(night, RoundedCornerShape((side * 0.16f).dp)))
        Icon(Icons.Filled.LocalFireDepartment, null, tint = Color(0xFF3A4658),
            modifier = Modifier.size((side * 0.62f).dp).graphicsLayer { alpha = 1f - catch })
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = catch.coerceIn(0f, 1f)
            val scale = 0.35f + 0.65f * catch
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 1f)
        }, contentAlignment = Alignment.Center) {
            Box(Modifier.size((side * 0.92f).dp).graphicsLayer {
                val breathe = 1f + 0.07f * sin(time * 3.1).toFloat()
                scaleX = breathe
                scaleY = breathe
            }.background(Brush.radialGradient(listOf(Color(0xFFFF8A1F).copy(alpha = 0.5f), Color.Transparent)), CircleShape))
            repeat(6) { spark ->
                val progress = ((time * 0.55 + spark / 6.0) % 1.0)
                Box(Modifier
                    .offset(
                        x = (sin(spark * 2.4 + progress * 5) * side * 0.16).dp,
                        y = (side * 0.05 - progress * side * 0.42).dp,
                    )
                    .size((side * 0.03f).dp)
                    .graphicsLayer { alpha = (1 - progress).toFloat() }
                    .background(Color(0xFFFFD84A), CircleShape))
            }
            Tongue(side, 0.62f, 0f, time, 0.0, listOf(Color(0xFFFF4E1A), Color(0xFFFF9A1F)))
            Tongue(side, 0.44f, 0.08f, time, 1.7, listOf(Color(0xFFFF9A1F), Color(0xFFFFC93C)))
            Tongue(side, 0.26f, 0.16f, time, 3.1, listOf(Color(0xFFFFD84A), Color(0xFFFFF3B0)))
        }
        Text(
            "$day",
            fontFamily = Fonts.family, fontWeight = FontWeight.Bold, fontSize = (side * 0.24f).sp,
            color = if (lit) Color.White else Color(0xFFA9B4C6),
            style = androidx.compose.ui.text.TextStyle(
                shadow = Shadow(Color(0xFF9A2E00).copy(alpha = 0.9f * catch.coerceIn(0f, 1f)), Offset(0f, side * 0.03f), 0f)),
            modifier = Modifier.offset(y = (side * 0.2f).dp),
        )
    }
}

/** One tongue of the flame. Two sine waves of unrelated speeds are mixed so the movement never looks like a loop. */
@Composable
private fun Tongue(side: Float, size: Float, lift: Float, time: Double, phase: Double, colors: List<Color>) {
    val sway = (sin(time * 4.3 + phase) * 0.6 + sin(time * 7.9 + phase * 2) * 0.4).toFloat()
    val stretch = (sin(time * 6.1 + phase) * 0.6 + sin(time * 11.3 + phase) * 0.4).toFloat()
    Icon(Icons.Filled.LocalFireDepartment, null, tint = Color.White, modifier = Modifier
        .offset(y = (side * lift).dp)
        .size((side * size).dp)
        .graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = 1f - 0.05f * stretch
            scaleY = 1f + 0.07f * stretch
            rotationZ = 3f * sway
        }
        .gradient(colors))
}
