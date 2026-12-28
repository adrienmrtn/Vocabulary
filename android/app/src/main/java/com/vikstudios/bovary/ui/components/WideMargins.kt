package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The pages are drawn for a phone. On a tablet or an open foldable, the text
// and the buttons stay in a column in the middle, while the colours and the
// scrolling go on to the edges. (`WideScreens.swift` on iOS.)

/** The widest the content of a page gets. */
val PageWidth = 680.dp

/** The width of the sheet around the content, when it is narrower than the screen. */
val LocalPanelWidth = compositionLocalOf<Dp?> { null }

/**
 * Keeps what follows in a column of at most `max`, in the middle. Placed after
 * the background or the scroll, which still fill the screen. Does nothing on a
 * phone, nor inside a page already in its column.
 */
fun Modifier.wideMargins(max: Dp = PageWidth): Modifier = layout { measurable, constraints ->
    val limit = max.roundToPx()
    if (!constraints.hasBoundedWidth || constraints.maxWidth <= limit) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val placeable = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, limit), maxWidth = limit))
        layout(constraints.maxWidth, placeable.height) { placeable.place((constraints.maxWidth - placeable.width) / 2, 0) }
    }
}

/** The empty space on each side of that column. */
@Composable
fun pageMargin(): Dp {
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return ((LocalPanelWidth.current ?: window) - PageWidth).coerceAtLeast(0.dp) / 2
}

/** The padding of a list whose rows keep to the column, while the list itself scrolls from edge to edge. */
@Composable
fun widePadding(side: Dp = 20.dp, top: Dp = 0.dp, bottom: Dp = 0.dp): PaddingValues {
    val margin = pageMargin()
    return PaddingValues(start = side + margin, end = side + margin, top = top, bottom = bottom)
}
