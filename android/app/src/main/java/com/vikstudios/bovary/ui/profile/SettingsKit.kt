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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans

/** The frame of a simple settings screen: a scrolling column on cream. */
@Composable
internal fun SimpleScreen(title: String, spacing: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    ScreenFrame(title) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** A titled card of rows, as every part of Settings is drawn. */
@Composable
internal fun Group(title: String?, modifier: Modifier = Modifier, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        if (title != null) CardLabel(title, Modifier.padding(start = 6.dp).semantics { heading() })
        Column(Modifier.fillMaxWidth().card(20.dp), content = content)
        if (footer != null) Text(tr(footer), style = sans(13), color = Palette.muted, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

/** The line between two rows, from where their titles start. */
@Composable
internal fun Line() = Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Palette.line))

/** A symbol in blue (or red) on its own light square, at the start of a row. */
@Composable
internal fun RowSymbol(icon: ImageVector, tint: Color = Palette.brandBlue) {
    Box(Modifier.size(34.dp).background(tint.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** What sits at the end of a row: nothing, the way to another page, or the way out of the app. */
internal enum class RowEnd { NONE, PAGE, LINK }

/** One line of a group: a coloured symbol, its name, and what sits at its end. */
@Composable
internal fun SettingsRow(icon: ImageVector, title: String, end: RowEnd = RowEnd.NONE, destructive: Boolean = false,
                         enabled: Boolean = true, busy: Boolean = false, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val tint = if (destructive) Palette.bad else Palette.brandBlue
    Row(Modifier.fillMaxWidth().semantics { role = Role.Button }.pressable(enabled = enabled, onClick = onClick)
        .graphicsLayer { alpha = if (enabled || busy) 1f else 0.5f }.heightIn(min = 58.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        RowSymbol(icon, tint)
        Text(tr(title), style = sans(16, FontWeight.Medium), color = if (destructive) Palette.bad else Palette.ink,
            modifier = Modifier.weight(1f))
        trailing()
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Palette.brandBlue, strokeWidth = 2.dp)
        when (end) {
            RowEnd.NONE -> Unit
            RowEnd.PAGE -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(22.dp))
            RowEnd.LINK -> Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Palette.muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun InfoDialog(message: String, body: String? = null, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = Palette.cream,
        title = { Text(tr(message), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = body?.let { { Text(tr(it), style = sans(15), color = Palette.ink) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("OK"), color = Palette.brandBlue) } })
}
