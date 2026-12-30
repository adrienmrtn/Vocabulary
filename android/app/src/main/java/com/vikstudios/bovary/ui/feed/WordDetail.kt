package com.vikstudios.bovary.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.ipaText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

// A word in full

/**
 * Everything about one word, as the button of its card opens it: the word in
 * the middle, then an example, the synonyms and the word's story.
 */
@Composable
fun WordDetailView(word: Word) {
    LaunchedEffect(word.text) { Analytics.screen("word_detail") }
    Column(
        Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).wideMargins()
            .padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 28.dp),
    ) {
        val close = tr("Close")
        Box(Modifier.size(48.dp).semantics { contentDescription = close }.clip(CircleShape).background(Palette.mist)
            .pressable { Haptics.tap(); Nav.dismiss(Sheet.WordDetail(word)) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, null, tint = Palette.ink, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.fillMaxWidth().offset(y = (-4).dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FitText(word.text, slab(44), Palette.ink, Modifier.fillMaxWidth())
            if (word.pronunciation.isNotEmpty()) {
                ListenPill(word)
            }
            Text(word.definition, style = sans(20).copy(lineHeight = 27.sp), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
        if (word.example.isNotEmpty()) {
            DetailLabel("Example")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1.", style = sans(18, FontWeight.Bold), color = Palette.teal)
                Text(highlighted(word.example, word.text), style = sans(18).copy(lineHeight = 25.sp), color = Palette.ink)
            }
        }
        if (!word.quote.isNullOrEmpty()) {
            DetailLabel("In literature")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Quotes.wrap(word.quote), style = hand(23).copy(lineHeight = 28.sp), color = Palette.deepTeal)
                if (!word.quoteSource.isNullOrEmpty()) Text(tr("— %@", word.quoteSource), style = sans(14), color = Palette.muted)
            }
        }
        if (word.synonyms.isNotEmpty()) {
            DetailLabel("Synonyms")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                word.synonyms.forEach { synonym ->
                    Text(synonym, style = sans(16, FontWeight.Medium), color = Palette.deepTeal, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(Palette.mint)
                            .padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
        }
        if (word.origin.isNotEmpty()) {
            DetailLabel("Its story")
            Text(word.origin, style = sans(18).copy(lineHeight = 25.sp), color = Palette.muted)
        }
    }
}

/** How a word sounds, on a pill that says it aloud. */
@Composable
private fun ListenPill(word: Word) {
    val listen = tr("Listen to %@", word.text)
    Row(
        Modifier.heightIn(min = 36.dp).semantics { contentDescription = listen; role = Role.Button }.clip(CircleShape)
            .background(Palette.mint).pressable(haptic = true) { Speaker.say(word.text) }.padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(ipaText(word.pronunciation), style = sans(16), color = Palette.deepTeal, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Palette.deepTeal, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun DetailLabel(text: String) {
    Text(trCapitals(text), style = sans(13, FontWeight.Bold).tracked(0.8),
        color = Palette.muted, modifier = Modifier.padding(top = 26.dp, bottom = 8.dp))
}

/** The example with the word in bold, wherever it appears. */
private fun highlighted(sentence: String, word: String): AnnotatedString = buildAnnotatedString {
    append(sentence)
    val start = sentence.indexOf(word, ignoreCase = true)
    if (word.isNotEmpty() && start >= 0) {
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + word.length)
    }
}
