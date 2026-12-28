package com.vikstudios.bovary.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How every lesson of the app moves (`ReadingScroll` on iOS): words, speeches,
 * expressions, answers, and the two lessons of the onboarding. A tap brings
 * the next passage under the ones already read, and the page glides just
 * enough to show it: it never goes back up. When the end of a long passage is
 * still under the fold, the tap reads on instead of skipping it.
 */
@Stable
class ReadingScroll internal constructor(
    val state: ScrollState,
    private val scope: CoroutineScope,
    density: Density,
    /** The room above the first passage: the passages are measured from under it. */
    top: Dp,
) {
    private data class Place(val top: Float, val bottom: Float)

    private val places = mutableStateMapOf<Int, Place>()
    private val inset = with(density) { top.toPx() }
    private val margin = with(density) { 24.dp.toPx() }
    private var glide: Job? = null
    private var goal = 0f

    /** The height the button covers at the bottom of the page. */
    internal var covered by mutableIntStateOf(0)

    /** The height of the page the member can really read. */
    private val seen: Float get() = (state.viewportSize - covered).toFloat()

    private val end: Float get() = (places.values.maxOfOrNull { it.bottom } ?: 0f) + inset

    /** Part of what is on the page still waits below the button. */
    val moreBelow: Boolean by derivedStateOf { seen > 0 && end - (state.value + seen) > margin * 1.2f }

    internal fun place(index: Int, top: Float, height: Int) {
        val place = Place(top, top + height)
        if (places[index] != place) places[index] = place
    }

    private val position: Float get() = if (glide?.isActive == true) maxOf(goal, state.value.toFloat()) else state.value.toFloat()

    /** Reads on in what is already on the page. False when its end is in sight. */
    fun readOn(): Boolean {
        if (seen <= 0) return false
        val rest = end + margin - (position + seen)
        if (rest <= margin * 1.2f) return false
        move(position + minOf(rest, seen * 0.72f))
        return true
    }

    /** Shows a passage that was just added, or that grew, with as little movement as possible. */
    fun follow(index: Int) {
        scope.launch {
            // Once it is laid out.
            repeat(3) { withFrameNanos { } }
            val place = places[index] ?: return@launch
            val whole = place.bottom + inset + margin - seen
            val near = place.top + inset - seen * 0.12f
            move(maxOf(position, minOf(whole, near)))
        }
    }

    private fun move(to: Float) {
        val from = state.value
        if (abs(to - from) <= 1) return
        goal = to
        glide?.cancel()
        glide = scope.launch {
            if (reducedMotion) state.scrollTo(to.roundToInt())
            else state.animateScrollTo(to.roundToInt(),
                tween((450 + abs(to - from) / 4).roundToInt().coerceAtMost(850), easing = CubicBezierEasing(0.45f, 0f, 0.15f, 1f)))
        }
    }
}

@Composable
fun rememberReadingScroll(top: Dp): ReadingScroll {
    val state = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    return remember(state, density) { ReadingScroll(state, scope, density, top) }
}

/** One passage of a lesson: it fades in where it stands, and nothing around it moves. A direct child of the page's column. */
@Composable
fun Modifier.readingPassage(index: Int, scroll: ReadingScroll): Modifier = fillMaxWidth()
    .onGloballyPositioned { scroll.place(index, it.positionInParent().y, it.size.height) }
    .rise(if (index == 0) 0.0 else 0.05)

/** The button at the foot of a lesson, always at the same place, on a fade of the page's ground. */
@Composable
fun ReadingFooter(
    title: String,
    scroll: ReadingScroll,
    modifier: Modifier = Modifier,
    button: Modifier = Modifier,
    enabled: Boolean = true,
    ground: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(modifier.fillMaxWidth().onSizeChanged { scroll.covered = (it.height - 16).coerceAtLeast(0) }
        .background(Brush.verticalGradient(0f to ground.copy(alpha = 0f), 0.38f to ground, 1f to ground))
        .wideMargins().padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 10.dp)) {
        PrimaryButton(title, button, enabled = enabled, haptic = false, onClick = onClick)
    }
}

/** The room to keep under the last passage for that button. */
val ReadingRoom = 140.dp
