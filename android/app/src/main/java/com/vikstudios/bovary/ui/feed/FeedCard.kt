package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.arcBottom
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.lessons.LessonCover
import com.vikstudios.bovary.ui.lessons.LessonDirection
import com.vikstudios.bovary.ui.lessons.leadingBar
import com.vikstudios.bovary.ui.lessons.standsOnDark
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.roundToInt

/** The pill over a title: what the page is, already translated, with its kit drawing. */
internal class FeedBadge(val text: String, val art: String, val ground: Color = Palette.blueTint)

/** The share of the page the picture takes: half of it, down to a third under a long text. */
private const val TALLEST = 0.5f
private const val SHORTEST = 0.34f

/** The share of a wide page it takes beside the words. */
private const val BESIDE = 0.46f

/** How much smaller the texts may be set when they do not fit under the shortest picture. */
private val textScales = listOf(1f, 0.92f, 0.85f, 0.78f, 0.7f)

/**
 * The one card of the feed: a word, a speech, a quotation, an expression or a
 * question all wear it. A picture from edge to edge that ends on a curve,
 * like, save and share on its lower corner, then on the leading side a badge,
 * the title, a few lines, and one blue button at the same height on every
 * page. (`FeedCard` on iOS.)
 */
@Composable
internal fun FeedCard(
    theme: AppTheme,
    badge: FeedBadge,
    title: String,
    /** The title of the button, already translated. */
    cta: String,
    /** The picture's name; empty for a cover set in type, from `lesson`. */
    cover: String,
    liked: Boolean,
    like: () -> Unit,
    shareText: String,
    onShare: () -> Unit,
    /** Told where the tap came from: "card" or "button". */
    open: (String) -> Unit,
    lesson: Lesson? = null,
    /** The line over the title: who said it, and when. */
    kicker: String? = null,
    titleSize: Int = 30,
    titleLines: Int = 3,
    ctaIcon: ImageVector = Icons.Filled.PlayArrow,
    hint: Boolean = false,
    /** Whether the word is in a collection, and the way to put it in one. */
    saved: Boolean = false,
    save: (() -> Unit)? = null,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val texts = @Composable {
        Texts(theme, badge, kicker, title, titleSize, titleLines,
            Modifier.pressable(haptic = true, ripple = false) { open("card") }.padding(horizontal = 24.dp)
                .padding(top = 2.dp, bottom = 8.dp), extra)
    }
    val topRoom = feedTopRoom()
    LessonDirection {
        SubcomposeLayout(Modifier.fillMaxSize().background(theme.ground)) { constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            // A tablet on its side: the picture takes one half of the page, the words the other.
            val beside = width > height && width > 700.dp.roundToPx()
            val cut = if (beside) (width * BESIDE).roundToInt() else 0
            // On a wide page, the words keep to a column.
            val column = minOf(width - cut, 640.dp.roundToPx())
            val wide = Constraints(minWidth = column, maxWidth = column)
            val left = cut + (width - cut - column) / 2
            val foot = subcompose("foot") {
                Column {
                    CardButton(cta, ctaIcon, theme, Modifier.padding(horizontal = 24.dp)) { open("button") }
                    ScrollHint(hint, Modifier.padding(top = 10.dp))
                    // The tab bar sits below.
                    Spacer(Modifier.height(feedBottomRoom()))
                }
            }.first().measure(wide)
            // Where the texts must end, and the room they have under the shortest picture.
            val end = height - foot.height
            val room = (end - (if (beside) topRoom.roundToPx() else (height * SHORTEST).roundToInt())).coerceAtLeast(0)
            // As large as they fit; past the smallest size (a very large system font), they scroll.
            val words = textScales.firstNotNullOfOrNull { scale ->
                subcompose(scale) { Scaled(scale, texts) }.first().measure(wide).takeIf { it.height <= room }
            } ?: subcompose("scroll") {
                Scaled(textScales.last()) { Box(Modifier.verticalScroll(rememberScrollState())) { texts() } }
            }.first().measure(wide.copy(maxHeight = room))
            val picture = if (beside) height else minOf((height * TALLEST).roundToInt(), end - words.height).coerceAtLeast(0)
            val top = subcompose("cover") {
                Cover(cover, lesson, buttons = if (save == null) 2 else 3, beside) { Rail(liked, like, saved, save, shareText, onShare) }
            }.first().measure(Constraints.fixed(if (beside) cut else width, picture))
            layout(width, height) {
                top.placeRelative(0, 0)
                words.placeRelative(left, if (beside) end - room + (room - words.height) / 2 else picture)
                foot.placeRelative(left, end)
            }
        }
    }
}

/** The same texts, set smaller. */
@Composable
private fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scaled = if (scale == 1f) density else remember(density, scale) { Density(density.density, density.fontScale * scale) }
    CompositionLocalProvider(LocalDensity provides scaled, content = content)
}

