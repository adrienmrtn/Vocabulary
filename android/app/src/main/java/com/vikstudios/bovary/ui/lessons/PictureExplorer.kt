package com.vikstudios.bovary.ui.lessons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.SpeechAnalysis
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.link
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/**
 * How far to move a picture, along one side, so that `place` (0 to 1) comes to
 * the middle of its frame without showing past the picture's edge.
 */
internal fun explorerShift(place: Float, length: Float, room: Float, zoom: Float): Float {
    val scaled = length * zoom
    val limit = ((scaled - room) / 2).coerceAtLeast(0f)
    return ((0.5f - place) * scaled).coerceIn(-limit, limit)
}

/**
 * The picture stays, the eye travels: from the whole to each detail, then back
 * to the whole. The numbers on the picture lead to their detail too.
 */
@Composable
fun PictureExplorer(asset: String, picture: SpeechAnalysis.Picture, spots: List<SpeechAnalysis.Spot>, modifier: Modifier = Modifier) {
    // 0: the whole picture; 1 to n: a detail; n + 1: the whole again, to conclude.
    var stop by rememberSaveable(asset) { mutableIntStateOf(0) }
    val last = spots.size + 1
    fun go(next: Int) {
        if (next !in 0..last) return
        Haptics.page()
        if (next == 1 && stop == 0) Analytics.track("picture_explored", mapOf("asset" to asset))
        stop = next
    }
    val detail = picture.details.getOrNull(stop - 1)
    val shape = RoundedCornerShape(24.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.5.dp, Palette.line, shape)) {
        ExplorerFrame(asset, picture.title, spots, stop, { go(it) })
        Column(Modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(10.dp)) {
            val count = if (detail == null) "" else "  ${stop.localized()}/${spots.size.localized()}"
            Text(tr("Look closer").capitals() + count, style = sans(12, FontWeight.Bold).tracked(0.8), color = Palette.brandBlue)
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(10.dp)) {
                Text(detail?.title ?: if (stop == 0) picture.title else tr("The whole picture again"),
                    style = slab(24).copy(lineHeight = 30.sp), color = Palette.ink, modifier = Modifier.semantics { heading() })
                val text = detail?.text ?: if (stop == 0) picture.intro else picture.closing
                Text(remember(text) { Glossary.link(text) }, style = sans(17).copy(lineHeight = 25.sp), color = Palette.ink)
            }
            ExplorerControls(stop, last, { go(it) })
        }
    }
}

@Composable
private fun ExplorerFrame(asset: String, title: String, spots: List<SpeechAnalysis.Spot>, stop: Int, go: (Int) -> Unit) {
    val painter = rememberLessonPainter(asset)
    val spot = spots.getOrNull(stop - 1)
    // The stops are places on the picture: never mirrored.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1 / 1.15f).clipToBounds().background(Color(0xFF14120F))
            .clearAndSetSemantics { contentDescription = title; role = Role.Image }, Alignment.Center) {
            val own = painter?.intrinsicSize?.takeIf { it.isSpecified && it.width > 0 && it.height > 0 } ?: return@BoxWithConstraints
            val fit = minOf(maxWidth / own.width, maxHeight / own.height)
            val width = fit * own.width
            val height = fit * own.height
            val move = if (reducedMotion) snap<Float>() else tween(900)
            val zoom by animateFloatAsState(spot?.zoom ?: 1f, move, label = "zoom")
            val x by animateFloatAsState(spot?.let { explorerShift(it.x, width.value, maxWidth.value, it.zoom) } ?: 0f, move, label = "x")
            val y by animateFloatAsState(spot?.let { explorerShift(it.y, height.value, maxHeight.value, it.zoom) } ?: 0f, move, label = "y")
            Box(Modifier.size(width, height).graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = x * density
                translationY = y * density
            }) {
                Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (stop == 0) spots.forEachIndexed { index, mark ->
                    Box(Modifier.offset(width * mark.x - 24.dp, height * mark.y - 24.dp).size(48.dp).clip(CircleShape)
                        .pressable { go(index + 1) }, Alignment.Center) {
                        Box(Modifier.size(28.dp).background(Color.White.copy(alpha = 0.92f), CircleShape)
                            .border(2.dp, Palette.brandBlue, CircleShape), Alignment.Center) {
                            Text((index + 1).localized(), style = sans(13, FontWeight.Bold), color = Palette.ink)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorerControls(stop: Int, last: Int, go: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val back = tr("Back")
        Box(Modifier.size(48.dp).alpha(if (stop == 0) 0.35f else 1f).clip(CircleShape).background(Palette.mist)
            .pressable(enabled = stop > 0) { go(stop - 1) }.semantics { contentDescription = back; role = Role.Button },
            Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = Palette.ink, modifier = Modifier.size(26.dp))
        }
        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(Palette.blueTint)
            .pressable { go(if (stop == last) 0 else stop + 1) }.semantics { role = Role.Button }, Alignment.Center) {
            Text(tr(when (stop) { 0 -> "Explore the picture"; last -> "See it again"; else -> "Next detail" }),
                style = sans(16, FontWeight.Bold), color = Palette.brandBlue, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
}
