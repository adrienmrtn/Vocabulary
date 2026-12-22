package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.sans

/** A screen still to be ported. Gone once the last one is. */
@Composable
fun Placeholder(title: String) = ScreenFrame(title) {
    Text(tr("Nothing here yet"), style = sans(17), color = Palette.muted, modifier = Modifier.align(Alignment.Center).padding(32.dp))
}
