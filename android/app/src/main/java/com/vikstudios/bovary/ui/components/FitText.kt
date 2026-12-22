package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp

/**
 * A text that shrinks to fit its width rather than being cut, down to
 * `minScale` of its size (`.minimumScaleFactor` on iOS). Past that it ends
 * with an ellipsis. On several lines, a word is never split while the text can
 * still shrink; a compound may break after its hyphen ("Dostojewski-Liga").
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
    val shown = if (maxLines > 1) text.replace("-", "-\u200B") else text
    val alignment = if (textAlign == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    BoxWithConstraints(modifier, contentAlignment = alignment) {
        val width = constraints.maxWidth
        val bounded = constraints.hasBoundedWidth
        val size = remember(shown, style, width, maxLines) {
            val full = style.fontSize.value
            if (!bounded || full.isNaN()) return@remember full
            var current = full
            val smallest = full * minScale
            while (current > smallest) {
                val result = measurer.measure(shown, style.copy(fontSize = current.sp), maxLines = maxLines,
                    softWrap = maxLines > 1, constraints = Constraints(maxWidth = width))
                val splitsWord = maxLines > 1 && result.multiParagraph.intrinsics.minIntrinsicWidth > width
                if (!result.hasVisualOverflow && !splitsWord) break
                current -= 1f
            }
            maxOf(current, smallest)
        }
        Text(shown, style = if (size.isNaN()) style else style.copy(fontSize = size.sp), color = color,
            maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Ellipsis, textAlign = textAlign)
    }
}
