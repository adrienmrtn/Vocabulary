package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.StreakFreeze
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.WeekDay
import com.vikstudios.bovary.ui.components.WeekRow
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

// The cards of the Practice tab.

/** The way into the levels: where the member is, and the next step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelHero(modifier: Modifier = Modifier) {
    val level = LevelStore.current
    val stage = LevelStore.stage(level)
    val shape = RoundedCornerShape(26.dp)
    Column(modifier.fillMaxWidth().softShadow(14.dp, shape, 0.3f).clip(shape)
        .background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.blueDark)))
        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)) {
        Row {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Level %@", "$level").capitals(), style = sans(13, FontWeight.Bold).tracked(1.6), color = Color.White)
                    if (LevelStore.totalStars > 0) {
                        Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Filled.Star, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("${LevelStore.totalStars}", style = sans(12, FontWeight.Bold), color = Color.White)
                        }
                    }
                    LivesPill(light = true)
                }
                FitText(tr(stage.name), slab(28), Color.White, minScale = 0.7f, maxLines = 2, textAlign = TextAlign.Start)
                Text(tr("Eight questions on words and quotes. Five lives. Endless levels."), style = sans(15),
                    color = Color.White.copy(alpha = 0.85f))
            }
            FitImage(EmmaPose.THINK.art, Modifier.size(112.dp, 120.dp))
        }
        LevelsAround(level, stage.color, Modifier.padding(top = 18.dp))
        Row(Modifier.padding(top = 18.dp).fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(Color.White)
            .semantics { role = Role.Button }.pressable(haptic = true) { Nav.present(Sheet.LevelPlay(level)) }
            .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            Icon(Icons.Filled.PlayArrow, null, tint = Palette.brandBlue, modifier = Modifier.size(22.dp))
            Text(tr("Play level %@", "$level"), style = sans(17, FontWeight.SemiBold), color = Palette.brandBlue,
                textAlign = TextAlign.Center)
        }
        Row(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
            .semantics { role = Role.Button }.pressable { Nav.push(Screen.Levels) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Text(tr("See all levels"), style = sans(15, FontWeight.SemiBold), color = Color.White)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/** The five levels around the current one, on a line. */
@Composable
private fun LevelsAround(level: Int, color: Color, modifier: Modifier = Modifier) {
    val first = maxOf(1, level - 2)
    Row(modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
        for (number in first..first + 4) {
            if (number != first) {
                Box(Modifier.weight(1f).height(3.dp).background(Color.White.copy(alpha = if (number <= level) 0.7f else 0.25f)))
            }
            val here = number == level
            Box(Modifier.size(if (here) 40.dp else 30.dp)
                .background(if (number <= level) Color.White else Color.White.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center) {
                if (number < level) {
                    Icon(Icons.Filled.Check, null, tint = if (color == Palette.brandBlue) Palette.lagoon else color,
                        modifier = Modifier.size(18.dp))
                } else {
                    FitText("$number", sans(if (here) 16 else 13, FontWeight.Bold),
                        if (here) Palette.brandBlue else Color.White.copy(alpha = 0.8f), Modifier.padding(horizontal = 3.dp))
                }
            }
        }
    }
}

/** A ring that fills with the day's points. */
@Composable
fun GoalRing(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), label = "ring")
    Canvas(modifier) {
        val line = 11.dp.toPx()
        val bounds = Size(size.width - line, size.height - line)
        val corner = Offset(line / 2, line / 2)
        drawArc(color.copy(alpha = 0.15f), 0f, 360f, false, corner, bounds, style = Stroke(line))
        if (shown > 0f) drawArc(color, -90f, 360f * shown, false, corner, bounds, style = Stroke(line, cap = StrokeCap.Round))
    }
}

