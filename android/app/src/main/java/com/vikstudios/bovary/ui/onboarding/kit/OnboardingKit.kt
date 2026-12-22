package com.vikstudios.bovary.ui.onboarding.kit

import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.kit.DriftingRow
import com.vikstudios.bovary.ui.onboarding.kit.Thumb
import com.vikstudios.bovary.ui.onboarding.kit.fadedSides
import com.vikstudios.bovary.ui.onboarding.kit.rememberSeconds
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.put

// The pieces the 1.0.2 onboarding pages are built from (OnboardingKit.swift):
// Bovary the ink drop in her poses, the handwritten notes, the page header on
// the leading side, and the frame that pins the button at the bottom.

/** The drawing of Bovary for a pose: "cheer", "zen", "explore", "peek", "wave", "think", "gift", "gift2". */
fun mascotDrawable(pose: String): Int = when (pose) {
    "zen" -> R.drawable.mascot_zen
    "explore" -> R.drawable.mascot_explore
    "peek" -> R.drawable.mascot_peek
    "wave" -> R.drawable.mascot_wave
    "think" -> R.drawable.mascot_think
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
    val swing by float.animateFloat(-1f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "lift")
    val still = reducedMotion
    val density = LocalDensity.current
    Image(
        painterResource(mascotDrawable(pose)), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size * 1.25f)
            .clearAndSetSemantics {}
            .graphicsLayer {
                val lift = if (still) 0f else swing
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
                Text(subtitle, style = sans(16).copy(lineHeight = 22.sp), color = Palette.muted)
            }
        }
        if (peek) Mascot(72.dp, "peek", Modifier.offset(y = (-6).dp))
    }
}

/** Bovary, and the title of the page in a bubble under her. */
@Composable
private fun SpokenTitle(title: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Mascot(72.dp)
        Bubble(Modifier.rise(0.08)) {
            Text(title, style = slab(23), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
        }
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
    /** Bovary says the title, in a bubble under her, instead of a plain heading. */
    spoken: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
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
                    when {
                        title == null -> Unit
                        spoken -> SpokenTitle(title)
                        else -> PageHeader(title, subtitle = subtitle, accent = accent, peek = peek)
                    }
                    content()
                }
            }
            OnboardingFooter(cta, enabled, footnote, secondary, onSecondary, next)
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
                Text(subtitle, style = sans(17).copy(lineHeight = 24.sp), color = Palette.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.rise(0.12))
            }
        }
    }
}

/** The bar that fills as the onboarding moves on; on a black page, white on a faint track. */
@Composable
fun OnboardingProgress(fraction: Float, modifier: Modifier = Modifier, dark: Boolean = false) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(380), label = "progress")
    val label = tr("Progress")
    BoxWithConstraints(modifier.height(8.dp).fillMaxWidth().clip(CircleShape)
        .background(if (dark) Color.White.copy(alpha = 0.2f) else Palette.line)
        .clearAndSetSemantics { contentDescription = "$label ${(fraction * 100).toInt()} %" }) {
        Box(Modifier.width(maxOf(6.dp, maxWidth * animated)).height(8.dp).clip(CircleShape)
            .background(if (dark) Color.White else Palette.brandBlue))
    }
}

/** The small capitals over a group: "WHAT YOU'LL READ ABOUT". The key is translated here. */
@Composable
fun SmallCaps(text: String, modifier: Modifier = Modifier, size: Int = 13, color: Color = Palette.muted) {
    Text(tr(text).uppercase(Translations.language.locale),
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

/** Seconds since the page arrived, frame by frame. It stands still with reduced motion. */
@Composable
fun rememberSeconds(): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (reducedMotion) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1e9f }
    }
    return seconds
}

/** The small copies of the pictures, by name and side. */
private val thumbs = LruCache<String, ImageBitmap>(48)

/**
 * A picture of the app cropped to a small square. Read off the main thread at
 * the size it is shown: a page that drifts twenty of them must stay light.
 */
@Composable
fun Thumb(name: String, side: Dp, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    val pixels = with(LocalDensity.current) { side.roundToPx() }.coerceAtLeast(1)
    val key = "$name-$pixels"
    val picture by produceState(thumbs[key], key) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val id = Images.res(name)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, id, bounds)
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= pixels) sample *= 2
            BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply {
                inSampleSize = sample
                inScaled = false
            })?.asImageBitmap()?.also { thumbs.put(key, it) }
        }
    }
    Box(modifier.size(side)) {
        picture?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

/**
 * A row of pictures that drifts sideways for ever, `speed` points a second (to
 * the right when negative). The set is laid end to end as many times as the
 * width needs, so the loop never shows.
 */
@Composable
fun DriftingRow(count: Int, side: Dp, spacing: Dp, height: Dp, speed: Float, seconds: FloatState,
    item: @Composable (Int) -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height).clipToBounds()) {
            val period = (side + spacing) * count
            val copies = ceil(maxWidth / period).toInt() + 1
            Row(
                Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true).graphicsLayer {
                    translationX = -(seconds.floatValue * speed).mod(period.value) * density
                },
                horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(copies * count) { item(it % count) }
            }
        }
    }
}

/** The two sides of a row fade out over `share` of its width. */
fun Modifier.fadedSides(share: Float): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, share to Color.Black, 1 - share to Color.Black,
            1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }
