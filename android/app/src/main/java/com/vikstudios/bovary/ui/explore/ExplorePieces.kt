package com.vikstudios.bovary.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.ReadTick
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab

/** Runs to the edges of the page, past the margins of the column it is in. */
private fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val wide = constraints.maxWidth + side.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-side.roundToPx(), 0) }
}

/** The four sections of Explore, side by side: a drawing of the kit and the name. The open one is filled in blue. */
@Composable
internal fun SectionSwitch(selection: ExploreFilter, modifier: Modifier = Modifier, onSelect: (ExploreFilter) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    // One height for the four names, whichever had to shrink.
    val line = with(LocalDensity.current) { 18.sp.toDp() }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ExploreFilter.entries.forEach { option ->
            val on = option == selection
            Column(
                Modifier.weight(1f).softShadow(if (on) 8.dp else 4.dp, shape, if (on) 0.25f else 0.08f).clip(shape)
                    .background(if (on) Palette.brandBlue else Color.White)
                    .border(1.dp, if (on) Color.Transparent else Palette.line, shape)
                    .semantics { role = Role.Tab; selected = on }
                    .pressable { if (!on) { Haptics.select(); onSelect(option) } }
                    .padding(vertical = 10.dp, horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // On the blue tile a pale disc keeps the blue drawings visible.
                FitImage(option.art, Modifier.size(34.dp).drawBehind {
                    if (on) drawCircle(Color.White.copy(alpha = 0.92f), 21.dp.toPx())
                }.padding(if (on) 2.dp else 0.dp))
                FitText(tr(option.title), sans(13, FontWeight.Bold), if (on) Color.White else Palette.ink,
                    Modifier.fillMaxWidth().height(line), minScale = 0.5f)
            }
        }
    }
}

@Composable
internal fun SearchField(query: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 50.dp).softShadow(6.dp, CircleShape, 0.08f).clip(CircleShape)
            .background(Color.White).border(1.dp, Palette.line, CircleShape).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = Palette.muted)
        BasicTextField(query, onChange, singleLine = true, textStyle = sans(16).copy(color = Palette.ink),
            cursorBrush = SolidColor(Palette.brandBlue),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(tr("Search"), style = sans(16), color = Palette.muted, maxLines = 1)
                    field()
                }
            })
        if (query.isNotEmpty()) {
            val label = tr("Close")
            IconButton({ onChange("") }, Modifier.semantics { contentDescription = label }) {
                Icon(Icons.Filled.Cancel, null, tint = Palette.muted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** What a section is about: a drawing, a title and a line, on soft blue. The texts are keys of the strings files. */
@Composable
internal fun SectionIntro(art: String, title: String, line: String) {
    Row(Modifier.fillMaxWidth().background(Palette.blueTint, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        FitImage(art, Modifier.size(56.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr(title), style = slab(19), color = Palette.ink, modifier = Modifier.semantics { heading() })
            Text(tr(line), style = sans(14), color = Palette.muted)
        }
    }
}

/**
 * A row of chips that narrows a section: "All" and each era, author or theme,
 * by id and by label already translated. A tap on the open one opens all again.
 */
@Composable
internal fun FacetChips(options: List<Pair<String, String>>, selection: String?, onSelect: (String?) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().bleed(20.dp), contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf<Pair<String?, String>>(null to tr("All")) + options, key = { it.first ?: "\u0000all" }) { (id, label) ->
            val on = id == selection
            Box(
                Modifier.minimumInteractiveComponentSize().heightIn(min = 36.dp).clip(CircleShape)
                    .background(if (on) Palette.blueDark else Color.White)
                    .border(1.dp, if (on) Color.Transparent else Palette.line, CircleShape)
                    .semantics { role = Role.Button; selected = on }
                    .pressable { Haptics.select(); onSelect(if (on) null else id) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = sans(14, FontWeight.SemiBold), color = if (on) Color.White else Palette.ink, maxLines = 1)
            }
        }
    }
}

/** The title of a group in a list, already translated. */
@Composable
internal fun GroupTitle(text: String) {
    Text(text, style = slab(20), color = Palette.ink,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).semantics { heading() })
}

/** "Already read", at the end of a title: opens the stories read. */
@Composable
internal fun AlreadyReadLink(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.minimumInteractiveComponentSize().heightIn(min = 32.dp).clip(CircleShape).background(Palette.blueTint)
            .semantics { role = Role.Button }.pressable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Icons.Filled.CheckCircle, null, tint = Palette.brandBlue, modifier = Modifier.size(15.dp))
        Text(tr("Already read"), style = sans(14, FontWeight.Bold), color = Palette.brandBlue, maxLines = 1)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.brandBlue, modifier = Modifier.size(16.dp))
    }
}

/** The card of a story in a list: a picture, its texts, the green tick once read, a chevron. */
@Composable
private fun StoryRow(
    read: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
    texts: @Composable ColumnScope.() -> Unit,
) {
    // With large text the tick goes under the texts, so they keep their width.
    val roomy = LocalDensity.current.fontScale <= 1.1f
    Row(modifier.fillMaxWidth().card().semantics { role = Role.Button }.pressable(haptic = true, onClick = onClick)
        .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        picture()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            texts()
            if (read && !roomy) ReadTick()
        }
        if (read && roomy) ReadTick()
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(22.dp))
    }
}

/** One lesson in a list: its picture, who said it, its title, and for a word its short meaning. */
@Composable
internal fun LessonRow(lesson: Lesson, read: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    StoryRow(read, modifier, onClick, { LessonThumb(lesson) }) {
        if (!lesson.isWord) {
            Text(lesson.hand, style = sans(13, FontWeight.Medium), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(lesson.title, style = serif(if (lesson.isWord) 21 else 17), color = Palette.ink, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        lesson.definition?.let {
            Text(it, style = sans(14), color = Palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** An expression in a list: the world it was born in, the words, and what they mean. */
@Composable
internal fun IdiomRow(item: Idiom, read: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    StoryRow(read, modifier, onClick, {
        FitImage(IdiomTheme.art(item.theme),
            Modifier.size(64.dp).background(Palette.blueTint, RoundedCornerShape(16.dp)).padding(10.dp))
    }) {
        if (item.era.isNotEmpty()) {
            Text(item.era, style = sans(12, FontWeight.SemiBold), color = Palette.brandBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(item.expression, style = serif(18), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(item.meaning, style = sans(14), color = Palette.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Everything of a list was read: a word of praise, and where the stories went. */
@Composable
internal fun AllRead() {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FitImage("mascot_cheer", Modifier.size(138.dp).pop())
        Text(tr("You've read them all!"), style = serif(20), color = Palette.ink, textAlign = TextAlign.Center)
        Text(tr("Find them again in Already read."), style = sans(15), color = Palette.muted, textAlign = TextAlign.Center)
    }
}

/** Nothing matches the search, or the language has none of these. */
@Composable
internal fun NothingHere() {
    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FitImage("mascot_think", Modifier.height(150.dp))
        Text(tr("Nothing here yet"), style = serif(20), color = Palette.muted, textAlign = TextAlign.Center)
    }
}
