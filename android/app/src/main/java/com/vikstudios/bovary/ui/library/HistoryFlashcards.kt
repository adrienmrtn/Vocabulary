package com.vikstudios.bovary.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.ipaText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.HidesTabBar
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab

/**
 * "Test me", in the history: the words already seen, one card at a time. The
 * word first; a tap shows its meaning; the member says whether they knew it,
 * which the reviews of the games take into account.
 */
@Composable
internal fun HistoryFlashcards(lemmas: List<String>) {
    // Dealt once: answering changes nothing to the cards still to come.
    var deck by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var known by rememberSaveable { mutableIntStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }

    fun start() {
        deck = ArrayList(lemmas.shuffled())
        index = 0
        known = 0
        revealed = false
        Analytics.track("history_test_started", mapOf("words" to lemmas.size))
    }

    fun reveal() {
        if (revealed) return
        Haptics.page()
        revealed = true
    }

    fun answer(knew: Boolean) {
        val lemma = deck.getOrNull(index) ?: return
        if (knew) Haptics.success() else Haptics.tap()
        ReviewStore.record(lemma, knew)
        if (knew) known++
        Analytics.track("history_test_answered", mapOf("lemma" to lemma, "knew" to knew))
        revealed = false
        index++
        if (index >= deck.size) Analytics.track("history_test_finished", mapOf("words" to deck.size, "known" to known))
    }

    // A test needs the whole height: the tab bar steps aside meanwhile.
    HidesTabBar()
    LaunchedEffect(Unit) {
        Analytics.screen("history_test")
        if (deck.isEmpty()) start()
    }
    if (deck.isEmpty()) return
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (index < deck.size) Counter(index + 1, deck.size)
        AnimatedContent(index, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
            if (reducedMotion) fadeIn() togetherWith fadeOut()
            else (slideIntoContainer(SlideDirection.Start, spring(0.85f, 200f)) + fadeIn(tween(250))) togetherWith
                (slideOutOfContainer(SlideDirection.Start, spring(0.85f, 200f)) + fadeOut(tween(250)))
        }, label = "card") { at ->
            val word = deck.getOrNull(at)?.let { Catalog.word(it) }
            when {
                at >= deck.size -> Finished(known, deck.size)
                // A card already answered leaves with its meaning shown.
                word != null -> Card(word, at < index || revealed, { reveal() })
            }
        }
        when {
            index >= deck.size -> PrimaryButton("Start again") { start() }
            revealed -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).heightIn(min = 56.dp).clip(CircleShape).background(Palette.mist)
                        .semantics { role = Role.Button }.pressable { answer(knew = false) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr("Not yet"), style = sans(16, FontWeight.SemiBold), color = Palette.ink, textAlign = TextAlign.Center, maxLines = 2)
                }
                PrimaryButton("I knew it", Modifier.weight(1f), haptic = false) { answer(knew = true) }
            }
            else -> PrimaryButton("Show the definition", haptic = false) { reveal() }
        }
    }
}

@Composable
private fun Counter(at: Int, of: Int) {
    val filled by animateFloatAsState(at.toFloat() / of, tween(250), label = "counter")
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$at / $of" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$at/$of", style = sans(14, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Palette.ink)
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Palette.line)) {
            Box(Modifier.fillMaxWidth(filled).fillMaxHeight().clip(CircleShape).background(Palette.brandBlue))
        }
    }
}

@Composable
private fun Card(word: Word, revealed: Boolean, reveal: () -> Unit) {
    val turn by animateFloatAsState(if (revealed && !reducedMotion) 360f else 0f, spring(0.8f, 130f), label = "turn")
    val shape = RoundedCornerShape(28.dp)
    // Scrolls only when a long meaning in large letters does not fit.
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins()) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp)
                .graphicsLayer { rotationY = turn; cameraDistance = 16f * density }
                .clip(shape)
                .background(if (revealed) Palette.blueTint else Palette.mist)
                .border(1.5.dp, if (revealed) Palette.brandBlue.copy(alpha = 0.35f) else Palette.line, shape)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .pressable(enabled = !revealed, onClick = reveal)
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            FitImage(if (revealed) "obj_idea" else "obj_lorgnette", Modifier.height(64.dp))
            FitText(word.text, slab(if (revealed) 34 else 44), Palette.ink)
            if (word.pronunciation.isNotEmpty()) {
                Text(ipaText(word.pronunciation), style = sans(15), color = Palette.muted, textAlign = TextAlign.Center)
            }
            if (revealed) {
                Text(word.definition, style = sans(19, FontWeight.Medium).copy(lineHeight = 26.sp), color = Palette.ink,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).rise())
            } else {
                Text(tr("Tap to see the definition"), style = sans(14, FontWeight.SemiBold), color = Palette.brandBlue,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun Finished(known: Int, of: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        FitImage("mascot_cheer", Modifier.height(200.dp))
        Text(tr("Well done!"), style = serif(30), color = Palette.ink, textAlign = TextAlign.Center)
        Text(tr("You knew %@ of %@ words.", "$known", "$of"), style = sans(17), color = Palette.muted, textAlign = TextAlign.Center)
    }
}
