package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.ToolbarButton
import com.vikstudios.bovary.ui.components.AddButton
import com.vikstudios.bovary.ui.components.ListScreen
import com.vikstudios.bovary.ui.components.WithMenu
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

// Own words

@Composable
fun OwnWordsScreen() {
    val entries = UserStore.state.customWords
    ListScreen("Your own words", entries.isEmpty(), "Met a word somewhere? Tap + to add it with your own definition.",
        actions = { AddButton("Add a word") { Nav.present(Sheet.AddWord) } }) {
        items(entries.size, key = { entries[it].id }) { index ->
            val entry = entries[index]
            WithMenu(listOf(Triple("Delete", Icons.Filled.Delete) { UserStore.deleteCustomWord(entry.id) })) {
                Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entry.word, style = serif(22), color = Palette.ink)
                    if (entry.definition.isNotEmpty()) {
                        Text(if (entry.partOfSpeech.isEmpty()) entry.definition else "(${tr(entry.partOfSpeech)}) ${entry.definition}",
                            style = sans(15), color = Palette.ink)
                    }
                }
            }
        }
    }
}

@Composable
fun AddWordSheet() {
    var word by rememberSaveable { mutableStateOf("") }
    var definition by rememberSaveable { mutableStateOf("") }
    // Kept as keys, shown in the abbreviations of the chosen language.
    val parts = listOf("n.", "v.", "adj.", "adv.")
    var part by rememberSaveable { mutableStateOf(parts[0]) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenFrame("Add a word", showBack = false, actions = {
        ToolbarButton("Save", enabled = word.isNotBlank()) {
            UserStore.addCustomWord(word, part, definition)
            Haptics.success()
            Nav.dismiss(Sheet.AddWord)
        }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.brandBlue, cursorColor = Palette.brandBlue,
                unfocusedBorderColor = Palette.lip,
                unfocusedContainerColor = Color.White, focusedContainerColor = Color.White)
            OutlinedTextField(word, { word = it }, singleLine = true, placeholder = { Text(tr("Word")) }, colors = colors,
                shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth().focusRequester(focus))
            OutlinedTextField(definition, { definition = it }, placeholder = { Text(tr("Definition")) }, colors = colors,
                shape = RoundedCornerShape(14.dp), minLines = 2, modifier = Modifier.fillMaxWidth())
            Text(tr("Part of speech"), style = sans(13, FontWeight.Medium), color = Palette.muted)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                parts.forEachIndexed { index, item ->
                    SegmentedButton(selected = part == item, onClick = { Haptics.select(); part = item },
                        shape = SegmentedButtonDefaults.itemShape(index, parts.size),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = Palette.blueTint,
                            activeContentColor = Palette.brandBlue, activeBorderColor = Palette.brandBlue,
                            inactiveContainerColor = Color.White),
                        icon = {}) { Text(tr(item), maxLines = 1) }
                }
            }
        }
    }
}
