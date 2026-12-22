package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.GlossaryEntry
import com.vikstudios.bovary.data.WordPiece
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.launch

private const val SCHEME = "bovary-note:"
/** Bold, underlined, on a touch of blue: it reads as something to tap. */
private val termStyle = TextLinkStyles(SpanStyle(color = Palette.brandBlue, fontWeight = FontWeight.Bold,
    background = Palette.brandBlue.copy(alpha = 0.1f), textDecoration = TextDecoration.Underline))

/** The same text with its hard terms underlined; they answer a tap inside `GlossaryNotes`. */
fun Glossary.link(text: AnnotatedString): AnnotatedString {
    val found = matches(text.text)
    if (found.isEmpty()) return text
    return AnnotatedString.Builder(text).apply {
        found.forEach { addLink(LinkAnnotation.Url("$SCHEME${it.entry}", termStyle), it.start, it.end) }
    }.toAnnotatedString()
}

fun Glossary.link(text: String): AnnotatedString = link(AnnotatedString(text))

/** Opens the card of a term tapped anywhere in `content` (`.glossaryNotes()` on iOS). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryNotes(content: @Composable () -> Unit) {
    var entry by remember { mutableStateOf<GlossaryEntry?>(null) }
    val web = LocalUriHandler.current
    val handler = remember(web) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (!uri.startsWith(SCHEME)) return web.openUri(uri)
                val term = uri.removePrefix(SCHEME).toIntOrNull()?.let(Glossary.all::getOrNull) ?: return
                Haptics.tap()
                Analytics.track("glossary_opened", mapOf("term" to term.title))
                entry = term
            }
        }
    }
    CompositionLocalProvider(LocalUriHandler provides handler, content = content)
    entry?.let { shown ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        ModalBottomSheet(onDismissRequest = { entry = null }, sheetState = sheet, containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            GlossaryCard(shown) {
                Haptics.tap()
                scope.launch { sheet.hide() }.invokeOnCompletion { if (!sheet.isVisible) entry = null }
            }
        }
    }
}

/** What a term is, in a few lines, with a picture or a map. */
@Composable
fun GlossaryCard(entry: GlossaryEntry, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(entry.title, style = slab(28).copy(lineHeight = 34.sp), color = Palette.ink,
                modifier = Modifier.weight(1f).padding(top = 6.dp).semantics { heading() })
            val close = tr("Close")
            Box(Modifier.size(48.dp).clip(CircleShape).pressable(onClick = onClose).semantics {
                contentDescription = close
                role = Role.Button
            }, Alignment.Center) {
                Icon(Icons.Filled.Close, null, tint = Palette.ink,
                    modifier = Modifier.size(36.dp).background(Palette.mist, CircleShape).padding(9.dp))
            }
        }
        Text(entry.text, style = sans(18).copy(lineHeight = 27.sp), color = Palette.ink)
        entry.image?.let { CaptionedPicture(it, entry.imageCaption, maxHeight = 260.dp) }
        entry.map?.let { PlaceMap(it) }
    }
}

/** Whether the app ships the picture "note_<name>". */
fun hasNotePicture(name: String?): Boolean = name != null && Images.find("note_$name") != null

/** The picture "note_<name>" shown whole, with its caption and its credit; nothing when the app does not ship it. */
@Composable
fun CaptionedPicture(name: String, caption: String?, modifier: Modifier = Modifier, maxHeight: Dp = 280.dp) {
    val painter = painterResource(Images.find("note_$name") ?: return)
    val ratio = painter.intrinsicSize.let { it.width / it.height }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.Center) {
            val width = minOf(maxWidth, maxHeight * ratio)
            Image(painter, caption, Modifier.size(width, width / ratio).clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Fit)
        }
        // Already read as the picture's description.
        if (caption != null) Text(caption, style = sans(12).copy(lineHeight = 17.sp), color = Palette.muted,
            modifier = Modifier.semantics { hideFromAccessibility() })
    }
}

/**
 * The pieces one under the other, joined by a plus (roots) or an arrow (one
 * form becoming the next): what makes a word or an expression click.
 */
@Composable
fun WordPieces(pieces: List<WordPiece>, join: String?, modifier: Modifier = Modifier) {
    val becomes = join == "→"
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        pieces.forEachIndexed { index, piece ->
            if (index > 0) {
                Icon(if (becomes) Icons.Filled.ArrowDownward else Icons.Filled.Add, null, tint = Palette.brandBlue,
                    modifier = Modifier.size(20.dp))
            }
            val last = becomes && index == pieces.lastIndex
            Column(Modifier.fillMaxWidth().background(if (last) Color.White else Palette.blueTint, shape)
                .border(2.dp, if (last) Palette.brandBlue else Color.Transparent, shape).padding(16.dp),
                Arrangement.spacedBy(6.dp)) {
                Text(piece.word, style = slab(24).copy(lineHeight = 30.sp), color = if (last) Palette.brandBlue else Palette.ink)
                Text(remember(piece) { Glossary.link(piece.note) }, style = sans(17).copy(lineHeight = 25.sp), color = Palette.ink)
            }
        }
    }
}

/** Says once that the underlined words can be tapped; nothing when none of the texts has one, or one read `before` had. */
@Composable
fun GlossaryHint(texts: List<String?>, modifier: Modifier = Modifier, before: List<String?> = emptyList()) {
    val shown = remember(texts, before) {
        fun hasTerm(list: List<String?>) = list.any { it != null && Glossary.hasTerm(it) }
        hasTerm(texts) && !hasTerm(before)
    }
    if (!shown) return
    Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Icon(Icons.Filled.TouchApp, null, tint = Palette.muted, modifier = Modifier.size(18.dp))
        Text(tr("Tap an underlined word to see what it is."), style = sans(13, FontWeight.Medium), color = Palette.muted)
    }
}
