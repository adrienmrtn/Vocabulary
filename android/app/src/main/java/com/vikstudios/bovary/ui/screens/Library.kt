package com.vikstudios.bovary.ui.screens

import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.WordCollection
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.ToolbarButton
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import java.time.Duration
import java.time.Instant

// Themes

@Composable
fun ThemesScreen() {
    LaunchedEffect(Unit) { Analytics.screen("themes") }
    ScreenFrame("Themes") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tr("The theme colours the Words tab."), style = sans(15), color = Palette.muted)
            ThemeGrid()
        }
    }
}

// Word lists

/** One catalogue word in a list: tap for the detail sheet, bookmark to collect, heart to favourite. */
@Composable
fun WordRow(word: Word, modifier: Modifier = Modifier, caption: String? = null) {
    val saved = UserStore.isSaved(word.text)
    val liked = UserStore.isFavorite(word.text)
    Row(modifier.fillMaxWidth().card().padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.weight(1f).pressable {
            Haptics.tap()
            Nav.present(Sheet.WordDetail(word))
            Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to Analytics.currentScreen))
        },
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(word.text, style = serif(22), color = Palette.ink)
            Text(word.definition, style = sans(15), color = Palette.ink)
            if (caption != null) Text(tr(caption), style = sans(13), color = Palette.muted)
        }
        RowIcon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, saved, "Add to a collection") {
            Haptics.tap()
            Nav.present(Sheet.SaveToCollection(word.text))
        }
        RowIcon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, liked,
            if (liked) "Remove from favorites" else "Add to favorites") {
            Haptics.tap()
            UserStore.toggleFavorite(word.text)
        }
    }
}

@Composable
private fun RowIcon(icon: ImageVector, on: Boolean, label: String, onClick: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(40.dp, 44.dp).semantics { contentDescription = text }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Palette.brandBlue else Palette.ink, modifier = Modifier.size(22.dp))
    }
}

/** The frame shared by the list screens: cream ground, title, an empty message. */
@Composable
fun ListScreen(
    title: String,
    isEmpty: Boolean,
    emptyMessage: String,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    LaunchedEffect(Unit) { Analytics.screen("list: $title", mapOf("empty" to isEmpty)) }
    ScreenFrame(title, actions = actions) {
        if (isEmpty) {
            Text(tr(emptyMessage), style = serif(20, bold = false), color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 120.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
fun FavoritesScreen() {
    val words = UserStore.state.favorites.mapNotNull { Catalog.word(it) }
    ListScreen("Favorites", words.isEmpty(), "Tap the heart on a word to keep it here.") {
        items(words.size, key = { words[it].text }) { WordRow(words[it]) }
    }
}

@Composable
fun HistoryScreen() {
    val entries = UserStore.state.history.filter { Catalog.word(it.lemma) != null }
    ListScreen("History", entries.isEmpty(), "The words you see will be listed here.") {
        items(entries.size, key = { entries[it].lemma }) { index ->
            val entry = entries[index]
            Catalog.word(entry.lemma)?.let { WordRow(it, caption = relative(entry.seenAt)) }
        }
    }
}

/** "3 hours ago", in the app's language. */
fun relative(stamp: String, now: Instant = Instant.now()): String? {
    val date = runCatching { Instant.parse(stamp) }.getOrNull() ?: return null
    val seconds = Duration.between(date, now).seconds.coerceAtLeast(0)
    val formatter = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(Translations.language.locale))
    val (amount, unit) = when {
        seconds < 60 -> seconds to RelativeDateTimeFormatter.RelativeUnit.SECONDS
        seconds < 3600 -> seconds / 60 to RelativeDateTimeFormatter.RelativeUnit.MINUTES
        seconds < 86_400 -> seconds / 3600 to RelativeDateTimeFormatter.RelativeUnit.HOURS
        seconds < 7 * 86_400 -> seconds / 86_400 to RelativeDateTimeFormatter.RelativeUnit.DAYS
        seconds < 30 * 86_400 -> seconds / (7 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.WEEKS
        seconds < 365 * 86_400 -> seconds / (30 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.MONTHS
        else -> seconds / (365 * 86_400) to RelativeDateTimeFormatter.RelativeUnit.YEARS
    }
    return formatter.format(amount.toDouble(), RelativeDateTimeFormatter.Direction.LAST, unit)
}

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
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Color.White) {
            items.forEach { (title, icon, action) ->
                DropdownMenuItem(
                    text = { Text(tr(title), color = if (icon == Icons.Filled.Delete) Palette.bad else Palette.ink) },
                    leadingIcon = icon?.let { { Icon(it, null, tint = if (it == Icons.Filled.Delete) Palette.bad else Palette.ink) } },
                    onClick = { open = false; action() },
                )
            }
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
fun AddButton(label: String, onClick: () -> Unit) {
    val text = tr(label)
    Box(Modifier.size(48.dp).semantics { contentDescription = text }.clip(androidx.compose.foundation.shape.CircleShape)
        .pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Add, null, tint = Palette.brandBlue, modifier = Modifier.size(26.dp))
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
            WithMenu(listOf(Triple("Remove from collection", Icons.Filled.Delete) { UserStore.remove(word.text, id) })) {
                WordRow(word)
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
    ScreenFrame("Add to a collection", showBack = false, actions = { ToolbarButton("Done") { Nav.dismiss() } }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UserStore.state.collections.forEach { collection ->
                val on = UserStore.isSaved(lemma, collection.id)
                ChoicePill(tr(collection.name), Modifier.semantics { selected = on }.pressable {
                    Haptics.select()
                    UserStore.toggleSaved(lemma, collection.id)
                }, hint = count(collection.words.size), fill = if (on) Palette.blueTint else Color.White,
                    stroke = if (on) Palette.brandBlue else Palette.line, strokeWidth = if (on) 2.dp else 1.5.dp) {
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
                        Text(if (entry.partOfSpeech.isEmpty()) entry.definition else "(${entry.partOfSpeech}) ${entry.definition}",
                            style = sans(15), color = Palette.ink)
                    }
                }
            }
        }
    }
}

@Composable
fun AddWordSheet() {
    var word by remember { mutableStateOf("") }
    var definition by remember { mutableStateOf("") }
    // In the abbreviations of the chosen language, as the catalogue writes them.
    val parts = listOf("n.", "v.", "adj.", "adv.").map { tr(it) }
    var part by remember { mutableStateOf(parts[0]) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenFrame("Add a word", showBack = false, actions = {
        ToolbarButton("Save", enabled = word.isNotBlank()) {
            UserStore.addCustomWord(word, part, definition)
            Haptics.success()
            Nav.dismiss(Sheet.AddWord)
        }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.brandBlue, cursorColor = Palette.brandBlue,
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
                        icon = {}) { Text(item) }
                }
            }
        }
    }
}