/** Today at a glance: the goal ring, the streak and its freezes, the week. */
@Composable
fun TodayCard(modifier: Modifier = Modifier) {
    val points = Progression.todayPoints
    val goal = Progression.goal
    val done = Progression.goalReachedToday
    val shape = RoundedCornerShape(26.dp)
    Column(modifier.fillMaxWidth().softShadow(12.dp, shape, 0.08f).background(Color.White, shape)
        .border(1.5.dp, Palette.line, shape).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val label = tr("%@ of %@ points today", "$points", "$goal")
            val change = tr("Your daily goal")
            Box(Modifier.size(96.dp).clip(CircleShape)
                .pressable(haptic = true) { Nav.present(Sheet.GoalPicker) }
                .semantics(mergeDescendants = true) { contentDescription = "$label. $change"; role = Role.Button },
                contentAlignment = Alignment.Center) {
                GoalRing(Progression.todayFraction, if (done) Palette.lagoon else Palette.brandBlue, Modifier.fillMaxSize().padding(2.dp))
                if (done) {
                    Icon(Icons.Filled.Check, null, tint = Palette.lagoon, modifier = Modifier.size(38.dp))
                } else {
                    Column(Modifier.padding(horizontal = 16.dp).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                        FitText("$points", sans(24, FontWeight.Bold), Palette.ink)
                        FitText("/ $goal XP", sans(11, FontWeight.SemiBold), Palette.muted)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(trCapitals("Daily goal"), style = sans(12, FontWeight.Bold).tracked(1.2), color = Palette.brandBlue)
                Text(tr(if (done) "Goal reached, bravo!" else if (points == 0) "Let's start the day" else "Keep going!"),
                    style = slab(21), color = Palette.ink)
                Text(if (done) tr("Everything you do now is a bonus.")
                    else tr("%@ XP to go. A lesson is worth 10.", "${(goal - points).coerceAtLeast(0)}"),
                    style = sans(14), color = Palette.muted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val rank = Progression.rank
            Counter("bonus_flame", "${UserStore.streak}", tr("Day streak"), Palette.coral, Modifier.weight(1f))
            Counter("bonus_freeze", "${StreakFreeze.available}", tr("Freezes"), Palette.sky, Modifier.weight(1f))
            Counter(rank.art, tr(rank.name), tr("Rank"), Palette.brandBlue, Modifier.weight(1f))
        }
        WeekRow(UserStore.week.map { (day, active) -> WeekDay(day, active) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Counter(image: String, value: String, label: String, tint: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 9.dp)
        .semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FitImage(image, Modifier.size(22.dp))
            FitText(value, sans(16, FontWeight.Bold), Palette.ink, minScale = 0.6f, textAlign = TextAlign.Start)
        }
        FitText(label, sans(12, FontWeight.Medium), Palette.muted, minScale = 0.7f, textAlign = TextAlign.Start)
    }
}

/** A big card of the tab: a drawing, a title, a line and what to do. The texts are already translated. */
@Composable
fun PracticeFeatureCard(
    kicker: String,
    title: String,
    detail: String,
    art: String,
    cta: String,
    tint: Color,
    modifier: Modifier = Modifier,
    groundAlpha: Float = 0.08f,
    done: Boolean = false,
    onClick: () -> Unit,
) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(tint.copy(alpha = groundAlpha))
        .semantics { role = Role.Button }.pressable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kicker.capitals(), style = sans(12, FontWeight.Bold).tracked(1.2), color = tint)
            Text(title, style = slab(22), color = Palette.ink)
            Text(detail, style = sans(14), color = Palette.muted)
            val ink = if (done) Palette.lagoon else Color.White
            Row(Modifier.padding(top = 6.dp).heightIn(min = 38.dp).clip(CircleShape).background(if (done) Color.White else tint)
                .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (done) Icon(Icons.Filled.CheckCircle, null, tint = ink, modifier = Modifier.size(18.dp))
                Text(cta, style = sans(15, FontWeight.Bold), color = ink)
            }
        }
        FitImage(art, Modifier.size(96.dp))
    }
}

