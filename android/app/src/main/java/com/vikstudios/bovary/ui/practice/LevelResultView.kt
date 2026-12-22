package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay

/** The end of a level: its stars, what it earned and its words, with the next level one tap away. */
@Composable
fun LevelResultView(session: LevelSession, onClose: () -> Unit) {
    // Read once: a new round empties the session while this page fades.
    val level = remember { session.level }
    val stars = remember { session.stars }
    val earned = remember { session.earned }
    val replay = remember { session.replay }
    val results = remember { session.results }
    val words = remember { session.words }
    val next = remember { if (replay) LevelStore.current else level + 1 }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterEnd)) { CloseCross(onClose) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            EmmaOnDisc(EmmaPose.CHEER, 210.dp, Palette.amber.copy(alpha = 0.14f))
            Column(Modifier.rise(0.1), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Level %@", "$level").capitals(), style = sans(13, FontWeight.Bold).tracked(1.8),
                    color = LevelStore.stage(level).color)
                Text(tr("Level complete!"), style = serif(36), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Text(tr(if (replay) "Nicely done. Your best stars are kept."
                    else "The next level is open. The words get a little rarer."),
                    style = sans(16), color = Palette.muted, textAlign = TextAlign.Center)
            }
            Stars(stars)
            Row(Modifier.rise(0.2), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultStat("${results.count { it }}/${results.size}", tr("Right"), Icons.Filled.Check, Palette.lagoon, Modifier.weight(1f))
                if (!replay) ResultStat("+$earned", tr("points"), Icons.Filled.Bolt, Palette.brandBlue, Modifier.weight(1f))
                ResultStat("${UserStore.streak}", tr("Day streak"), Icons.Filled.LocalFireDepartment, Palette.coral, Modifier.weight(1f))
            }
            if (words.isNotEmpty()) WordsOfLevel(words)
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PrimaryButton(tr("Level %@", "$next")) { session.start(next) }
            QuietButton("Later", onClose)
        }
    }
}

/** Emma on a soft disc, popping in: the head of a result page. */
@Composable
fun EmmaOnDisc(pose: EmmaPose, size: Dp, ground: Color) {
    Box(Modifier.pop(0.05).size(size).background(ground, CircleShape), contentAlignment = Alignment.Center) {
        FitImage(pose.art, Modifier.height(size - 10.dp))
    }
}

/** Three stars that light up one after the other. */
@Composable
private fun Stars(won: Int) {
    var shown by remember { mutableIntStateOf(if (reducedMotion) won else 0) }
    LaunchedEffect(Unit) {
        while (shown < won) {
            delay(350)
            shown += 1
            Haptics.select()
        }
    }
    val label = tr("%@ stars out of 3", "$won")
    Row(Modifier.padding(top = 8.dp).clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(3) { slot ->
            val lit = slot < shown
            val scale by animateFloatAsState(if (lit) 1f else 0.8f, spring(dampingRatio = 0.45f, stiffness = 320f), label = "star")
            val tint by animateColorAsState(if (lit) Palette.amber else Palette.line, label = "tint")
            Icon(Icons.Filled.Star, null, tint = tint, modifier = Modifier.offset(y = if (slot == 1) (-8).dp else 0.dp)
                .size(if (slot == 1) 58.dp else 46.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        }
    }
}

@Composable
private fun WordsOfLevel(words: List<Pair<Word, Boolean>>) {
    Column(Modifier.rise(0.28).fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(trCapitals("Words of this level"), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.muted)
        words.forEach { (word, right) ->
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (right) Icons.Filled.CheckCircle else Icons.Filled.Replay, tr(if (right) "Right" else "To review"),
                    tint = if (right) Palette.lagoon else Palette.coral, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(word.text, style = serif(18), color = Palette.ink)
                    Text(word.meaning, style = sans(13), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
