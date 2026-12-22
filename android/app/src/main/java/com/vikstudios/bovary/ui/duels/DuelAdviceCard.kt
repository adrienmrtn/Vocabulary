package com.vikstudios.bovary.ui.duels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelAdvice
import com.vikstudios.bovary.data.duels.DuelStudyItem
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.LockBadge
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/**
 * "How to improve", as a card: the right answers by subject, then the words,
 * lessons and expressions that explain the mistakes. Each opens its page.
 */
@Composable
fun DuelAdviceCard(
    advice: DuelAdvice,
    /** Where it is shown, for the analytics: "result", "history" or "home". */
    source: String,
    modifier: Modifier = Modifier,
    /** How many pages to show before "See all". */
    limit: Int = 4,
    /** The line under the title, already translated. */
    note: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var tracked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!tracked) Analytics.track("duel_advice_shown", mapOf("source" to source, "items" to advice.items.size))
        tracked = true
    }
    val perfect = advice.items.isEmpty()
    Column(modifier.dsCard(padding = 16.dp, lip = false), Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FitImage(if (perfect) "mascot_cheer" else "mascot_think", Modifier.size(64.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(tr("How to improve"), style = slab(20), color = DS.ink, modifier = Modifier.semantics { heading() })
                Text(if (perfect) tr("Not a single mistake: nothing to revise!")
                    else note ?: tr("Study these pages, and next time those points are yours."),
                    style = sans(15, FontWeight.Medium), color = DS.inkSecondary)
            }
        }
        if (advice.scores.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { advice.scores.forEach { ScoreBar(it) } }
        }
        if (!perfect) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (expanded) advice.items else advice.items.take(limit)).forEach { StudyRow(it, source) }
            }
            if (!expanded && advice.items.size > limit) {
                Text(tr("See all"), style = sans(14, FontWeight.Bold), color = DS.accent, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) {
                        DuelHaptics.tap()
                        expanded = true
                    }.padding(vertical = 14.dp))
            }
        }
    }
}

@Composable
private fun ScoreBar(score: DuelAdvice.Score) {
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(tr(score.label), style = sans(13, FontWeight.Bold), color = DS.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.42f))
        val tint = if (score.share >= 0.7f) DS.success else if (score.share >= 0.4f) DS.accent else DS.danger
        DuelProgressBar(score.share.coerceAtLeast(0.05f), Modifier.weight(0.58f), tint, DS.surfaceMuted, 8.dp)
        Text("${score.right}/${score.total}", style = sans(13, FontWeight.Bold), color = DS.inkSecondary, maxLines = 1,
            textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 36.dp))
    }
}

@Composable
private fun StudyRow(item: DuelStudyItem, source: String) {
    val locked = item.needsPremium && !Subscriptions.isPremium
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DS.surfaceMuted)
        .clickable(role = Role.Button) { open(item, locked, source) }.heightIn(min = 56.dp).padding(12.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        FitImage(item.art, Modifier.size(34.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(tr(item.kind).capitals(), style = sans(10, FontWeight.Bold).tracked(0.8), color = DS.accent)
            Text(item.title, style = sans(15, FontWeight.Bold), color = DS.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.detail.isNotEmpty()) {
                Text(item.detail, style = sans(13), color = DS.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.size(28.dp), Alignment.Center) {
            if (locked) LockBadge()
            else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DS.inkTertiary, modifier = Modifier.size(20.dp))
        }
    }
}

private fun open(item: DuelStudyItem, locked: Boolean, source: String) {
    DuelHaptics.tap()
    Analytics.track("duel_advice_opened", mapOf("source" to source, "id" to item.id, "locked" to locked))
    Nav.present(when {
        locked -> Sheet.Offer(source = "duel_advice")
        item is DuelStudyItem.OfWord -> Sheet.WordDetail(item.word)
        item is DuelStudyItem.OfLesson -> Sheet.LessonReader(item.lesson)
        else -> Sheet.ExpressionStory((item as DuelStudyItem.OfExpression).idiom)
    })
}
