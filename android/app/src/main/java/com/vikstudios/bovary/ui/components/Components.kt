package com.vikstudios.bovary.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The measures shared by all the onboarding pages, so nothing shifts from one to the next. */
object OnboardingLayout {
    val side = 24.dp
    val top = 14.dp
    val bottom = 12.dp
    /** The space kept under the scrolling part, above the button. */
    val gap = 20.dp
    /** The illustration that stands in for Bovary on some questions. */
    val art = 112.dp
}

// Motion (Motion.swift)

/** Fades a view in while it rises a little. Use increasing delays to stagger a list. */
fun Modifier.rise(delaySeconds: Double = 0.0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((delaySeconds * 1000).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    }
    val lift = with(LocalDensity.current) { 16.dp.toPx() }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * lift
    }
}

/** Pops a view in with a small overshoot. */
fun Modifier.pop(delaySeconds: Double = 0.0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((delaySeconds * 1000).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
    }
    graphicsLayer {
        val scale = 0.2f + 0.8f * progress.value
        scaleX = scale
        scaleY = scale
        alpha = progress.value.coerceIn(0f, 1f)
    }
}

/** Shows or hides a block in place, so the layout does not jump when it arrives. */
fun Modifier.reveal(shown: Boolean): Modifier = composed {
    val progress by animateFloatAsState(
        if (shown) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "reveal",
    )
    val lift = with(LocalDensity.current) { 18.dp.toPx() }
    graphicsLayer {
        alpha = progress.coerceIn(0f, 1f)
        translationY = (1f - progress) * lift
        val scale = 0.96f + 0.04f * progress
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Something to tap, with the Material ripple (clipped by the shape clipped
 * before it) and an optional haptic. `ripple = false` for wide surfaces that
 * only catch taps, such as the veil over a page that is busy.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    haptic: Boolean = false,
    ripple: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    this.clickable(interactionSource = interaction, indication = if (ripple) ripple() else null, enabled = enabled) {
        if (haptic) Haptics.tap()
        onClick()
    }
}

/** The warm grey card, with no line around it (`.card()` on iOS). */
fun Modifier.card(radius: Dp = 18.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(Palette.mist, shape)
}

/** A soft shadow under a shape, as the iOS cards have. */
fun Modifier.softShadow(radius: Dp, shape: Shape, opacity: Float = 0.12f): Modifier =
    this.shadow(radius, shape, ambientColor = Palette.ink.copy(alpha = opacity), spotColor = Palette.ink.copy(alpha = opacity))

// Shared pieces (Theme.swift)

@Composable
fun PrimaryButton(
    title: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Off where the action fires a haptic of its own, as a page change does. */
    haptic: Boolean = true,
    onClick: () -> Unit,
) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, tween(200), label = "enabled")
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 59.dp)
            .graphicsLayer { this.alpha = alpha }
            // A pill on a darker lip, three points lower: the button looks pressable.
            .background(Palette.blueDark, CircleShape)
            .padding(bottom = 3.dp)
            .clip(CircleShape)
            .background(Palette.brandBlue)
            .semantics { role = Role.Button }
            .pressable(enabled = enabled, haptic = haptic, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Two lines at most, for long translations or large text.
        Text(tr(title), style = sans(16, FontWeight.SemiBold), color = Color.White, maxLines = 2,
            textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

/**
 * The row of every list of choices: the text on the leading side, a mark on
 * the trailing side. A short text gives a 56-point pill; a longer one wraps.
 */
@Composable
fun ChoicePill(
    text: String,
    modifier: Modifier = Modifier,
    /** A quieter line under the text, already translated. */
    hint: String? = null,
    /** An emoji drawn before the text, such as a flag. */
    emoji: String? = null,
    /** A picture drawn before the text, such as a flag, by its iOS name. */
    image: String? = null,
    fill: Color = Palette.mist,
    stroke: Color = Color.Transparent,
    strokeWidth: Dp = 2.dp,
    trailing: @Composable () -> Unit = {},
) {
    // A warm grey rounded row; the chosen one takes a soft blue and a blue line from its caller.
    val shape = RoundedCornerShape(16.dp)
    // Clipped first, so the ripple of a tap keeps the pill's rounded shape.
    Row(
        Modifier.clip(shape).then(modifier)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fill, shape)
            .border(strokeWidth, stroke, shape)
            .padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (emoji != null) Text(emoji, fontSize = 24.sp)
        if (image != null) FitImage(image, Modifier.size(30.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, style = sans(17, if (hint == null) FontWeight.Medium else FontWeight.SemiBold),
                color = Palette.ink, maxLines = 3)
            if (hint != null) {
                Text(hint, style = sans(14), color = Palette.muted, maxLines = 2)
            }
        }
        trailing()
    }
}

/** A disc (a rounded square for several answers), filled blue with a white tick once chosen. Its size never changes. */
@Composable
fun ChoiceMark(on: Boolean, multiple: Boolean = false) {
    val shape = RoundedCornerShape(if (multiple) 8.dp else 13.dp)
    val fill by animateColorAsState(if (on) Palette.brandBlue else Color.White, tween(150), label = "mark")
    Box(Modifier.size(26.dp).background(fill, shape).border(2.dp, if (on) Palette.brandBlue else Palette.lip, shape),
        contentAlignment = Alignment.Center) {
        if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

/** An illustration that fills its frame, cropped, whatever the image's own size. */
@Composable
fun FillImage(name: String, modifier: Modifier = Modifier) {
    Image(painterResource(Images.res(name)), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier)
}

/** A drawing shown whole inside its frame, never cropped. The illustrations have soft corners that follow their size. */
@Composable
fun FitImage(name: String, modifier: Modifier = Modifier, ground: Color? = null) {
    val painter = painterResource(Images.res(name))
    val corners = if (name.startsWith("iso_")) Modifier.softCorners(painter.intrinsicSize) else Modifier
    // On a tinted ground the white of the drawing takes the ground's colour.
    Image(painter, contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier.then(corners), colorFilter = ground?.let { ColorFilter.tint(it, BlendMode.Multiply) })
}

/** Rounds the picture itself, wherever it is fitted in the middle of its frame (`SoftSquare` on iOS). */
private fun Modifier.softCorners(picture: Size): Modifier = drawWithContent {
    val scale = minOf(size.width / picture.width, size.height / picture.height)
    val fitted = Size(picture.width * scale, picture.height * scale)
    val corner = Offset((size.width - fitted.width) / 2, (size.height - fitted.height) / 2)
    val outline = RoundRect(Rect(corner, fitted), CornerRadius(minOf(fitted.width, fitted.height) * 0.22f))
    clipPath(Path().apply { addRoundRect(outline) }) { this@drawWithContent.drawContent() }
}

/** A character on a background: the app icon, as drawn in the app. */
@Composable
fun IconTile(character: Int, background: Int, modifier: Modifier = Modifier) {
    val safeCharacter = character.coerceIn(0, IconOptions.characters.size - 1)
    val safeBackground = background.coerceIn(0, IconOptions.backgrounds.size - 1)
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val shape = RoundedCornerShape(maxWidth * 0.23f)
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Color(IconOptions.backgrounds[safeBackground].color))
                .border(1.5.dp, Palette.line, shape),
        ) {
            Image(painterResource(Images.res(IconOptions.characters[safeCharacter].image)), contentDescription = null,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The small capitals that name a card: "WORD OF THE DAY". */
@Composable
fun CardLabel(text: String, modifier: Modifier = Modifier, color: Color = Palette.brandBlue) {
    Text(tr(text).uppercase(com.vikstudios.bovary.data.Translations.language.locale),
        style = sans(12, FontWeight.Bold).copy(letterSpacing = 1.6.sp), color = color, modifier = modifier)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(tr(text).uppercase(com.vikstudios.bovary.data.Translations.language.locale),
        style = sans(12, FontWeight.SemiBold).copy(letterSpacing = 1.sp), color = Palette.muted,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp))
}

/** The serif title that opens a group of cards on a tab. The key is translated here. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(tr(text), style = serif(22), color = Palette.ink,
        modifier = modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() })
}

/** Today, in the app's language: "Monday 7 December". */
fun todayLine(): String {
    val locale = Translations.language.locale
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    return LocalDate.now().format(DateTimeFormatter.ofPattern(pattern, locale))
}

/**
 * The top of a tab: today's date and the title in white on a blue sky with
 * pink clouds, cut by an arc at the bottom, with room for a button on the
 * trailing side. It runs from edge to edge and under the status bar, past the
 * column's own margins.
 */
@Composable
fun ScreenHeader(
    title: String,
    /** A small line above the title, already translated; null for none. */
    eyebrow: String? = remember { todayLine() },
    trailing: @Composable () -> Unit = {},
) {
    // The page keeps to a column on a wide screen: the sky goes on to the edges.
    val bleed = 20.dp + pageMargin()
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val extra = bleed.roundToPx() * 2
                val wide = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                // The arc overlaps the page a little.
                layout(constraints.maxWidth, placeable.height - 8.dp.roundToPx()) { placeable.place(-bleed.roundToPx(), 0) }
            }
            .skyBackdrop(),
    ) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = bleed, end = bleed, top = 14.dp, bottom = 62.dp),
            verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (eyebrow != null) {
                    Text(eyebrow.capitals(), style = sans(12, FontWeight.SemiBold).tracked(1.2),
                        color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FitText(tr(title), serif(32), Color.White, Modifier.semantics { heading() }, minScale = 0.7f,
                    textAlign = TextAlign.Start)
            }
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** The blue sky of a tab header: a paler streak, pink clouds on the lower corners, and a curve where it meets the page. */
fun Modifier.skyBackdrop(): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    // Mirrored with the text in a right-to-left language, so the streak stays clear of the date.
    scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) { clipPath(arcBottom(size, 30.dp.toPx())) {
        drawRect(Palette.skyBlue)
        drawRoundRect(Palette.skyLight, Offset(w - 135.dp.toPx(), 13.dp.toPx()), Size(70.dp.toPx(), 26.dp.toPx()),
            CornerRadius(13.dp.toPx()))
        drawCircle(Palette.cloud, 60.dp.toPx(), Offset(30.dp.toPx(), h + 6.dp.toPx()))
        drawCircle(Palette.cloud, 55.dp.toPx(), Offset(w - 45.dp.toPx(), h + 8.dp.toPx()))
        drawCircle(Palette.cloud, 45.dp.toPx(), Offset(w + 5.dp.toPx(), h - 16.dp.toPx()))
    } }
}