/** The picture under the status bar, ending on a curve, with the round buttons on its lower corner. */
@Composable
private fun Cover(name: String, lesson: Lesson?, buttons: Int, beside: Boolean, rail: @Composable () -> Unit) {
    val density = LocalDensity.current
    val arc = remember(density) { GenericShape { size, _ -> addPath(arcBottom(size, with(density) { 30.dp.toPx() })) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On a short picture the buttons lie side by side, clear of the bar above.
        val flat = maxHeight < feedTopRoom() + 26.dp + 60.dp * buttons
        val veiled = standsOnDark(name)
        LessonCover(name, lesson, side = if (flat) 60.dp * buttons + 12.dp else 84.dp,
            modifier = Modifier.fillMaxSize().then(if (beside) Modifier.clipToBounds() else Modifier.clip(arc))
                // A veil under the status bar, so its white icons read on any photograph.
                .drawWithContent {
                    drawContent()
                    if (veiled) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.4f), 1f to Color.Transparent,
                        endY = 96.dp.toPx()))
                }
                .clearAndSetSemantics { })
        val corner = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = if (beside) feedBottomRoom() + 16.dp else 26.dp)
        if (flat) Row(corner, horizontalArrangement = Arrangement.spacedBy(12.dp)) { rail() }
        else Column(corner, verticalArrangement = Arrangement.spacedBy(12.dp)) { rail() }
    }
}

/** Like, save and share, on the trailing side as on a video feed. */
@Composable
private fun Rail(liked: Boolean, like: () -> Unit, saved: Boolean, save: (() -> Unit)?, shareText: String, onShare: () -> Unit) {
    val context = LocalContext.current
    val scale by animateFloatAsState(if (liked) 1.08f else 1f, spring(dampingRatio = 0.55f), label = "liked")
    Disc(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Like", if (liked) Palette.accentPink else Palette.ink,
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }, on = liked, onClick = like)
    if (save != null) {
        Disc(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Add to a collection",
            if (saved) Palette.brandBlue else Palette.ink, on = saved) { Haptics.tap(); save() }
    }
    Disc(Icons.Outlined.Share, "Share", Palette.ink) {
        Haptics.tap()
        onShare()
        context.shareText(shareText)
    }
}

@Composable
private fun Disc(icon: ImageVector, label: String, tint: Color, modifier: Modifier = Modifier, on: Boolean = false, onClick: () -> Unit) {
    val spoken = tr(label)
    Box(modifier.size(48.dp).softShadow(7.dp, CircleShape, 0.2f).clip(CircleShape).background(Color.White)
        .semantics { contentDescription = spoken; role = Role.Button; selected = on }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Texts(theme: AppTheme, badge: FeedBadge, kicker: String?, title: String, titleSize: Int, titleLines: Int,
                  modifier: Modifier, extra: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.heightIn(min = 28.dp).background(badge.ground, CircleShape).padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FitImage(badge.art, Modifier.size(20.dp))
            Text(badge.text.capitals(), style = sans(12, FontWeight.Bold).tracked(0.8), color = Palette.ink, maxLines = 1)
        }
        Column {
            if (!kicker.isNullOrEmpty()) Text(kicker, style = sans(15), color = theme.text.copy(alpha = 0.65f))
            FitText(title, slab(titleSize), theme.text, Modifier.fillMaxWidth().semantics { heading() }, maxLines = titleLines,
                textAlign = TextAlign.Start)
        }
        extra()
    }
}

/** The pill of the app, in the colours of the feed's theme, with a mark after its title. */
@Composable
private fun CardButton(title: String, icon: ImageVector, theme: AppTheme, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (theme.isPlain) Color.White else theme.ground
    val fill = if (theme.isPlain) Palette.brandBlue else theme.text
    val lip = if (theme.isPlain) Palette.blueDark else theme.text.copy(alpha = 0.5f)
    Row(modifier.fillMaxWidth().testTag("feed_open").background(lip, CircleShape).padding(bottom = 3.dp)
        .clip(CircleShape).background(fill).semantics { role = Role.Button }.pressable(haptic = true, onClick = onClick)
        .heightIn(min = 56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        FitText(title, sans(17, FontWeight.SemiBold), ink, Modifier.weight(1f, fill = false), minScale = 0.7f)
        Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp))
    }
}

/** The meaning of a word on its card, on a pale ground with an edge on the leading side. */
@Composable
internal fun FeedMeaning(text: String, theme: AppTheme) {
    Text(text, style = sans(19, FontWeight.Medium).copy(lineHeight = 26.sp), color = theme.text,
        modifier = Modifier.fillMaxWidth()
            .background(if (theme.isPlain) Palette.blueTint else theme.text.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
            .leadingBar(10.dp, if (theme.isPlain) Palette.brandBlue else theme.text)
            .padding(horizontal = 16.dp, vertical = 12.dp))
}
