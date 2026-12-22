package com.vikstudios.bovary.ui.components

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.ui.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The member asked the system for no animations ("Remove animations"): nothing falls, floats or loops. */
val reducedMotion: Boolean get() = !ValueAnimator.areAnimatorsEnabled()

private class Piece(count: Int) {
    val angle = Random.nextDouble(-PI * 0.95, -PI * 0.05).toFloat()
    val speed = Random.nextDouble(280.0, 680.0).toFloat()
    val spin = Random.nextDouble(-515.0, 515.0).toFloat()
    val width = Random.nextDouble(6.0, 11.0).toFloat()
    val height = Random.nextDouble(4.0, 8.0).toFloat()
    val color = Random.nextInt(count)
    val drift = Random.nextDouble(0.0, 2 * PI).toFloat()
    val delay = Random.nextDouble(0.0, 0.12).toFloat()
}

private val celebration = listOf(Palette.brandBlue, Palette.skyLight, Palette.accentPink, Palette.sunYellow, Color(0xFFE2574C))

/**
 * Confetti that bursts once, falls and is gone: nothing stays on screen, and
 * nothing at all falls with reduced motion. Laid over the page, it never
 * catches a tap.
 */
@Composable
fun ConfettiOnce(
    modifier: Modifier = Modifier,
    colors: List<Color> = celebration,
    count: Int = 110,
    /** Where it bursts, as a fraction of the page. */
    origin: Offset = Offset(0.5f, 0.35f),
) {
    if (reducedMotion || colors.isEmpty()) return
    val pieces = remember { List(count) { Piece(colors.size) } }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var over by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (elapsed < DURATION) withFrameNanos { elapsed = (it - start) / 1e9f }
        over = true
    }
    if (over) return
    Canvas(modifier.fillMaxSize()) {
        val fade = ((DURATION - elapsed) / 0.6f).coerceIn(0f, 1f)
        val unit = 1.dp.toPx()
        pieces.forEach { piece ->
            val life = elapsed - piece.delay
            if (life <= 0f) return@forEach
            val x = size.width * origin.x +
                unit * (cos(piece.angle) * piece.speed * life * 0.9f + sin(life * 3 + piece.drift) * 10f)
            val y = size.height * origin.y + unit * (sin(piece.angle) * piece.speed * life + GRAVITY / 2 * life * life)
            if (y > size.height + 24 * unit) return@forEach
            rotate(piece.spin * life, Offset(x, y)) {
                val bounds = Size(piece.width * unit, piece.height * unit)
                drawRoundRect(colors[piece.color], Offset(x - bounds.width / 2, y - bounds.height / 2), bounds,
                    CornerRadius(1.5f * unit), alpha = fade)
            }
        }
    }
}

private const val DURATION = 2.6f
private const val GRAVITY = 950f
