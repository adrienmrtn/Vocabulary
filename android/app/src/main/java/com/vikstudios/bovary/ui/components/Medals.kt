package com.vikstudios.bovary.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay

private val greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** A medal: its drawing; grey and faded, with a lock, until earned. */
@Composable
fun MedalBadge(medal: Rewards.Medal, modifier: Modifier = Modifier, size: Dp = 52.dp, locked: Boolean = false) {
    Box(modifier.size(size)) {
        Image(painterResource(Images.res(medal.art)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
            alpha = if (locked) 0.4f else 1f, colorFilter = if (locked) greyscale else null)
        if (locked) {
            Box(Modifier.align(Alignment.BottomEnd).size(size * 0.38f).background(Color.White, CircleShape)
                .border(1.dp, Palette.line, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = Palette.muted, modifier = Modifier.size(size * 0.22f))
            }
        }
    }
}

/** The banner of a new medal, over everything: it drops from the top, then leaves on its own or at a tap. */
@Composable
fun MedalBannerHost(modifier: Modifier = Modifier) {
    val medal = Rewards.announcing
    var shown by remember { mutableStateOf<Rewards.Medal?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(medal) {
        if (medal == null) return@LaunchedEffect
        shown = medal
        visible = true
        Haptics.success()
        delay(3_400)
        visible = false
        // Time to leave before the next one comes.
        delay(500)
        Rewards.dismiss()
    }
    AnimatedVisibility(visible && medal != null, modifier.statusBarsPadding().padding(top = 4.dp),
        enter = slideInVertically(spring(0.7f, 380f)) { -it * 2 } + fadeIn(),
        exit = slideOutVertically { -it * 2 } + fadeOut()) {
        shown?.let { MedalBanner(it) { visible = false } }
    }
}

@Composable
private fun MedalBanner(medal: Rewards.Medal, onTap: () -> Unit) {
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { landed = true }
    val spin by animateFloatAsState(if (landed) 1f else 0f, spring(0.55f, 80f), label = "spin")
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth().softShadow(16.dp, shape, 0.18f).clip(shape)
            .background(Color.White).border(1.dp, Palette.line, shape).pressable(onClick = onTap)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).drawBehind {
            repeat(12) { ray ->
                rotate(ray * 30f + spin * 30f) {
                    drawLine(medal.color.copy(alpha = 0.35f), Offset(center.x, center.y - 23.dp.toPx()),
                        Offset(center.x, center.y - 37.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                }
            }
        }, contentAlignment = Alignment.Center) {
            MedalBadge(medal, Modifier.scale(0.4f + 0.6f * spin), 48.dp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(trCapitals("New medal"), style = sans(11, FontWeight.Bold).tracked(1.5), color = medal.color)
            Text(tr(medal.title), style = serif(22), color = Palette.ink)
            Text(tr(medal.detail), style = sans(14), color = Palette.muted)
        }
    }
}
