package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.LevelKind
import com.vikstudios.bovary.data.LevelQuestion
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay

private val rightFill = Palette.lagoon.copy(alpha = 0.12f).compositeOver(Color.White)
private val wrongFill = Palette.coral.copy(alpha = 0.1f).compositeOver(Color.White)

/**
 * The question's card and its answers (`QuizQuestionView` in `Quiz.swift`):
 * a word, a definition, a sentence with a gap, a quotation, or the board.
 */
@Composable
fun QuizQuestionView(
    question: LevelQuestion,
    picked: String?,
    onChoose: (String) -> Unit,
    /** For the matching board: whether every pair was found without a mistake. */
    onMatched: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when (question.kind) {
            LevelKind.MATCH -> MatchBoard(question.pairs, onMatched)
            LevelKind.TRUE_FALSE, LevelKind.QUOTE_TRUE, LevelKind.WELL_USED -> {
                PromptCard(question)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    question.options.forEach { option ->
                        VerdictButton(option, isTrue = option == question.options.first(), question.answer, picked,
                            Modifier.weight(1f), onChoose)
                    }
                }
            }
            else -> {
                PromptCard(question)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    question.options.forEach { option ->
                        OptionButton(option, light = question.kind == LevelKind.GUESS, question.answer, picked, onChoose)
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptCard(question: LevelQuestion) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Palette.blueTint).heightIn(min = 170.dp)
        .padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(trCapitals(question.kind.label), style = sans(11, FontWeight.Bold).tracked(1.2), color = Palette.brandBlue,
            modifier = Modifier.align(Alignment.Start).clip(CircleShape).background(Color.White)
                .padding(horizontal = 10.dp, vertical = 5.dp))
        Column(Modifier.fillMaxWidth().heightIn(min = 118.dp).padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) { Prompt(question) }
    }
}

@Composable
private fun Prompt(question: LevelQuestion) {
    val quote = question.quote
    val word = question.word
    when {
        quote != null -> {
            FitImage("obj_quill", Modifier.height(40.dp))
            Text(question.prompt, style = serif(21, bold = false), color = Palette.ink, textAlign = TextAlign.Center)
            // The name would give the answer away when it is what is asked.
            if (question.kind == LevelKind.QUOTE_GAP) {
                Text("— ${quote.author}", style = sans(14, FontWeight.SemiBold), color = Palette.muted, textAlign = TextAlign.Center)
            }
        }
        question.kind == LevelKind.LISTEN && word != null -> {
            val label = tr("Play the word again")
            LaunchedEffect(question.serial) { Speaker.say(word.text) }
            Box(Modifier.size(92.dp).clip(CircleShape).background(Palette.brandBlue)
                .semantics { contentDescription = label; role = Role.Button }
                .pressable(haptic = true) { Speaker.say(word.text) }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
        }
        question.promptIsWord -> {
            // One word stays on its line, however long; an expression may take two.
            FitText(question.prompt, slab(42), Palette.ink, maxLines = if (question.prompt.contains(' ')) 2 else 1)
            if (word != null && word.partOfSpeech.isNotEmpty()) {
                Text(word.partOfSpeech, style = serif(16, bold = false), color = Palette.muted, textAlign = TextAlign.Center)
            }
        }
        else -> {
            val riddle = question.kind == LevelKind.RIDDLE
            Text(question.prompt, style = serif(if (riddle) 23 else 21, bold = riddle), color = Palette.ink,
                textAlign = TextAlign.Center)
        }
    }
}

private fun fillOf(option: String, answer: String, picked: String?) = when {
    picked == null -> Color.White
    option == answer -> rightFill
    option == picked -> wrongFill
    else -> Color.White
}

private fun strokeOf(option: String, answer: String, picked: String?) = when {
    picked == null -> Palette.line
    option == answer -> Palette.lagoon
    option == picked -> Palette.coral
    else -> Palette.line
}

/** The tick or the cross of an option, once answered. */
@Composable
private fun Mark(option: String, answer: String, picked: String?, modifier: Modifier = Modifier) {
    if (picked == null) return
    if (option == answer) {
        Icon(Icons.Filled.CheckCircle, tr("Right"), tint = Palette.lagoon, modifier = modifier.size(24.dp))
    } else if (option == picked) {
        Icon(Icons.Filled.Cancel, null, tint = Palette.coral, modifier = modifier.size(24.dp))
    }
}

@Composable
private fun OptionButton(option: String, light: Boolean, answer: String, picked: String?, onChoose: (String) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val stroke by animateColorAsState(strokeOf(option, answer, picked), tween(180), label = "stroke")
    val fill by animateColorAsState(fillOf(option, answer, picked), tween(180), label = "fill")
    Box(Modifier.testTag("answer").shake(picked == option && option != answer)
        // The lip under the button, three points lower.
        .background(if (picked == null) stroke else stroke.copy(alpha = 0.6f), shape).padding(bottom = 3.dp)
        .clip(shape).background(fill).border(if (picked == null) 1.5.dp else 2.dp, stroke, shape)
        .semantics { role = Role.Button }.pressable(enabled = picked == null) { onChoose(option) }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(option, style = sans(if (light) 16 else 17, if (light) FontWeight.Medium else FontWeight.SemiBold),
                color = Palette.ink, modifier = Modifier.weight(1f))
            Mark(option, answer, picked)
        }
    }
}

