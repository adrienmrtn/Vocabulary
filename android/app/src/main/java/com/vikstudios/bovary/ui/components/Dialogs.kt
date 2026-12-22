package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans

// Collections

/** A row that opens a menu on a long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WithMenu(
    items: List<Triple<String, ImageVector?, () -> Unit>>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(),
        onLongClick = { Haptics.select(); open = true }, onClick = { onClick?.invoke() })) {
        content()
        ActionMenu(open, items) { open = false }
    }
}

/** The menu itself, for a row that opens it from its own long press. */
@Composable
fun ActionMenu(open: Boolean, items: List<Triple<String, ImageVector?, () -> Unit>>, onDismiss: () -> Unit) {
    DropdownMenu(open, onDismissRequest = onDismiss, containerColor = Color.White) {
        items.forEach { (title, icon, action) ->
            DropdownMenuItem(
                text = { Text(tr(title), color = if (icon == Icons.Filled.Delete) Palette.bad else Palette.ink) },
                leadingIcon = icon?.let { { Icon(it, null, tint = if (it == Icons.Filled.Delete) Palette.bad else Palette.ink) } },
                onClick = { onDismiss(); action() },
            )
        }
    }
}

/** A dialog that asks for a name, as an alert with a text field does on iOS. */
@Composable
fun NameDialog(title: String, placeholder: String, confirm: String, initial: String = "", onDismiss: () -> Unit,
               onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.cream,
        title = { Text(tr(title), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = {
            OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text(tr(placeholder)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.brandBlue, cursorColor = Palette.brandBlue),
                modifier = Modifier.focusRequester(focus))
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(tr(confirm), color = Palette.brandBlue) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = Palette.muted) } },
    )
}

/** A question before something that cannot be undone. */
@Composable
fun ConfirmDialog(title: String, confirm: String, message: String? = null, destructive: Boolean = true,
                  onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.cream,
        title = { Text(tr(title), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = message?.let { { Text(tr(it), style = sans(15), color = Palette.ink) } },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(tr(confirm), color = if (destructive) Palette.bad else Palette.brandBlue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = Palette.muted) } },
    )
}
