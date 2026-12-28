package com.vikstudios.bovary.ui.duels.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.arcBottom
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.onboarding.findActivity
import kotlin.math.max

// The leagues, and the blue sky of the duels (`DuelComponents.swift`).

/** A league: one object of Bovary's kit and one soft ground, always the same for a league. */
object DuelLeagueLook {
    private val objects = listOf("obj_book", "obj_quill", "obj_letter", "obj_rose", "obj_idea", "obj_openbook",
        "obj_lorgnette", "obj_bubble", "obj_magnifier", "obj_books", "obj_flame")
    private val grounds = listOf(Palette.blueTint, Palette.cloud.copy(alpha = 0.55f), Palette.sunYellow.copy(alpha = 0.2f),
        Palette.lagoon.copy(alpha = 0.16f), Palette.plum.copy(alpha = 0.13f), Palette.coral.copy(alpha = 0.16f))

    fun art(position: Int): String = if (position >= 30) "obj_trophy" else objects[(max(position, 1) - 1) % objects.size]

    fun ground(position: Int): Color = grounds[(max(position, 1) - 1) % grounds.size]
}

/** From grey (0) to its own colours (1). */
internal fun Modifier.saturation(amount: Float): Modifier = if (amount >= 1f) this else drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(amount) }) }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), paint)
        drawContent()
        canvas.restore()
    }
}

/** The league's object on its round ground, for the cards. A league still ahead is grey, with its lock. */
@Composable
fun DuelLeagueBadge(position: Int, modifier: Modifier = Modifier, size: Dp = 84.dp, locked: Boolean = false) {
    Box(modifier.size(size).background(if (locked) Palette.mist else DuelLeagueLook.ground(position), CircleShape), Alignment.Center) {
        FitImage(DuelLeagueLook.art(position), Modifier.size(size * 0.64f).alpha(if (locked) 0.4f else 1f)
            .saturation(if (locked) 0f else 1f))
        if (locked) {
            Box(Modifier.align(Alignment.BottomEnd).size(size * 0.36f).background(Color.White, CircleShape)
                .border(1.5.dp, Palette.line, CircleShape), Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = DS.inkSecondary, modifier = Modifier.size(size * 0.2f))
            }
        }
    }
}

/** Grows over the status and navigation bars, whose place a full-screen page leaves free. */
@Composable
private fun Modifier.underSystemBars(): Modifier {
    val top = WindowInsets.statusBars.getTop(LocalDensity.current)
    val bottom = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight + top + bottom))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, -top) }
    }
}

/** Light icons in the status bar while the sky is under it; they turn dark again when the page leaves. */
@Composable
fun LightBarIcons(navigation: Boolean = false) {
    val view = LocalView.current
    DisposableEffect(view) {
        val controller = view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        if (navigation) controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = true
            if (navigation) controller?.isAppearanceLightNavigationBars = true
        }
    }
}

/** A paler streak of the sky, by its centre. */
private fun DrawScope.streak(x: Float, y: Float, width: Dp, height: Dp) =
    drawRoundRect(Palette.skyLight, Offset(x - width.toPx() / 2, y - height.toPx() / 2), Size(width.toPx(), height.toPx()),
        CornerRadius(height.toPx() / 2))

/** A league in full screen: the blue sky, its pink clouds, a hill, and the league's object above the words. */
@Composable
fun DuelLeagueBackdrop(league: DuelLeague?, modifier: Modifier = Modifier) {
    BoxWithConstraints(Modifier.underSystemBars().fillMaxSize().clipToBounds().then(modifier)) {
        val middle = maxHeight * 0.34f
        // Smaller on a short screen, so the words keep their half of the page.
        val disc = minOf(210.dp, maxHeight * 0.32f)
        Box(Modifier.fillMaxSize().drawBehind {
            val (w, h) = size
            drawRect(Palette.skyBlue)
            streak(w * 0.8f, h * 0.15f, 90.dp, 32.dp)
            streak(w * 0.16f, h * 0.25f, 60.dp, 22.dp)
            drawCircle(Palette.cloud, 95.dp.toPx(), Offset(w * 0.04f, h * 0.53f))
            drawCircle(Palette.cloud, 75.dp.toPx(), Offset(w * 0.98f, h * 0.55f))
            drawOval(Palette.blueDark, Offset(-w * 0.35f, h * 0.52f), Size(w * 1.7f, h))
            drawCircle(Color.White, disc.toPx() / 2, Offset(w / 2, middle.toPx()))
        })
        val art = disc * 0.65f
        FitImage(DuelLeagueLook.art(league?.position ?: 1), Modifier.align(Alignment.TopCenter).offset(y = middle - art / 2).size(art))
    }
}

