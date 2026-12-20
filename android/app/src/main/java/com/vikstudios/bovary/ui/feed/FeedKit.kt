package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.ui.TabBarLayout
import com.vikstudios.bovary.ui.components.pressable

/** The app's accents, shared by the answers, the expressions and their stories (`Theme.swift`). */
object Accents {
    val coral = Color(0xFFF04E37)
    val lagoon = Color(0xFF2BB3A3)
    val sky = Color(0xFF4FA3D9)
    val amber = Color(0xFFF5A623)
    val plum = Color(0xFF7B3F98)
    /** The grey of the definitions on the white pages. */
    val slate = Color(0xFF5C5753)
}

/**
 * A text that shrinks to fit its width rather than being cut, down to
 * `minScale` of its size (`.minimumScaleFactor` on iOS). Past that it ends
 * with an ellipsis.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minScale: Float = 0.5f,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Center,
) {
    val measurer = rememberTextMeasurer()
    val alignment = if (textAlign == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    BoxWithConstraints(modifier, contentAlignment = alignment) {
        val width = constraints.maxWidth
        val bounded = constraints.hasBoundedWidth
        val size = remember(text, style, width, maxLines) {
            val full = style.fontSize.value
            if (!bounded || full.isNaN()) return@remember full
            var current = full
            val smallest = full * minScale
            while (current > smallest) {
                val result = measurer.measure(text, style.copy(fontSize = current.sp), maxLines = maxLines,
                    softWrap = maxLines > 1, constraints = Constraints(maxWidth = width))
                if (!result.hasVisualOverflow) break
                current -= 1f
            }
            maxOf(current, smallest)
        }
        Text(text, style = if (size.isNaN()) style else style.copy(fontSize = size.sp), color = color,
            maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Ellipsis, textAlign = textAlign)
    }
}

/** The space a feed page keeps free at the bottom, so its last row sits above the floating tab bar. */
@Composable
fun feedBottomRoom(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + TabBarLayout.space

/** The space a feed page keeps free at the top, under the feed's own bar. */
@Composable
fun feedTopRoom(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp

/** Flexible space in a feed page, never less than `min`. */
@Composable
fun ColumnScope.FeedSpacer(min: Dp) {
    Spacer(Modifier.heightIn(min = min).weight(1f))
}

/** The small arrow at the foot of a question page: there is more below. */
@Composable
fun MoreBelow(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Filled.KeyboardArrowDown, null, tint = color.copy(alpha = 0.35f), modifier = modifier.size(34.dp))
}

/** A symbol on a soft disc of its colour: the icon of a row or a counter (`IconDisc` on iOS). */
@Composable
fun IconDisc(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.48f))
    }
}

/**
 * One answer of a question. Before the choice: a quiet row with a thin edge.
 * After it: the right answer turns lagoon, a wrong choice coral, the others fade.
 */
@Composable
fun AnswerRow(
    text: String,
    revealed: Boolean,
    isAnswer: Boolean,
    isPicked: Boolean,
    /** The colour of the text before the choice; the others fade to half of it. */
    ink: Color,
    idleFill: Color,
    idleStroke: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    minHeight: Dp = 54.dp,
    horizontal: Dp = 18.dp,
    vertical: Dp = 12.dp,
    maxLines: Int = 3,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val fill = when {
        !revealed -> idleFill
        isAnswer -> Accents.lagoon
        isPicked -> Accents.coral
        else -> idleFill
    }
    val color = when {
        !revealed -> ink
        isAnswer || isPicked -> Color.White
        else -> ink.copy(alpha = 0.5f)
    }
    val scale by animateFloatAsState(if (revealed && isPicked && isAnswer) 1.03f else 1f,
        spring(dampingRatio = 0.6f), label = "answer")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill, shape)
            .border(1.5.dp, if (revealed) Color.Transparent else idleStroke, shape)
            .pressable(enabled = !revealed, onClick = onClick)
            .padding(horizontal = horizontal, vertical = vertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (maxLines == 1) {
            FitText(text, style, color, Modifier.weight(1f), minScale = 0.8f, textAlign = TextAlign.Start)
        } else {
            Text(text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
        }
        if (revealed && isAnswer) {
            Icon(Icons.Filled.CheckCircle, null, tint = color, modifier = Modifier.size(22.dp))
        } else if (revealed && isPicked) {
            Icon(Icons.Filled.Cancel, null, tint = color, modifier = Modifier.size(22.dp))
        }
    }
}