/** The symbol of an exercise in the grid. */
private val GameMode.icon: ImageVector
    get() = when (this) {
        GameMode.DEFINE -> Icons.AutoMirrored.Outlined.MenuBook
        GameMode.RIGHT_WORD -> Icons.Outlined.GpsFixed
        GameMode.ODD_ONE -> Icons.Outlined.Workspaces
        GameMode.FILL_GAP -> Icons.Outlined.TextFields
        GameMode.SAY_BETTER -> Icons.Outlined.Draw
        GameMode.WELL_USED -> Icons.AutoMirrored.Outlined.FactCheck
        GameMode.TRUE_OR_FALSE -> Icons.Outlined.Verified
        GameMode.WELL_SAID -> Icons.Outlined.ChatBubbleOutline
        GameMode.PAIR -> Icons.Outlined.SwapHoriz
        GameMode.QUOTES -> Icons.Filled.FormatQuote
        else -> Icons.Outlined.SportsEsports
    }

/** An exercise of the grid: its symbol, its name and what it asks. */
@Composable
fun ExerciseTile(mode: GameMode, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    // On a lip three points lower, as the answers of a question.
    Box(modifier.background(Palette.line, shape).padding(bottom = 3.dp).clip(shape).background(Color.White)
        .border(1.5.dp, Palette.line, shape).semantics { role = Role.Button }.pressable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.padding(bottom = 4.dp).size(40.dp).background(Palette.blueTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(mode.icon, null, tint = Palette.brandBlue, modifier = Modifier.size(24.dp))
            }
            FitText(tr(mode.title), slab(17), Palette.ink, minScale = 0.7f, textAlign = TextAlign.Start)
            Text(tr(mode.rule), style = sans(12, FontWeight.Medium), color = Palette.muted, minLines = 2, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A game against the clock: its drawing, its name, its rule and the best score. */
@Composable
fun GameTile(mode: GameMode, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val best = ReviewStore.best(mode.id)
    Column(modifier.clip(shape).background(Color.White).border(1.5.dp, Palette.line, shape)
        .semantics { role = Role.Button }.pressable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(18.dp)).background(mode.ground),
            contentAlignment = Alignment.Center) { FitImage(mode.art, Modifier.size(68.dp)) }
        FitText(tr(mode.title), sans(17, FontWeight.Bold), Palette.ink, minScale = 0.7f, textAlign = TextAlign.Start)
        Text(tr(mode.rule), style = sans(13), color = Palette.muted, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val tint = if (best > 0) Palette.amber else Palette.muted
            Icon(Icons.Filled.EmojiEvents, null, tint = tint, modifier = Modifier.size(15.dp))
            FitText(if (best > 0) tr("Best: %@", "$best") else tr("Not played yet"), sans(12, FontWeight.SemiBold), tint,
                minScale = 0.7f, textAlign = TextAlign.Start)
        }
    }
}

/** The title the member's points have earned, and the way to the next one. */
@Composable
fun RankCard(modifier: Modifier = Modifier) {
    val rank = Progression.rank
    val next = Progression.nextRank
    val shape = RoundedCornerShape(24.dp)
    Row(modifier.fillMaxWidth().background(Color.White, shape).border(1.5.dp, Palette.line, shape).padding(16.dp)
        .semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(80.dp).background(Palette.blueTint, CircleShape), contentAlignment = Alignment.Center) {
            FitImage(rank.art, Modifier.size(64.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(trCapitals("Your rank"), style = sans(12, FontWeight.Bold).tracked(1.2), color = Palette.brandBlue)
            Text(tr(rank.name), style = slab(22), color = Palette.ink)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Palette.line)) {
                Box(Modifier.widthIn(min = 8.dp).fillMaxWidth(Progression.rankFraction).height(8.dp).clip(CircleShape)
                    .background(Palette.brandBlue))
            }
            Text(if (next != null) tr("%@ XP to become %@", "${next.floor - Progression.totalPoints}", tr(next.name))
                else tr("The highest rank. Chapeau."), style = sans(13, FontWeight.Medium), color = Palette.muted)
        }
    }
}