/** The words of a league in full screen, at the bottom, under its object; they scroll when they are too tall. */
@Composable
fun BoxScope.DuelLeagueWords(modifier: Modifier = Modifier, spacing: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.47f), Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).wideMargins().padding(24.dp), Arrangement.spacedBy(spacing),
            Alignment.CenterHorizontally, content)
    }
}

/**
 * Two readers face to face: the opponent in the blue sky, the badge on the horizon, the player below it on the
 * white page. On a short screen the avatars are smaller, then the middle of the page scrolls, and the sky with it.
 */
@Composable
fun DuelFacingPage(
    header: @Composable () -> Unit,
    /** Each is given the size of its avatar. */
    opponent: @Composable (Dp) -> Unit,
    badge: @Composable () -> Unit,
    player: @Composable (Dp) -> Unit,
    footer: @Composable () -> Unit,
) {
    LightBarIcons()
    var pageTop by remember { mutableFloatStateOf(0f) }
    var horizon by remember { mutableFloatStateOf(Float.NaN) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.underSystemBars().fillMaxSize().onGloballyPositioned { pageTop = it.positionInRoot().y }.drawBehind {
            drawRect(Color.White)
            val rise = 34.dp.toPx()
            // The curve passes behind the middle of the badge.
            val edge = if (horizon.isNaN()) size.height * 0.52f else horizon - pageTop + rise * 0.8f
            if (edge <= 0f) return@drawBehind
            clipPath(arcBottom(Size(size.width, edge), rise)) {
                drawRect(Palette.skyBlue)
                streak(size.width - 70.dp.toPx(), size.height * 0.15f, 76.dp, 28.dp)
                streak(46.dp.toPx(), size.height * 0.23f, 52.dp, 20.dp)
                drawCircle(Palette.cloud, 65.dp.toPx(), Offset(12.dp.toPx(), edge))
                drawCircle(Palette.cloud, 60.dp.toPx(), Offset(size.width - 14.dp.toPx(), edge))
            }
        })
        Column(Modifier.fillMaxSize().wideMargins(), horizontalAlignment = Alignment.CenterHorizontally) {
            header()
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val viewport = maxHeight
                val avatar = if (viewport < 520.dp) 80.dp else 104.dp
                Box(Modifier.verticalScroll(rememberScrollState()).fillMaxWidth()) {
                    Facing(Modifier.fillMaxWidth().heightIn(min = viewport), { opponent(avatar) }, {
                        Box(Modifier.onGloballyPositioned { horizon = it.positionInRoot().y + it.size.height / 2f }) { badge() }
                    }, { player(avatar) })
                }
            }
            footer()
        }
    }
}

/** The badge a little above the middle, a player in the middle of the space on each side; taller when they need it. */
@Composable
private fun Facing(modifier: Modifier, opponent: @Composable () -> Unit, badge: @Composable () -> Unit, player: @Composable () -> Unit) {
    Layout({
        Box { opponent() }
        Box { badge() }
        Box { player() }
    }, modifier) { (above, middle, below), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val up = above.measure(loose)
        val disc = middle.measure(loose)
        val down = below.measure(loose)
        val gap = 10.dp.roundToPx()
        val top = max(up.height + gap * 2, (constraints.minHeight * 0.47f).toInt() - disc.height / 2)
        val under = top + disc.height
        // The lip of the badge, then the player.
        val bottom = max(down.height + gap * 3, constraints.minHeight - under)
        layout(constraints.maxWidth, under + bottom) {
            up.place((constraints.maxWidth - up.width) / 2, (top - up.height) / 2)
            disc.place((constraints.maxWidth - disc.width) / 2, top)
            down.place((constraints.maxWidth - down.width) / 2, under + (bottom - down.height + gap) / 2)
        }
    }
}
