package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.ui.Palette

/** The scrolling column of a tab's first screen, under the status bar. */
@Composable
fun TabColumn(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        Column(
            // No status bar inset here: the header's sky runs under it.
            Modifier.fillMaxSize().imePadding().verticalScroll(scroll).wideMargins()
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        StatusBarScrim { scroll.value }
    }
}

/**
 * The page's own color behind the clock and the battery, once the blue header
 * has scrolled away: without it the text of the page runs through them.
 */
@Composable
fun StatusBarScrim(scrolled: () -> Int) {
    Box(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .graphicsLayer { alpha = ((scrolled() - 90.dp.toPx()) / 40.dp.toPx()).coerceIn(0f, 1f) }
            .background(Palette.cream),
    )
}
