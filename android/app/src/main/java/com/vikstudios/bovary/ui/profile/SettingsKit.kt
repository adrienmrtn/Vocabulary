package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans

/** The frame of a simple settings screen: a scrolling column on cream. */
@Composable
internal fun SimpleScreen(title: String, content: @Composable ColumnScope.() -> Unit) {
    ScreenFrame(title) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp), content = content)
    }
}

/** A group of rows on one card, with its small title above, as a Form section. */
@Composable
internal fun Group(title: String?, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (title != null) {
            Text(tr(title), style = sans(14, FontWeight.SemiBold), color = Palette.brandBlue,
                modifier = Modifier.padding(start = 16.dp).semantics { heading() })
        }
        Column(Modifier.fillMaxWidth().card(16.dp), content = content)
        if (footer != null) Text(tr(footer), style = sans(13), color = Palette.muted, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
internal fun Line() = Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(Palette.line))

@Suppress("FunctionName")
@Composable
internal fun Row_(title: String, value: String? = null, chevron: Boolean = true, color: Color = Palette.ink,
                 enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr(title), style = sans(16), color = if (enabled) color else color.copy(alpha = 0.4f), modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = sans(16), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp))
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Palette.brandBlue, strokeWidth = 2.dp)
        if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun InfoDialog(message: String, body: String? = null, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = Palette.cream,
        title = { Text(tr(message), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = body?.let { { Text(tr(it), style = sans(15), color = Palette.ink) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("OK"), color = Palette.brandBlue) } })
}