/** A rectangle whose bottom edge curves up in the middle (`ArcBottom` on iOS). */
fun arcBottom(size: Size, rise: Float): Path = Path().apply {
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    quadraticTo(size.width / 2, size.height - rise * 1.6f, 0f, size.height)
    close()
}

// Onboarding kit (OnboardingKit.swift)

/** Bovary herself: the app's icon. It pops in, then floats gently. */
@Composable
fun Mascot(size: Dp = 72.dp, modifier: Modifier = Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
    val float = rememberInfiniteTransition(label = "float")
    val lift by float.animateFloat(-1f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "lift")
    val density = LocalDensity.current
    IconTile(0, 0, modifier
        .size(size)
        .graphicsLayer {
            val scale = 0.6f + 0.4f * appear.value
            scaleX = scale
            scaleY = scale
            alpha = appear.value.coerceIn(0f, 1f)
            rotationZ = 2f * lift
            translationY = with(density) { (-3).dp.toPx() } * lift
        }
        .softShadow(size * 0.12f, RoundedCornerShape(size * 0.23f), 0.14f))
}

/** The little point that ties a bubble to whoever is speaking above it. */
private val BubbleTip = GenericShape { size, _ ->
    moveTo(0f, size.height)
    lineTo(size.width / 2f, 0f)
    lineTo(size.width, size.height)
    close()
}

