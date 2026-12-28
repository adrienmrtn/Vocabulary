package com.vikstudios.bovary.ui.duels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.DuelTopic
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

/** Before the search: what the duel is about. Four subjects and "a bit of everything"; the last choice is kept. */
@Composable
fun DuelSubjectPickView(onPlay: () -> Unit, onCancel: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(DuelTopic.current) }
    val pick = { topic: DuelTopic ->
        Haptics.tap()
        selected = topic
    }
    Column(Modifier.fillMaxSize()) {
        RoundIconButton(Icons.Filled.Close, duelText("common.close"), Modifier.padding(start = 24.dp, top = 8.dp), onCancel)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).wideMargins().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 24.dp),
            Arrangement.spacedBy(18.dp)) {
            Row(Modifier.rise(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                FitImage("mascot_think", Modifier.size(58.dp))
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Text(tr("Pick your subject"), style = slab(26), color = Palette.ink, modifier = Modifier.semantics { heading() })
                    Text(tr("Who masters the language best? Choose your ground."), style = sans(15, FontWeight.Medium),
                        color = Palette.muted)
                }
            }
            TopicCard(DuelTopic.MIXED, selected == DuelTopic.MIXED, wide = true, Modifier.fillMaxWidth().rise(0.05), pick)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(DuelTopic.WORDS, DuelTopic.EXPRESSIONS, DuelTopic.QUOTES, DuelTopic.SPEECHES).chunked(2).forEachIndexed { line, pair ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                        pair.forEachIndexed { index, topic ->
                            TopicCard(topic, selected == topic, wide = false,
                                Modifier.weight(1f).fillMaxHeight().rise(0.08 + (line * 2 + index) * 0.04), pick)
                        }
                    }
                }
            }
        }
        PrimaryButton("Find an opponent", Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), haptic = false) {
            DuelTopic.current = selected
            onPlay()
        }
    }
}

@Composable
private fun TopicCard(topic: DuelTopic, on: Boolean, wide: Boolean, modifier: Modifier, onPick: (DuelTopic) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val ground = Modifier
        // The lip under the card, then its white ground, tinted once chosen.
        .background(Color.White, shape).background(if (on) topic.color.copy(alpha = 0.35f) else Palette.line, shape)
        .padding(bottom = 3.dp).clip(shape).background(Color.White).background(if (on) topic.tint else Color.White)
        .border(if (on) 2.5.dp else 1.5.dp, if (on) topic.color else Palette.line, shape)
        .selectable(on, role = Role.RadioButton) { onPick(topic) }
        .padding(14.dp)
    if (wide) {
        Row(modifier.then(ground), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Art(topic, 52.dp)
            Labels(topic, Modifier.weight(1f))
            Mark(on, topic.color)
        }
    } else {
        Column(modifier.heightIn(min = 150.dp).then(ground), Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Art(topic, 44.dp)
                Mark(on, topic.color)
            }
            Labels(topic)
        }
    }
}

@Composable
private fun Art(topic: DuelTopic, size: Dp) =
    FitImage(topic.art, Modifier.size(size).background(topic.tint, CircleShape).padding(size * 0.14f))

@Composable
private fun Labels(topic: DuelTopic, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(3.dp)) {
        Text(tr(topic.title), style = slab(17), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(tr(topic.rule), style = sans(12, FontWeight.Medium), color = Palette.muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Mark(on: Boolean, color: Color) {
    Box(Modifier.size(24.dp).border(2.dp, if (on) color else Palette.line, CircleShape), Alignment.Center) {
        if (on) Icon(Icons.Filled.Check, null, tint = Color.White,
            modifier = Modifier.size(16.dp).background(color, CircleShape).padding(2.dp))
    }
}
