package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.StreakFreeze
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.WeekDay
import com.vikstudios.bovary.ui.components.WeekRow
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked
import java.text.NumberFormat

/**
 * The statistics, card after card: the streak and its week, the figures that
 * matter, the last seven days in points, and the league.
 */
@Composable
fun StatisticsScreen() {
    LaunchedEffect(Unit) { StreakFreeze.refresh() }
    val words = UserStore.state.history.size
    val lessons = LessonProgress.read.size
    // A word read takes about a minute, a lesson about three.
    val minutes = words + lessons * 3
    val figures = listOf(
        Figure(short(Progression.totalPoints), "XP earned", "bonus_boost"),
        Figure("$words", "Words learned", "obj_openbook"),
        Figure("$lessons", "Lessons read", "obj_book"),
        Figure("${ReviewStore.anchored}", "Words anchored", "obj_idea"),
        Figure(duration(minutes), "Time learning", "obj_lorgnette"),
        Figure("${Progression.goalDays.size}", "Goals reached", "bonus_trophy"),
    )
    SimpleScreen("Statistics", 14.dp) {
        StreakCard()
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            figures.chunked(2).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) { pair.forEach { FigureTile(it) } }
            }
        }
        WeekPointsChart()
        LeagueCard()
    }
}

private class Figure(val value: String, val label: String, val art: String)

/** 12 400 → "12.4k", so the tile never wraps. */
private fun short(value: Int): String {
    if (value < 10_000) return "$value"
    val format = NumberFormat.getNumberInstance(Translations.language.locale)
    format.minimumFractionDigits = 1
    format.maximumFractionDigits = 1
    return format.format(value / 1000.0) + "k"
}

/** Minutes, or hours past two of them. */
private fun duration(minutes: Int): String = if (minutes < 120) tr("%@ min", "$minutes") else tr("%@ h", "${minutes / 60}")

@Composable
private fun StreakCard() {
    Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FitImage("bonus_flame", Modifier.size(56.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(trCapitals("Your streak"), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.coral)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${UserStore.streak}", style = sans(40, FontWeight.Bold), color = Palette.ink, modifier = Modifier.alignByBaseline())
                    Text(tr("days"), style = sans(16, FontWeight.SemiBold), color = Palette.muted, modifier = Modifier.alignByBaseline())
                }
            }
            Column(Modifier.widthIn(max = 110.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp),
                Alignment.CenterHorizontally) {
                FitImage("bonus_freeze", Modifier.size(40.dp))
                Text(tr("%@ freezes", "${StreakFreeze.available}"), style = sans(12, FontWeight.SemiBold), color = Palette.muted,
                    textAlign = TextAlign.Center)
            }
        }
        WeekRow(UserStore.week.map { WeekDay(it.first, it.second) }, Modifier.fillMaxWidth())
    }
}

/** One figure: a drawing, the number, what it counts. */
@Composable
private fun RowScope.FigureTile(figure: Figure) {
    Row(Modifier.weight(1f).fillMaxHeight().card().semantics(mergeDescendants = true) {}.padding(12.dp), Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically) {
        FitImage(figure.art, Modifier.size(48.dp).background(Palette.blueTint, CircleShape).padding(6.dp))
        Column(Modifier.weight(1f)) {
            Text(figure.value, style = sans(22, FontWeight.Bold), color = Palette.ink, maxLines = 1)
            Text(tr(figure.label), style = sans(12, FontWeight.SemiBold), color = Palette.muted, maxLines = 3)
        }
    }
}

/** The last seven days in points: a bar a day, today in blue, the daily goal as a dashed line. */
@Composable
private fun WeekPointsChart() {
    val points = Progression.lastDays(7)
    val labels = UserStore.week.map { it.first }
    val goal = maxOf(Progression.goal, 1)
    val top = maxOf(points.max(), goal)
    Column(Modifier.fillMaxWidth().card(22.dp).padding(18.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(trCapitals("This week"), style = sans(12, FontWeight.Bold).tracked(1.4), color = Palette.brandBlue)
                Text(tr("%@ XP", "${points.sum()}"), style = sans(24, FontWeight.Bold), color = Palette.ink)
            }
            Text(tr("Goal: %@ XP a day", "$goal"), style = sans(12, FontWeight.SemiBold), color = Palette.muted, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 140.dp))
        }
        Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().height(120.dp).drawBehind {
                val y = size.height * (1f - goal.toFloat() / top)
                drawLine(Palette.coral.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
            }, Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                points.forEachIndexed { index, value ->
                    val fill = when {
                        index == points.lastIndex -> Palette.brandBlue
                        value >= goal -> Palette.brandBlue.copy(alpha = 0.55f)
                        else -> Palette.blueTint
                    }
                    Box(Modifier.weight(1f).height(maxOf(6f, 120f * value / top).dp).background(fill, RoundedCornerShape(6.dp)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { index, label ->
                    val today = index == labels.lastIndex
                    Text(label, style = sans(11, if (today) FontWeight.Bold else FontWeight.Medium), color = if (today) Palette.ink else Palette.muted,
                        textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
