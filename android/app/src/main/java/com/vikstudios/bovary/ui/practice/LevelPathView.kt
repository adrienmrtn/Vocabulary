package com.vikstudios.bovary.ui.practice

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.LevelStore
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.HidesTabBar
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.PI
import kotlin.math.sin

private val rowHeight = 118.dp
private val decor = listOf("obj_books", "obj_quill", "obj_rose", "obj_lorgnette", "obj_openbook", "obj_letter", "obj_idea")

/** How far a level sits from the middle, in dp: a slow wave. */
private fun swing(level: Int): Float = (sin((level - 1) * PI / 4) * 78).toFloat()

/**
 * The path of levels, chapter by chapter: each stretch opens on its drawing,
 * then the levels wind down the page as medallions joined by a dotted line.
 * Finished ones carry their stars, the current one has Emma beside it, the
 * ones ahead wait with a lock. Every fifth level is a trophy.
 */
@Composable
fun LevelPathView() {
    HidesTabBar()
    LaunchedEffect(Unit) {
        Analytics.screen("level_path")
        Lives.refresh()
    }
    val current = LevelStore.current
    ScreenFrame("Your path", actions = { LivesPill(Modifier.padding(end = 8.dp)) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val list = rememberLazyListState()
            val above = with(LocalDensity.current) { ((maxHeight - rowHeight) / 2).roundToPx() }
            var placed by remember { mutableStateOf(false) }
            // The level to play sits in the middle of the page, on arrival and once the next one opens.
            LaunchedEffect(current) {
                if (placed) list.animateScrollToItem(current - 1, -above) else list.scrollToItem(current - 1, -above)
                placed = true
            }
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp)) {
                items(current + 8, key = { it + 1 }) { index ->
                    val level = index + 1
                    val stage = LevelStore.stage(level)
                    Column {
                        if (stage.first == level) {
                            Chapter(stage, current, Modifier.padding(top = if (level == 1) 10.dp else 30.dp, bottom = 18.dp))
                        }
                        PathRow(level, current)
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitImage("obj_lorgnette", Modifier.height(54.dp))
                        Text(tr("And many more levels after these."), style = sans(14, FontWeight.Medium), color = Palette.muted,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** The head of a chapter: its drawing, its name and how far the member is in it. */
@Composable
private fun Chapter(stage: LevelStore.Stage, current: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(26.dp)
    val quiet = Color.White.copy(alpha = 0.85f)
    // White text needs the deeper colour of the two ends under it.
    val ground = Brush.linearGradient(listOf(stage.color, stage.color.copy(alpha = 0.78f).compositeOver(Color.White)))
    Row(modifier.fillMaxWidth().clip(shape).background(ground).padding(18.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Chapter %@", "${LevelStore.stages.indexOf(stage) + 1}").capitals(),
                style = sans(12, FontWeight.Bold).tracked(1.4), color = quiet)
            FitText(tr(stage.name), slab(24), Color.White, Modifier.semantics { heading() }, minScale = 0.8f, maxLines = 2,
                textAlign = TextAlign.Start)
            Text(tr(stage.detail), style = sans(14, FontWeight.Medium), color = quiet)
            if (stage.last != null) {
                val total = stage.last - stage.first + 1
                val done = (current - stage.first).coerceIn(0, total)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.widthIn(min = 7.dp).fillMaxWidth(done.toFloat() / total).height(7.dp).clip(CircleShape)
                            .background(Color.White))
                    }
                    Text("$done/$total", style = sans(12, FontWeight.Bold), color = Color.White)
                }
            }
        }
        Box(Modifier.size(108.dp).background(Color.White.copy(alpha = 0.92f), CircleShape), contentAlignment = Alignment.Center) {
            FitImage(stage.art, Modifier.size(90.dp))
        }
    }
}

/** One level on the path, with the dotted line down to the next one. */
@Composable
private fun PathRow(level: Int, current: Int) {
    val x = swing(level)
    val next = swing(level + 1)
    val linked = LevelStore.stage(level + 1).first != level + 1
    val line = if (level < current) LevelStore.stage(level).color.copy(alpha = 0.55f) else Palette.line
    Box(Modifier.fillMaxWidth().height(rowHeight).drawBehind {
        if (!linked) return@drawBehind
        val middle = size.width / 2
        val from = 30.dp.toPx() + size.height / 2
        val to = size.height * 1.5f - 30.dp.toPx()
        val bend = size.height * 0.45f
        val path = Path().apply {
            moveTo(middle + x.dp.toPx(), from)
            cubicTo(middle + x.dp.toPx(), from + bend, middle + next.dp.toPx(), to - bend, middle + next.dp.toPx(), to)
        }
        drawPath(path, line, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 14.dp.toPx()))))
    }, contentAlignment = Alignment.Center) {
        // Emma beside the current level; a drawing of the kit beside some others.
        if (level == current) {
            FitImage("mascot_explore", Modifier.absoluteOffset(x = (if (x > 0) x - 118 else x + 118).dp, y = (-6).dp).height(104.dp)
                .widthIn(max = 120.dp))
        } else if (level % 3 == 2 && level > current) {
            FitImage(decor[(level / 3) % decor.size], Modifier.absoluteOffset(x = (if (x > 0) x - 110 else x + 110).dp).size(54.dp)
                .graphicsLayer { alpha = 0.85f })
        }
        Box(Modifier.absoluteOffset(x = x.dp)) { Medallion(level, current) }
    }
}