/** True or false, well used or misused: two tall buttons side by side. */
@Composable
private fun VerdictButton(
    option: String,
    isTrue: Boolean,
    answer: String,
    picked: String?,
    modifier: Modifier = Modifier,
    onChoose: (String) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val ink = if (picked != null) Palette.ink else if (isTrue) Palette.lagoon else Palette.coral
    val stroke by animateColorAsState(strokeOf(option, answer, picked), tween(180), label = "stroke")
    val fill by animateColorAsState(fillOf(option, answer, picked), tween(180), label = "fill")
    Box(modifier.testTag("answer").shake(picked == option && option != answer).clip(shape).background(fill)
        .border(2.dp, stroke, shape).semantics { role = Role.Button }
        .pressable(enabled = picked == null) { onChoose(option) }) {
        Column(Modifier.fillMaxWidth().heightIn(min = 110.dp).padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            Icon(if (isTrue) Icons.Filled.Check else Icons.Filled.Close, null, tint = ink, modifier = Modifier.size(32.dp))
            FitText(option, sans(17, FontWeight.Bold), ink, minScale = 0.7f)
        }
        Mark(option, answer, picked, Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp))
    }
}

/**
 * The matching board: the words on the leading side, their meanings on the
 * other, shuffled. A tap on a word then on its meaning ties them; a wrong
 * pair shakes. Done once every word has found its meaning.
 */
@Composable
private fun MatchBoard(words: List<Word>, onDone: (Boolean) -> Unit) {
    val meanings = remember(words) { words.shuffled() }
    var selected by remember(words) { mutableStateOf<Word?>(null) }
    var matched by remember(words) { mutableStateOf<Set<String>>(emptySet()) }
    var wrong by remember(words) { mutableStateOf<Word?>(null) }
    var mistakes by remember(words) { mutableIntStateOf(0) }
    LaunchedEffect(matched) {
        if (words.isEmpty() || matched.size < words.size) return@LaunchedEffect
        delay(350)
        onDone(mistakes == 0)
    }
    LaunchedEffect(wrong, mistakes) {
        if (wrong == null) return@LaunchedEffect
        delay(500)
        wrong = null
    }

    fun pick(meaning: Word) {
        val word = selected
        when {
            word == null -> Haptics.select()
            meaning.text == word.text || meaning.meaning == word.meaning -> {
                Haptics.success()
                matched = matched + word.text
                selected = null
            }
            else -> {
                Haptics.error()
                mistakes += 1
                wrong = meaning
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            words.forEach { word ->
                val state = if (word.text in matched) TileState.DONE else if (selected == word) TileState.CHOSEN else TileState.IDLE
                MatchTile(word.text, true, state) {
                    Haptics.select()
                    selected = word
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            meanings.forEach { word ->
                val state = if (word.text in matched) TileState.DONE else if (wrong == word) TileState.WRONG else TileState.IDLE
                MatchTile(word.meaning, false, state) { pick(word) }
            }
        }
    }
}

private enum class TileState { IDLE, CHOSEN, DONE, WRONG }

@Composable
private fun MatchTile(text: String, isWord: Boolean, state: TileState, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val fill by animateColorAsState(when (state) {
        TileState.IDLE -> Color.White
        TileState.CHOSEN -> Palette.brandBlue
        TileState.DONE -> Palette.lagoon.copy(alpha = 0.1f)
        TileState.WRONG -> Palette.coral.copy(alpha = 0.1f)
    }, tween(180), label = "fill")
    val stroke = when (state) {
        TileState.IDLE -> Palette.line
        TileState.CHOSEN -> Palette.brandBlue
        TileState.DONE -> Palette.lagoon
        TileState.WRONG -> Palette.coral
    }
    val ink = if (state == TileState.CHOSEN) Color.White else if (state == TileState.DONE) Palette.lagoon else Palette.ink
    Box(Modifier.testTag(if (isWord) "word" else "meaning").shake(state == TileState.WRONG)
        .alpha(if (state == TileState.DONE) 0.7f else 1f).clip(shape).background(fill).border(2.dp, stroke, shape)
        .semantics { role = Role.Button; selected = state == TileState.CHOSEN }
        .pressable(enabled = state != TileState.DONE, onClick = onClick)
        // One height for all, so a word stays level with the meaning beside it.
        .fillMaxWidth().height(92.dp).padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        if (isWord) FitText(text, slab(18), ink, minScale = 0.6f, maxLines = if (text.contains(' ')) 2 else 1)
        else FitText(text, sans(13, FontWeight.Medium), ink, minScale = 0.7f, maxLines = 4)
    }
}
