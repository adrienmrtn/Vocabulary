package com.vikstudios.bovary.ui.duels.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.delay

/**
 * The design tokens of the duel screens (`DS` in DuelSupport.swift), drawn in
 * Bovary's colours. Text sizes on iOS: largeTitle 34, title 28, title2 22,
 * title3 20, headline and body 17, callout 16, subheadline 15, footnote 13,
 * caption 12, caption2 11, given to `sans` or `slab`.
 */
object DS {
    val canvas = Color.White
    val surface = Color.White
    val surfaceMuted = Palette.mist
    val ink = Palette.ink
    val inkSecondary = Palette.muted
    val inkTertiary = Color(0xFF8F8984)
    val accent = Palette.brandBlue
    val accentTint = Palette.blueTint
    val hairline = Palette.lip
    val success = Color(0xFF1F9D5C)
    val successTint = Color(0xFFE3F4EA)
    val danger = Color(0xFFD64545)
    val dangerTint = Color(0xFFFBE6E4)
    val warm = Palette.sunYellow

    val radius = 16.dp
    val radiusSmall = 12.dp

    val xs = 6.dp
    val s = 12.dp
    val m = 16.dp
    val l = 20.dp
    val xl = 28.dp
}

/** The colours of the leagues, the trophies and the play screen (`DuelPalette`, `DuelTheme`). */
object DuelPalette {
    val saffron = Palette.sunYellow
    val coral = Palette.coral
    val navy = Palette.brandBlue
    val cream = Palette.mist
    val night = Palette.ink

    /** The label of a round that is not being played. */
    val faint = Color(0xFFB0A8A2)

    /** Secondary text on a league's colour. */
    val onArtSecondary = Color.White.copy(alpha = 0.86f)

    val confetti = listOf(saffron, coral, navy, Palette.lagoon, Palette.skyLight)
}

/** "#1A3A6B"; an unreadable value gives the navy of the duels. */
fun duelColor(hex: String?): Color {
    val value = hex.orEmpty().trim { it in "# " }.takeIf { it.length == 6 }?.toLongOrNull(16) ?: 0x1A3A6B
    return Color(0xFF000000 or value)
}

/** A white card with a crisp border and a small lip. */
fun Modifier.dsCard(radius: Dp = DS.radius, fill: Color = DS.surface, padding: Dp = DS.l, lip: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.fillMaxWidth().background(if (lip) DS.hairline else Color.Transparent, shape)
        .padding(bottom = if (lip) 2.dp else 0.dp)
        .background(fill, shape).border(1.5.dp, DS.hairline, shape).padding(padding)
}

enum class DSOptionState { IDLE, SELECTED, CORRECT, WRONG, DIMMED }

/** The ground of an answer: its colours follow what happened to it. */
fun Modifier.dsOptionCard(state: DSOptionState = DSOptionState.IDLE, radius: Dp = DS.radius): Modifier = composed {
    val fill by animateColorAsState(when (state) {
        DSOptionState.IDLE, DSOptionState.DIMMED -> DS.surface
        DSOptionState.SELECTED -> DS.accentTint
        DSOptionState.CORRECT -> DS.successTint
        DSOptionState.WRONG -> DS.dangerTint
    }, label = "fill")
    val border by animateColorAsState(when (state) {
        DSOptionState.IDLE, DSOptionState.DIMMED -> DS.hairline
        DSOptionState.SELECTED -> DS.accent
        DSOptionState.CORRECT -> DS.success
        DSOptionState.WRONG -> DS.danger
    }, label = "border")
    val alpha by animateFloatAsState(if (state == DSOptionState.DIMMED) 0.6f else 1f, label = "alpha")
    val shape = RoundedCornerShape(radius)
    graphicsLayer { this.alpha = alpha }.background(border, shape).padding(bottom = 2.dp)
        .background(fill, shape).border(1.5.dp, border, shape)
}

/** The big blue button of the duels, on its darker lip. The title is already translated; the caller picks the haptic. */
@Composable
fun DSPrimaryButton(title: String, modifier: Modifier = Modifier, fill: Color = DS.accent, foreground: Color = Color.White,
                    enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val drop by animateDpAsState(if (pressed) 3.dp else 0.dp, label = "press")
    val shape = RoundedCornerShape(DS.radius)
    Box(modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.45f }) {
        Box(Modifier.matchParentSize().padding(top = 3.dp)
            .background(if (fill == DS.accent) Palette.blueDark else fill.copy(alpha = 0.75f), shape))
        Row(Modifier.padding(bottom = 3.dp).offset(y = drop).fillMaxWidth().clip(shape).background(fill)
            .clickable(interaction, ripple(), enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 17.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, tint = foreground, modifier = Modifier.size(18.dp))
            Text(title, style = sans(17, FontWeight.Bold), color = foreground, textAlign = TextAlign.Center, maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
fun DSSecondaryButton(title: String, modifier: Modifier = Modifier, foreground: Color = DS.ink, enabled: Boolean = true,
                      onClick: () -> Unit) {
    val shape = RoundedCornerShape(DS.radius)
    Text(title, style = sans(17, FontWeight.SemiBold), color = foreground, textAlign = TextAlign.Center, maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.45f }.clip(shape)
            .background(DS.surface).border(1.5.dp, DS.hairline, shape)
            .clickable(enabled, role = Role.Button) { Haptics.tap(); onClick() }.padding(16.dp))
}

/** A round grey button with an icon; `label` (already translated) is read by TalkBack. */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(48.dp).semantics { contentDescription = label; role = Role.Button }.clip(CircleShape)
        .background(Palette.mist).border(1.5.dp, DS.hairline, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = DS.ink, modifier = Modifier.size(20.dp))
    }
}

/** A small heading in capitals (`DSEyebrow`, and `DuelSectionTitle` with `inkSecondary` and size 12). */
@Composable
fun DSEyebrow(text: String, modifier: Modifier = Modifier, color: Color = DS.accent, size: Int = 11) {
    Text(text.capitals(), modifier, style = sans(size, FontWeight.Bold).tracked(0.9), color = color)
}

/** A heading for a section of the page, with an optional quieter detail. */
@Composable
fun DuelSectionHeader(title: String, modifier: Modifier = Modifier, detail: String? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 28.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = slab(20), color = DS.ink, modifier = Modifier.weight(1f, fill = false))
        if (detail != null) Text(detail, style = slab(20), color = DS.inkSecondary, maxLines = 1)
    }
}

// Motion

/** Rows that rise one after the other. */
fun Modifier.dsStagger(index: Int, step: Float = 0.06f, base: Float = 0.05f, lift: Dp = 14.dp): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(((base + index * step) * 1000).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 130f))
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        if (!reducedMotion) {
            translationY = (1 - progress.value) * lift.toPx()
            scaleX = 0.97f + 0.03f * progress.value
            scaleY = scaleX
        }
    }
}

fun Modifier.dsPopIn(delaySeconds: Float = 0f): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((delaySeconds * 1000).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 220f))
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        if (!reducedMotion) {
            scaleX = 0.4f + 0.6f * progress.value
            scaleY = scaleX
        }
    }
}

/** Shakes sideways each time the trigger changes. */
fun Modifier.dsShake(trigger: Int): Modifier = composed {
    val shift = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0 || reducedMotion) return@LaunchedEffect
        shift.animateTo(0f, keyframes {
            durationMillis = 380
            (0..5).forEach { (if (it % 2 == 0) 7f else -7f) at 32 + it * 63 }
        })
    }
    graphicsLayer { translationX = shift.value.dp.toPx() }
}
