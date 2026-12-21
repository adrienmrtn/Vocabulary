package com.vikstudios.bovary.ui.onboarding.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

// The pieces the 1.0.2 onboarding pages are built from (OnboardingKit.swift):
// Bovary the ink drop in her poses, the handwritten notes, the page header on
// the leading side, and the frame that pins the button at the bottom.

/** The grey of the quieter lines under the titles (0x4A5257 on iOS). */
val Slate = Color(0xFF5C5753)

/** The drawing of Bovary for a pose: "cheer", "zen", "explore", "peek", "gift", "gift2". */
fun mascotDrawable(pose: String): Int = when (pose) {
    "zen" -> R.drawable.mascot_zen
    "explore" -> R.drawable.mascot_explore
    "peek" -> R.drawable.mascot_peek
    "gift" -> R.drawable.mascot_gift
    "gift2" -> R.drawable.mascot_gift2
    else -> R.drawable.mascot_cheer
}

/**
 * Bovary herself, the ink drop. She pops in, then floats gently. As on iOS,
 * the drawing takes a quarter more room than `size`.
 */
@Composable
fun Mascot(size: Dp = 72.dp, pose: String = "cheer", modifier: Modifier = Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
    val float = rememberInfiniteTransition(label = "float")
    val lift by float.animateFloat(-1f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "lift")
    val density = LocalDensity.current
    Image(
        painterResource(mascotDrawable(pose)), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size * 1.25f)
            .clearAndSetSemantics {}
            .graphicsLayer {
                val scale = 0.6f + 0.4f * appear.value
                scaleX = scale
                scaleY = scale
                alpha = appear.value.coerceIn(0f, 1f)
                rotationZ = 2f * lift
                translationY = with(density) { (-3).dp.toPx() } * lift
            },
    )
}

/** Bovary in a round disc, mint unless told otherwise. */
@Composable
fun MascotDisc(pose: String = "cheer", size: Dp = 230.dp, fill: Color = Palette.blueTint, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(fill).clearAndSetSemantics {},
        contentAlignment = Alignment.Center) {
        Mascot(size * 0.9f / 1.25f, pose)
    }
}

/** A few words on a yellow pill: what a page or a card is about. */
@Composable
fun TagPill(text: String, modifier: Modifier = Modifier, fill: Color = Palette.sunYellow, size: Int = 13) {
    Text(text, style = sans(size, FontWeight.SemiBold), color = Palette.ink, maxLines = 2, textAlign = TextAlign.Center,
        modifier = modifier.clip(CircleShape).background(fill).padding(horizontal = 10.dp, vertical = 4.dp))
}

/** Once a handwritten line: now the same words on a yellow pill. The size and colour asked are not used. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun HandText(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 30,
    color: Color = Palette.brandBlue,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    TagPill(text, modifier)
}

/**
 * The heading of a question page: a large title on the leading side and a
 * quieter line under it. A handwritten word can sit above the title, and
 * Bovary can peek in from the trailing side.
 */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** A few handwritten words above the title, already translated. */
    accent: String? = null,
    /** Bovary peeks in, on the trailing side of the title. */
    peek: Boolean = false,
) {
    Row(modifier.fillMaxWidth().rise(0.05).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (accent != null) {
                TagPill(accent)
            }
            Text(title, style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink)
            if (subtitle != null) {
                Text(subtitle, style = sans(16).copy(lineHeight = 22.sp), color = Slate)
            }
        }
        if (peek) Mascot(72.dp, "peek", Modifier.offset(y = (-6).dp))
    }
}

/**
 * The frame of a page: the header on top, the content under it, the button
 * pinned at the bottom. The content scrolls only when it does not fit. With
 * `centered`, a short page sits in the middle of the space it has.
 */
