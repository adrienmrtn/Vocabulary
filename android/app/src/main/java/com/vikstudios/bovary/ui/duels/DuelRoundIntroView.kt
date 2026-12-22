package com.vikstudios.bovary.ui.duels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelRoundKind
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCheckBadge
import com.vikstudios.bovary.ui.duels.kit.DSOptionState
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelPulseRings
import com.vikstudios.bovary.ui.duels.kit.DuelWaitingDots
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.duels.kit.dsOptionCard
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/** The subjects of the duels, by the server's keys: their name, object of the kit and colour. */
data class DuelSubject(private val title: String, val art: String, val color: Color) {
    val name: String get() = tr(title)

    companion object {
        fun of(key: String): DuelSubject = when (key) {
            "meanings" -> DuelSubject("Meanings", "obj_book", Palette.brandBlue)
            "synonyms" -> DuelSubject("Synonyms", "obj_books", Palette.lagoon)
            "origins" -> DuelSubject("Word origins", "obj_magnifier", DS.success)
            "speeches" -> DuelSubject("Speeches", "obj_letter", Palette.plum)
            "quotes" -> DuelSubject("Quotes", "obj_quill", Palette.accentPink)
            "expressions" -> DuelSubject("Expressions", "obj_bubble", Palette.coral)
            // The exercises take their theme's colour.
            "w_odd" -> DuelSubject("Odd one out", "obj_books", Palette.brandBlue)
            "w_better" -> DuelSubject("Say it better", "obj_quill", Palette.brandBlue)
            "w_used" -> DuelSubject("Well used?", "obj_book", Palette.brandBlue)
            "w_pairs" -> DuelSubject("Pairs", "obj_books", Palette.brandBlue)
            "e_gap" -> DuelSubject("Complete the expression", "obj_bubble", Palette.coral)
            "e_era" -> DuelSubject("Expressions through time", "obj_magnifier", Palette.coral)
            "e_origin" -> DuelSubject("Where they come from", "obj_magnifier", Palette.coral)
            "q_gap" -> DuelSubject("The missing word", "obj_quill", Palette.accentPink)
            "q_lit" -> DuelSubject("Words in literature", "obj_openbook", Palette.accentPink)
            "q_tf" -> DuelSubject("Who wrote it?", "obj_lorgnette", Palette.accentPink)
            "s_gap" -> DuelSubject("Complete the speech", "obj_letter", Palette.plum)
            "s_title" -> DuelSubject("Which speech?", "obj_letter", Palette.plum)
            "s_tf" -> DuelSubject("Who said it?", "obj_lorgnette", Palette.plum)
            else -> DuelSubject(key, "obj_idea", DuelPalette.saffron)
        }
    }
}

/**
 * A round announced over the play screen: three subjects to pick from (and the
 * time left), the subject the opponent is choosing then the one they kept, or
 * the final sprint.
 */
@Composable
fun DuelRoundIntroView(model: DuelGameModel, intro: DuelRoundIntro, opponentHandle: String, onQuit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(DS.canvas)) {
        Column(Modifier.align(Alignment.Center).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 64.dp), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
            Text(duelText("duel.round.title", intro.number).capitals(), style = sans(12, FontWeight.Bold).tracked(1.6),
                color = DS.accent)
            when {
                intro.kind == DuelRoundKind.SPRINT ->
                    DuelAnnouncement(duelText("duel.round.sprint.title"), duelText("duel.round.sprint.body"))
                intro.kind == DuelRoundKind.PICK && intro.mine -> MyPick(model, intro)
                intro.kind == DuelRoundKind.PICK -> TheirPick(intro, opponentHandle)
            }
        }
        RoundIconButton(Icons.Filled.Close, duelText("duel.quit.title"), Modifier.padding(start = 24.dp, top = 8.dp), onQuit)
    }
}

/** The kit's flash, a title and a line: the final sprint, the sudden death. */
@Composable
fun DuelAnnouncement(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        FitImage("bonus_boost", Modifier.dsPopIn(0.1f).size(120.dp).background(DuelPalette.saffron.copy(alpha = 0.2f), CircleShape)
            .padding(20.dp))
        Text(title, style = slab(34), color = DS.ink, textAlign = TextAlign.Center)
        Text(body, style = sans(17, FontWeight.Medium), color = DS.inkSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MyPick(model: DuelGameModel, intro: DuelRoundIntro) {
    Text(duelText("duel.round.pick.title"), style = slab(28, FontWeight.SemiBold), color = DS.ink, textAlign = TextAlign.Center)
    var now by remember(intro.number) { mutableLongStateOf(model.now()) }
    val counting = intro.deadline != null && intro.chosen == null
    LaunchedEffect(counting) { while (counting) withFrameMillis { now = model.now() } }
    if (intro.deadline != null && counting) {
        val window = maxOf(intro.deadline - intro.opensAt, 100L)
        DuelProgressBar((intro.deadline - now).toFloat() / window, tint = DS.accent, track = DS.accentTint, height = 5.dp, animated = false)
    } else {
        Box(Modifier.size(5.dp))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        intro.options.forEachIndexed { index, key ->
            SubjectCard(key, selected = intro.chosen == key, dimmed = intro.chosen != null && intro.chosen != key,
                Modifier.dsStagger(index, step = 0.07f, base = 0.1f), onClick = if (intro.chosen == null) ({ model.pickSubject(key) }) else null)
        }
    }
}

@Composable
private fun TheirPick(intro: DuelRoundIntro, handle: String) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
        if (intro.chosen != null) {
            Text(duelText("duel.round.pick.theirChoice", handle), style = sans(17, FontWeight.SemiBold), color = DS.inkSecondary,
                textAlign = TextAlign.Center)
            SubjectCard(intro.chosen, selected = true, dimmed = false, Modifier.dsPopIn())
        } else {
            DuelPulseRings(Modifier.padding(vertical = 34.dp).size(64.dp))
            Text(duelText("duel.round.pick.theirs", handle), style = slab(20, FontWeight.SemiBold), color = DS.ink,
                textAlign = TextAlign.Center)
            DuelWaitingDots()
        }
    }
}

/** A subject as an option: its object, its name, and the check once kept. */
@Composable
private fun SubjectCard(key: String, selected: Boolean, dimmed: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val subject = DuelSubject.of(key)
    val state = if (selected) DSOptionState.SELECTED else if (dimmed) DSOptionState.DIMMED else DSOptionState.IDLE
    Row(modifier.fillMaxWidth().dsOptionCard(state).clip(RoundedCornerShape(DS.radius))
        .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }.padding(horizontal = 16.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        FitImage(subject.art, Modifier.size(52.dp).background(subject.color.copy(alpha = 0.14f), CircleShape).padding(8.dp))
        Text(subject.name, style = slab(18), color = DS.ink, maxLines = 3,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (selected) DSCheckBadge(size = 26.dp, fill = DS.accent)
    }
}