/** A white speech bubble with a soft shadow, pointing up at the mascot. */
@Composable
fun Bubble(modifier: Modifier = Modifier, pointer: Boolean = true, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (pointer) {
            Box(Modifier.offset(y = (-11).dp).size(24.dp, 12.dp).background(Color.White, BubbleTip))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .softShadow(14.dp, shape, 0.09f)
                .background(Color.White, shape)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/** Bovary and what she says: a title in serif, and a quieter line under it. Both already translated. */
@Composable
fun Speech(
    title: String,
    subtitle: String? = null,
    mascot: Dp = 72.dp,
    modifier: Modifier = Modifier,
    /** An illustration drawn in Bovary's place, for the pages about books and words. */
    art: String? = null,
) {
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (art != null) FloatingArt(art, OnboardingLayout.art) else Mascot(mascot)
        Bubble(Modifier.padding(horizontal = 10.dp).rise(0.08)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = serif(26), color = Palette.ink, textAlign = TextAlign.Center)
                if (subtitle != null) {
                    Text(subtitle, style = serif(17, bold = false), color = Palette.muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * The main button of a page, always at the same place, with an optional
 * reassuring line under it, or a quieter second choice ("Not now").
 */
@Composable
fun OnboardingFooter(
    cta: String,
    enabled: Boolean = true,
    footnote: String? = null,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    onClick: () -> Unit,
) {
    Column(
        Modifier.padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = 8.dp,
            bottom = OnboardingLayout.bottom),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrimaryButton(cta, enabled = enabled, haptic = false, onClick = onClick)
        if (secondary != null) {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).semantics { role = Role.Button }
                .pressable(onClick = onSecondary), contentAlignment = Alignment.Center) {
                Text(tr(secondary), style = sans(16, FontWeight.SemiBold), color = Palette.brandBlue,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
        if (footnote != null) {
            Text(footnote, style = sans(13), color = Palette.muted, textAlign = TextAlign.Center)
        }
    }
}

/**
 * The frame of a page: Bovary and her line on top, the content under it, the
 * button pinned at the bottom. The content scrolls only when it does not fit.
 * With `centered`, a short page sits in the middle of the space it has.
 */
@Composable
fun OnboardingPage(
    cta: String,
    next: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    mascot: Dp = 72.dp,
    centered: Boolean = false,
    enabled: Boolean = true,
    /** An illustration drawn in Bovary's place above the title. */
    art: String? = null,
    footnote: String? = null,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val height = maxHeight
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = OnboardingLayout.top,
                        bottom = OnboardingLayout.gap)
                    .then(if (centered) Modifier.heightIn(min = height - OnboardingLayout.top - OnboardingLayout.gap) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (centered) Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
                else Arrangement.spacedBy(20.dp),
            ) {
                if (title != null) Speech(title, subtitle, mascot, art = art)
                content()
            }
        }
        OnboardingFooter(cta, enabled, footnote, secondary, onSecondary, next)
    }
}

/** The bar that fills as the onboarding moves on. */
@Composable
fun OnboardingProgress(fraction: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(380), label = "progress")
    BoxWithConstraints(modifier.height(6.dp).fillMaxWidth().clip(CircleShape).background(Palette.line)) {
        Box(Modifier.width(maxOf(6.dp, maxWidth * animated)).height(6.dp).clip(CircleShape).background(Palette.brandBlue))
    }
}

/** The dots under a set of cards: the current one is a longer dash. */
@Composable
fun PageDots(count: Int, index: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { dot ->
            val width by animateFloatAsState(if (dot == index) 22f else 7f, spring(dampingRatio = 0.8f), label = "dot")
            Box(Modifier.size(width.dp, 7.dp).clip(CircleShape)
                .background(if (dot == index) Palette.brandBlue else Palette.line))
        }
    }
}

