package com.vikstudios.bovary.ui.duels.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The trophy, in saffron, for the counters. */
@Composable
fun DuelTrophyIcon(modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Icon(Icons.Filled.EmojiEvents, null, modifier.size(size * 1.2f), tint = DuelPalette.saffron)
}

/** The trophy and a number of them, written as the language writes numbers. `size` is the text's. */
@Composable
fun DuelTrophyCount(value: Int, modifier: Modifier = Modifier, size: Int = 15, color: Color = DS.ink) {
    val label = duelText("duel.trophies.count", value)
    Row(modifier.clearAndSetSemantics { contentDescription = label }, Arrangement.spacedBy((size * 0.3f).dp),
        Alignment.CenterVertically) {
        DuelTrophyIcon(size = (size * 0.92f).dp)
        Text(value.localized(), style = sans(size, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = color, maxLines = 1)
    }
}

/** The round avatar: the character on its ground, else the initial on the blue; ringed with the player's colour. */
@Composable
fun DuelAvatar(avatarId: String?, initial: String, modifier: Modifier = Modifier, size: Dp = 56.dp,
               ring: Color = Color.White, ringWidth: Dp = 3.dp) {
    val parts = Avatars.parts(avatarId)
    val ground = parts?.let { Color(IconOptions.backgrounds[it.background].color) } ?: DS.accent
    Box(modifier.size(size).clearAndSetSemantics {}.clip(CircleShape).background(ground).border(ringWidth, ring, CircleShape),
        contentAlignment = Alignment.Center) {
        if (parts != null) {
            FitImage(IconOptions.characters[parts.character].image, Modifier.fillMaxSize().padding(size * 0.06f).clip(CircleShape))
        } else {
            Text(initial, style = sans(size.value * 0.38f, FontWeight.Bold), color = Color.White)
        }
    }
}

private val leagueObjects = listOf("obj_book", "obj_quill", "obj_letter", "obj_rose", "obj_idea", "obj_openbook",
    "obj_lorgnette", "obj_bubble", "obj_magnifier", "obj_books", "obj_flame")

/** The object of the kit that stands for a league. */
fun leagueObject(position: Int): String =
    if (position >= 30) "obj_trophy" else leagueObjects[(max(position, 1) - 1) % leagueObjects.size]

/** The ground of a league: its colour in a gradient, and its object on the trailing side. */
@Composable
fun DuelLeagueBackdrop(league: DuelLeague?, modifier: Modifier = Modifier, thumb: Boolean = false) {
    val color = duelColor(league?.accentHex)
    Box(modifier.clipToBounds().background(Color.White)
        .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f))))) {
        FitImage(leagueObject(league?.position ?: 1), Modifier.align(Alignment.TopEnd)
            .padding(top = if (thumb) 12.dp else 30.dp, end = if (thumb) 60.dp else 18.dp)
            .size(if (thumb) 70.dp else 120.dp).alpha(0.9f))
    }
}

/** The gauge towards the next league (saffron, the colour of the trophies). */
@Composable
fun DuelProgressBar(progress: Float, modifier: Modifier = Modifier, tint: Color = DuelPalette.saffron,
                    track: Color = Color.White.copy(alpha = 0.28f), height: Dp = 10.dp,
                    /** Off for a clock, which already moves a little at each frame. */
                    animated: Boolean = true) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), if (animated) tween(600) else snap(), label = "gauge")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(shown).clip(CircleShape).background(tint))
    }
}

/** A check mark drawn in a filled circle. */
@Composable
fun DSCheckBadge(modifier: Modifier = Modifier, size: Dp = 26.dp, fill: Color = DS.success, delaySeconds: Float = 0f) {
    val drawn = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        delay((delaySeconds * 1000).toLong())
        drawn.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 220f))
    }
    Canvas(modifier.size(size).graphicsLayer {
        scaleX = 0.5f + 0.5f * drawn.value
        scaleY = scaleX
    }) {
        drawCircle(fill)
        val side = this.size.width * 0.46f
        val start = Offset(this.size.width * 0.27f, this.size.height * 0.27f)
        val whole = Path().apply {
            moveTo(start.x, start.y + side * 0.55f)
            lineTo(start.x + side * 0.36f, start.y + side * 0.92f)
            lineTo(start.x + side, start.y + side * 0.12f)
        }
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path()
        measure.getSegment(0f, measure.length * drawn.value.coerceIn(0f, 1f), part)
        drawPath(part, Color.White, style = Stroke(max(2.dp.toPx(), this.size.width * 0.11f), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A number that counts up (or down) to its value. */
@Composable
fun DSCountUp(value: Int, modifier: Modifier = Modifier, durationMs: Int = 900, style: TextStyle = slab(34, FontWeight.ExtraBold),
              color: Color = DS.ink, prefix: String = "", suffix: String = "", haptics: Boolean = true) {
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) {
        val start = shown
        val delta = value - start
        if (delta == 0) return@LaunchedEffect
        if (reducedMotion) {
            shown = value
            return@LaunchedEffect
        }
        val steps = min(abs(delta), 24)
        for (step in 1..steps) {
            delay((durationMs / steps).toLong())
            shown = start + (delta.toDouble() * step / steps).roundToInt()
            if (haptics && step % 3 == 0) Haptics.select()
        }
        if (haptics) Haptics.page()
    }
    Text("$prefix${shown.localized()}$suffix", modifier, style = style.copy(fontFeatureSettings = "tnum"), color = color)
}