@Composable
fun OnboardingPage(
    cta: String,
    next: () -> Unit,
    modifier: Modifier = Modifier,
    /** Already translated. With no title, the content draws its own top. */
    title: String? = null,
    subtitle: String? = null,
    accent: String? = null,
    peek: Boolean = false,
    centered: Boolean = false,
    enabled: Boolean = true,
    footnote: String? = null,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    /** Drawn behind the page, under the button too (the ruled paper of the daily page). */
    background: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        background()
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val height = maxHeight
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
                            top = OnboardingLayout.top, bottom = OnboardingLayout.gap)
                        .then(if (centered) Modifier.heightIn(min = height - OnboardingLayout.top - OnboardingLayout.gap)
                        else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (centered) Arrangement.spacedBy(22.dp, Alignment.CenterVertically)
                    else Arrangement.spacedBy(22.dp),
                ) {
                    if (title != null) PageHeader(title, subtitle = subtitle, accent = accent, peek = peek)
                    content()
                }
            }
            OnboardingFooter(cta, enabled, footnote, secondary, onSecondary, next)
        }
    }
}

/**
 * A page where Bovary only talks: Bovary, and under her a bubble with a
 * yellow pill, the title and a quieter line. Texts already translated.
 */
@Composable
fun MessagePage(pose: String, accent: String, title: String, subtitle: String, cta: String, next: () -> Unit) {
    OnboardingPage(cta = cta, next = next, centered = true) {
        Column(Modifier.fillMaxWidth().padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Mascot(150.dp, pose)
            Bubble(Modifier.rise(0.1)) {
                Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagPill(accent)
                    Text(title, style = slab(24).copy(lineHeight = 30.sp), color = Palette.ink, textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() })
                    Text(subtitle, style = sans(16).copy(lineHeight = 23.sp), color = Slate, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * A page that tells one thing with a picture: the illustration in a rounded
 * frame, a yellow pill, the title and a quieter line. Texts already translated.
 */
@Composable
fun StoryPage(art: String, title: String, next: () -> Unit, tag: String? = null, subtitle: String? = null,
    cta: String = "Continue") {
    OnboardingPage(cta = cta, next = next) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FillImage(art, Modifier.padding(bottom = 8.dp).fillMaxWidth().height(320.dp)
                .clip(RoundedCornerShape(28.dp)).clearAndSetSemantics {})
            if (tag != null) TagPill(tag)
            Text(title, style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.rise(0.08).semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = sans(17).copy(lineHeight = 24.sp), color = Slate, textAlign = TextAlign.Center,
                    modifier = Modifier.rise(0.12))
            }
        }
    }
}

/** The curve under a picture that runs edge to edge at the top of a page (`ArcBottom` on iOS). */
class ArcBottom(private val rise: Dp = 44.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        with(density) {
            path.moveTo(0f, 0f)
            path.lineTo(size.width, 0f)
            path.lineTo(size.width, size.height - 10.dp.toPx())
            path.quadraticTo(size.width / 2f, size.height - rise.toPx() * 1.6f, 0f, size.height)
            path.close()
        }
        return Outline.Generic(path)
    }
}

/** The bar that fills as the onboarding moves on. */
@Composable
fun OnboardingProgress(fraction: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(380), label = "progress")
    val label = tr("Progress")
    BoxWithConstraints(modifier.height(8.dp).fillMaxWidth().clip(CircleShape).background(Palette.line)
        .clearAndSetSemantics { contentDescription = "$label ${(fraction * 100).toInt()} %" }) {
        Box(Modifier.width(maxOf(6.dp, maxWidth * animated)).height(8.dp).clip(CircleShape).background(Palette.brandBlue))
    }
}

/** The small capitals over a group: "WHAT YOU'LL READ ABOUT". The key is translated here. */
@Composable
fun SmallCaps(text: String, modifier: Modifier = Modifier, size: Int = 13, color: Color = Palette.muted) {
    Text(tr(text).uppercase(com.vikstudios.bovary.data.Translations.language.locale),
        style = sans(size, FontWeight.Bold).copy(letterSpacing = 0.6.sp), color = color, modifier = modifier)
}

/**
 * A text that shrinks to fit its line rather than being cut, down to `smallest`
 * of its size (`minimumScaleFactor` on iOS).
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    smallest: Float = 0.6f,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
) {
    val size = style.fontSize
    BasicText(
        text, modifier, style = style.copy(color = color, textAlign = textAlign ?: style.textAlign),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = size * smallest, maxFontSize = size, stepSize = 0.5.sp),
    )
}
