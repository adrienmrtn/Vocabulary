package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelQuestion
import com.vikstudios.bovary.data.QuoteBank
import com.vikstudios.bovary.data.QuoteItem
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.Divider
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked

// The answer in full, shown after every question.

/** The answer card fitting the question: a word, a quotation, an expression, or a whole board. */
@Composable
fun QuizRevealCard(question: LevelQuestion, right: Boolean) {
    when {
        question.quote != null -> QuoteRevealCard(question.quote, right)
        question.idiom != null -> IdiomRevealCard(question.idiom, right)
        question.kind == LevelKind.MATCH && question.pairs.isNotEmpty() -> MatchRevealCard(question.pairs, right)
        question.word != null -> WordRevealCard(question.word, right)
    }
}

private val readingInk = Palette.ink.copy(alpha = 0.85f)

/** Text to read, with air between its lines. */
private fun TextStyle.airy(): TextStyle = copy(lineHeight = (fontSize.value * 1.4f).sp)

/** The warm card, with a short stroke on its top edge in the colour of the answer. */
@Composable
private fun AnswerCard(right: Boolean, spacing: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(top = 3.dp).fillMaxWidth().card(26.dp).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        Box(Modifier.size(44.dp, 5.dp).clip(CircleShape).background(if (right) Palette.lagoon else Palette.coral))
    }
}

/** The symbol and the small capitals that open a part of the card. */
@Composable
private fun PartTitle(title: String, icon: ImageVector, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
        Text(trCapitals(title), style = sans(12, FontWeight.Bold).tracked(1.4), color = color)
    }
}

@Composable
private fun Part(title: String, icon: ImageVector, color: Color, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Divider(Modifier.padding(bottom = 4.dp))
        PartTitle(title, icon, color)
        content()
    }
}

@Composable
private fun ListenButton(text: String, disc: Dp) {
    val label = tr("Listen to %@", text)
    Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label; role = Role.Button }
        .pressable(haptic = true) { Speaker.say(text) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(disc).background(Palette.brandBlue.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Palette.brandBlue, modifier = Modifier.size(disc * 0.5f))
        }
    }
}

/** Everything about the word: what it means, where it comes from, a sentence and its neighbours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordRevealCard(word: Word, right: Boolean) = AnswerCard(right, spacing = 16.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FitText(word.text, serif(36), Palette.ink, Modifier.weight(1f, fill = false).alignByBaseline(), textAlign = TextAlign.Start)
            Text(word.partOfSpeech, style = serif(17, bold = false), color = Palette.muted, maxLines = 1,
                modifier = Modifier.alignByBaseline())
        }
        ListenButton(word.text, 38.dp)
    }
    Text(word.meaning, style = serif(21, bold = false), color = Palette.ink)
    if (word.origin.isNotEmpty()) {
        Part("Origin", Icons.Filled.HourglassBottom, Palette.amber) {
            Text(word.origin, style = sans(16).airy(), color = readingInk)
        }
    }
    if (word.example.isNotEmpty()) {
        Part("In a sentence", Icons.Filled.FormatQuote, Palette.sky) {
            Text(Quotes.wrap(word.example), style = serif(18, bold = false).airy(), color = readingInk)
        }
    }
    if (word.synonyms.isNotEmpty()) {
        Part("Synonyms", Icons.AutoMirrored.Filled.CallSplit, Palette.plum) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                word.synonyms.take(4).forEach { synonym ->
                    Text(synonym, style = sans(15, FontWeight.Medium), color = Palette.ink,
                        modifier = Modifier.clip(CircleShape).background(Palette.plum.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

/** The quotation in full: the words, who said them, when and where, and the story behind them. */
@Composable
private fun QuoteRevealCard(quote: QuoteItem, right: Boolean) = AnswerCard(right) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FitImage("obj_quill", Modifier.size(28.dp))
        Text(trCapitals("Quote"), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.brandBlue)
    }
    Text(Quotes.wrap(quote.text), style = serif(22, bold = false).airy(), color = Palette.ink)
    if (quote.translation != null) Text(quote.translation, style = sans(15).readingItalic(), color = Palette.muted)
    Text(if (quote.date.isEmpty()) "— ${quote.author}" else "— ${quote.author}, ${quote.date}",
        style = sans(16, FontWeight.Bold), color = Palette.ink)
    if (quote.origin.isNotEmpty()) Text(quote.origin, style = sans(14), color = Palette.muted)
    if (quote.story.isNotEmpty()) {
        Part("The story", Icons.AutoMirrored.Filled.MenuBook, Palette.amber) {
            Text(quote.story, style = sans(16).airy(), color = readingInk)
        }
    }
    val lesson = QuoteBank.lesson(quote)
    if (lesson != null) {
        Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).semantics { role = Role.Button }
            .pressable(haptic = true) { Nav.present(Sheet.LessonReader(lesson)) }.padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("Read the whole lesson"), style = sans(15, FontWeight.SemiBold), color = Palette.brandBlue,
                modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
        }
    }
}

/** The words of a matching board once paired: each with its meaning and its neighbours. */
@Composable
private fun MatchRevealCard(words: List<Word>, right: Boolean) = AnswerCard(right) {
    words.forEachIndexed { index, word ->
        if (index > 0) Divider()
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(word.text, style = serif(22), color = Palette.ink, modifier = Modifier.weight(1f, fill = false).alignByBaseline())
                    Text(word.partOfSpeech, style = serif(15, bold = false), color = Palette.muted, maxLines = 1,
                        modifier = Modifier.alignByBaseline())
                }
                Text(word.meaning, style = sans(15), color = Palette.ink)
                if (word.synonyms.isNotEmpty()) {
                    Text(tr("Synonyms") + ": " + word.synonyms.take(3).joinToString(", "), style = sans(13, FontWeight.Medium),
                        color = Palette.plum)
                }
            }
            ListenButton(word.text, 30.dp)
        }
    }
}

/** The answer in full for an expression: what it means and how it was born. */
@Composable
private fun IdiomRevealCard(idiom: Idiom, right: Boolean) {
    val shape = RoundedCornerShape(26.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White)
        .border(2.dp, if (right) Palette.lagoon else Palette.line, shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(idiom.expression, style = serif(28), color = Palette.ink)
        Text(idiom.meaning, style = serif(20, bold = false), color = Palette.ink)
        if (idiom.hook.isNotEmpty()) IdiomPart("Origin", Icons.Filled.HourglassBottom, Palette.amber, idiom.hook)
        if (idiom.today.isNotEmpty()) IdiomPart("Today", Icons.AutoMirrored.Filled.Chat, Palette.brandBlue, idiom.today)
    }
}

@Composable
private fun IdiomPart(title: String, icon: ImageVector, color: Color, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PartTitle(title, icon, color)
        Text(text, style = sans(16).airy(), color = Palette.ink)
    }
}