private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
private fun Medallion(level: Int, current: Int) {
    val done = level < current
    val here = level == current
    val open = done || here
    val color = LevelStore.stage(level).color
    val name = tr("Level %@", "$level")
    val state = if (done) tr("%@ stars out of 3", "${LevelStore.stars(level)}") else if (here) tr("Start") else null
    Column(Modifier.clip(RoundedCornerShape(24.dp))
        .pressable(enabled = open, haptic = true) { Nav.present(Sheet.LevelPlay(level)) }
        .clearAndSetSemantics {
            contentDescription = name
            role = Role.Button
            state?.let { stateDescription = it }
        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(96.dp, 84.dp), contentAlignment = Alignment.Center) {
            if (here) PulseRing(color)
            // The medallion stands on its darker edge, like a coin.
            Box(Modifier.offset(y = 6.dp).size(74.dp)
                .background(if (open) color.copy(alpha = 0.65f).compositeOver(Color.White) else Color(0xFFD9D3CE), CircleShape))
            val face = if (open) Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color))
            else Brush.verticalGradient(listOf(Palette.line, Palette.line))
            Box(Modifier.size(74.dp).background(face, CircleShape)
                .border(3.dp, Color.White.copy(alpha = if (open) 0.35f else 0.8f), CircleShape), contentAlignment = Alignment.Center) {
                when {
                    level % LevelStore.CHAPTER_LENGTH == 0 -> Image(painterResource(Images.res("obj_trophy")), null,
                        Modifier.size(44.dp).graphicsLayer { alpha = if (open) 1f else 0.55f }, colorFilter = if (open) null else grey)
                    here -> Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(42.dp))
                    done -> FitText("$level", slab(28), Color.White, Modifier.padding(horizontal = 8.dp))
                    else -> Icon(Icons.Filled.Lock, null, tint = Palette.muted.copy(alpha = 0.55f), modifier = Modifier.size(24.dp))
                }
            }
        }
        when {
            done -> Row {
                repeat(3) { slot ->
                    Icon(Icons.Filled.Star, null, tint = if (slot < LevelStore.stars(level)) Palette.amber else Palette.line,
                        modifier = Modifier.size(16.dp))
                }
            }
            here -> Text(tr("Start"), style = sans(13, FontWeight.Bold), color = Color.White, maxLines = 1,
                modifier = Modifier.background(color, CircleShape).padding(horizontal = 12.dp, vertical = 3.dp))
            else -> Text("$level", style = sans(12, FontWeight.Bold), color = Palette.muted.copy(alpha = 0.6f))
        }
    }
}

/** A soft ring breathing around the level to play. */
@Composable
private fun PulseRing(color: Color) {
    val breath = if (reducedMotion) 0f else {
        val loop = rememberInfiniteTransition(label = "ring")
        val value by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "breath")
        value
    }
    Box(Modifier.size(84.dp).graphicsLayer {
        // Wider than its slot, as the ring stands around the coin.
        val scale = (0.94f + 0.14f * breath) * 96f / 84f
        scaleX = scale
        scaleY = scale
        alpha = 1f - 0.5f * breath
    }.border(6.dp, color.copy(alpha = 0.35f), CircleShape))
}
