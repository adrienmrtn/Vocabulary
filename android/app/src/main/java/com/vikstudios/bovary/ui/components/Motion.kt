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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.ui.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The member asked the system for no animations ("Remove animations"): nothing falls, floats or loops. */
val reducedMotion: Boolean get() = !ValueAnimator.areAnimatorsEnabled()

private class Piece(count: Int) {
    private val angle = Random.nextDouble(-PI * 0.92, -PI * 0.08)
    private val speed = Random.nextDouble(350.0, 1150.0)
    val vx = (cos(angle) * speed).toFloat()
    val vy = (sin(angle) * speed).toFloat()
    /** The even speed it falls at, once the air has stopped it. */
    val fall = Random.nextDouble(210.0, 360.0).toFloat()
    val spin = Random.nextDouble(-143.0, 143.0).toFloat()
    val turn = Random.nextDouble(3.0, 8.0).toFloat()
    val width = Random.nextDouble(7.0, 12.0).toFloat()
    val height = Random.nextDouble(5.0, 9.0).toFloat()
    val color = Random.nextInt(count)
    val phase = Random.nextDouble(0.0, 2 * PI).toFloat()
    val sway = Random.nextDouble(4.0, 16.0).toFloat()
}

private val celebration = listOf(Palette.brandBlue, Palette.skyLight, Palette.accentPink, Palette.sunYellow, Color(0xFFE2574C))

/**
 * Paper that shoots up, slows down in the air and flutters to the bottom of
 * the screen. Each piece fades as it nears the bottom, so the burst ends piece
 * by piece and never all at once in mid-air; then nothing is left on screen.
 * Nothing at all falls with reduced motion. Laid over the page, it never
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
        while (elapsed < LIFE) withFrameNanos { elapsed = (it - start) / 1e9f }
        over = true
    }
    if (over) return
    Canvas(modifier.fillMaxSize()) {
        val unit = 1.dp.toPx()
        val slowed = (1 - exp(-DRAG * elapsed)) / DRAG
        pieces.forEach { piece ->
            val x = size.width * origin.x +
                unit * (piece.vx * slowed + sin(elapsed * 2.4f + piece.phase) * piece.sway * min(1f, elapsed))
            val y = size.height * origin.y + unit * (piece.fall * elapsed + (piece.vy - piece.fall) * slowed)
            // Gone softly over the last fifth of the screen.
            val fade = ((size.height * 0.98f - y) / (size.height * 0.2f)).coerceIn(0f, 1f)
            if (fade <= 0f) return@forEach
            withTransform({
                translate(x, y)
                rotate(Math.toDegrees(piece.phase.toDouble()).toFloat() + piece.spin * elapsed, Offset.Zero)
                // Seen from the side as it turns.
                scale(1f, max(0.15f, abs(cos(piece.turn * elapsed + piece.phase))), Offset.Zero)
            }) {
                val bounds = Size(piece.width * unit, piece.height * unit)
                drawRoundRect(colors[piece.color], Offset(-bounds.width / 2, -bounds.height / 2), bounds,
                    CornerRadius(1.5f * unit), alpha = fade * ((LIFE - elapsed) / 0.8f).coerceIn(0f, 1f))
            }
        }
    }
}

/** The seconds the slowest piece needs to be gone. */
private const val LIFE = 5f

/** How quickly the air stops a piece. */
private const val DRAG = 2.4f
