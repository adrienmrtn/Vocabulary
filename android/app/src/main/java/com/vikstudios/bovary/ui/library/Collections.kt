package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.WordCollection
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.ToolbarButton
import com.vikstudios.bovary.ui.components.ActionMenu
import com.vikstudios.bovary.ui.components.AddButton
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.ConfirmDialog
import com.vikstudios.bovary.ui.components.ListScreen
import com.vikstudios.bovary.ui.components.NameDialog
import com.vikstudios.bovary.ui.components.WithMenu
import com.vikstudios.bovary.ui.components.WordRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

private fun count(words: Int) = if (words == 1) tr("1 word") else tr("%@ words", "$words")

@Composable
fun CollectionsScreen() {
    val collections = UserStore.state.collections
    var asking by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<WordCollection?>(null) }
    var deleting by remember { mutableStateOf<WordCollection?>(null) }
    ListScreen("Collections", collections.isEmpty(), "Group words your own way. Tap + to make your first collection.",
        actions = { AddButton("New collection") { asking = true } }) {
        items(collections.size, key = { collections[it].id }) { index ->
            val collection = collections[index]
            WithMenu(listOf(
                Triple("Rename", Icons.Filled.Edit) { renaming = collection },
                Triple("Delete", Icons.Filled.Delete) { deleting = collection },
            ), onClick = { Nav.push(Screen.Collection(collection.id)) }) {
                Row(Modifier.fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr(collection.name), style = serif(22), color = Palette.ink)
                        Text(count(collection.words.size), style = sans(14), color = Palette.muted)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
    if (asking) {
        NameDialog("New collection", "Name", "Create", onDismiss = { asking = false }) { name ->
            asking = false
            if (UserStore.addCollection(name) != null) Haptics.success()
        }
    }
    renaming?.let { collection ->
        NameDialog("Rename", "New name", "Save", initial = tr(collection.name), onDismiss = { renaming = null }) { name ->
            renaming = null
            UserStore.renameCollection(collection.id, name)
            Haptics.success()
        }
    }
    deleting?.let { collection ->
        ConfirmDialog("Delete this collection?", "Delete", onDismiss = { deleting = null }) {
            deleting = null
            UserStore.deleteCollection(collection.id)
            Haptics.success()
        }
    }
}

@Composable
fun CollectionScreen(id: String) {
    val collection = UserStore.state.collections.firstOrNull { it.id == id }
    val words = (collection?.words ?: emptyList()).mapNotNull { Catalog.word(it) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    ListScreen(collection?.name ?: "Collection", words.isEmpty(),
        "Tap the bookmark on a word to save it, or add words from any list.",
        actions = {
            val label = tr("Collection")
            Box {
                Box(Modifier.size(48.dp).semantics { contentDescription = label }.clip(androidx.compose.foundation.shape.CircleShape)
                    .pressable { menu = true },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MoreVert, null, tint = Palette.brandBlue)
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }, containerColor = Color.White) {
                    DropdownMenuItem(text = { Text(tr("Rename")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menu = false; renaming = true })
                    DropdownMenuItem(text = { Text(tr("Delete collection"), color = Palette.bad) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Palette.bad) },
                        onClick = { menu = false; deleting = true })
                }
            }
        }) {
        items(words.size, key = { words[it].text }) { index ->
            val word = words[index]
            var open by remember { mutableStateOf(false) }
            // The row's own long press: a menu around it would never hear one, as the row takes the touch.
            Box {
                WordRow(word, onLongClick = { Haptics.select(); open = true })
                ActionMenu(open, listOf(Triple("Remove from collection", Icons.Filled.Delete) {
                    UserStore.remove(word.text, id)
                })) { open = false }
            }
        }
    }
    if (renaming) {
        NameDialog("Rename", "New name", "Save", initial = tr(collection?.name ?: ""), onDismiss = { renaming = false }) { name ->
            renaming = false
            UserStore.renameCollection(id, name)
            Haptics.success()
        }
    }
    if (deleting) {
        ConfirmDialog("Delete this collection?", "Delete", onDismiss = { deleting = false }) {
            deleting = false
            UserStore.deleteCollection(id)
            Haptics.success()
            Nav.back()
        }
    }
}

/**
 * The sheet behind every bookmark: the member's collections, ticked when the
 * word is in them. A tap puts the word in or takes it out; the last row makes
 * a new collection and puts the word in it.
 */
@Composable
fun SaveToCollectionSheet(lemma: String) {
    var asking by remember { mutableStateOf(false) }
    // As tall as its rows, no more: a long list scrolls. (22 dp more for the handle above.)
    ScreenFrame("Add to a collection", Modifier.heightIn(max = 458.dp), showBack = false, compact = true, actions = { ToolbarButton("Done") { Nav.dismiss() } }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UserStore.state.collections.forEach { collection ->
                val on = UserStore.isSaved(lemma, collection.id)
                ChoicePill(tr(collection.name), Modifier.semantics { role = Role.Checkbox; selected = on }.pressable {
                    Haptics.select()
                    UserStore.toggleSaved(lemma, collection.id)
                }, hint = count(collection.words.size), fill = if (on) Palette.blueTint else Palette.mist,
                    stroke = if (on) Palette.brandBlue else Color.Transparent, strokeWidth = if (on) 2.dp else 1.5.dp) {
                    ChoiceMark(on, multiple = true)
                }
            }
            ChoicePill(tr("New collection"), Modifier.pressable { Haptics.tap(); asking = true },
                fill = Palette.blueTint, stroke = Palette.blueTint) {
                Icon(Icons.Filled.Add, null, tint = Palette.brandBlue, modifier = Modifier.size(26.dp))
            }
        }
    }
    if (asking) {
        NameDialog("New collection", "Name", "Create", onDismiss = { asking = false }) { name ->
            asking = false
            UserStore.addCollection(name)?.let { id ->
                UserStore.toggleSaved(lemma, id)
                Haptics.success()
            }
        }
    }
}