/** The line that ends a page that plays itself. It pulses once it is shown. */
@Composable
fun TapToContinue(shown: Boolean, onClick: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val level by pulse.animateFloat(0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "level")
    Box(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .graphicsLayer { alpha = if (shown) level else 0f }
            .clickable(enabled = shown, interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(tr("Tap to continue"), style = sans(16, FontWeight.SemiBold), color = Palette.muted)
    }
}

/** An illustration that pops in, then floats gently for as long as it is on screen. */
@Composable
fun FloatingArt(name: String, size: Dp) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { launch { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) } }
    val float = rememberInfiniteTransition(label = "art")
    val lift by float.animateFloat(-1f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "lift")
    val density = LocalDensity.current
    val shape = RoundedCornerShape(size * 0.13f)
    FillImage(name, Modifier
        .size(size)
        .graphicsLayer {
            val scale = 0.7f + 0.3f * appear.value
            scaleX = scale
            scaleY = scale
            alpha = appear.value.coerceIn(0f, 1f)
            rotationZ = 1.5f * lift
            translationY = with(density) { (-5).dp.toPx() } * lift
        }
        .softShadow(14.dp, shape)
        .clip(shape))
}

/** A thin line between rows. */
@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Palette.line))
}

/** Space that grows to fill a column, never less than `min`. */
@Composable
fun androidx.compose.foundation.layout.ColumnScope.Filler(min: Dp = 12.dp) {
    Spacer(Modifier.heightIn(min = min).weight(1f))
}

/** Draws nothing; keeps a fixed slot. */
fun Modifier.invisible(hidden: Boolean): Modifier = this.drawBehind { }.graphicsLayer { if (hidden) alpha = 0f }
