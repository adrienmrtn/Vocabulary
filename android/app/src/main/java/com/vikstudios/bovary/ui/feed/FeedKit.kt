package com.vikstudios.bovary.ui.feed

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.TabBarLayout
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.sans
import kotlin.math.min

/** The space a feed page keeps free at the bottom, so its last row sits above the floating tab bar. */
@Composable
fun feedBottomRoom(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + TabBarLayout.space

/** The space a feed page keeps free at the top, under the feed's own bar. */
@Composable
fun feedTopRoom(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp

/** Flexible space in a page, never less than `min`. */
@Composable
fun ColumnScope.FeedSpacer(min: Dp) {
    Spacer(Modifier.height(min))
    Spacer(Modifier.weight(1f))
}

/**
 * The column of a page: as tall as the room it is given, and scrolling only
 * when it holds more, as with a large text on a small screen.
 */
@Composable
fun FitColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    BoxWithConstraints(modifier) {
        val room = maxHeight
        Column(Modifier.fillMaxWidth().verticalScroll(scroll, enabled = scroll.maxValue in 1 until Int.MAX_VALUE)
            .heightIn(min = room), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** The small arrow at the foot of a question page: there is more below. */
@Composable
fun MoreBelow(color: Color, modifier: Modifier = Modifier) {
    Icon(Icons.Filled.KeyboardArrowDown, null, tint = color.copy(alpha = 0.45f), modifier = modifier.size(34.dp))
}

/**
 * The sign that more waits below: a chevron that bobs, and while the member
 * is new to the feed, a line that says so. Always the same height, so the
 * page does not move when the line goes.
 */
@Composable
fun ScrollHint(told: Boolean, modifier: Modifier = Modifier) {
    val line = tr("Swipe up for more words")
    val still = reducedMotion
    val bobbing = rememberInfiniteTransition(label = "hint")
    val bob by bobbing.animateFloat(-3f, 3f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "bob")
    Box(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = line }, contentAlignment = Alignment.Center) {
        Row(Modifier.heightIn(min = 30.dp).background(Palette.blueTint, CircleShape)
            .border(1.dp, Palette.brandBlue.copy(alpha = 0.18f), CircleShape).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (told) FitText(line, sans(13, FontWeight.SemiBold), Palette.brandBlue, Modifier.weight(1f, fill = false), minScale = 0.8f)
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = Palette.brandBlue,
                modifier = Modifier.size(20.dp).graphicsLayer { translationY = if (still) 0f else bob.dp.toPx() })
        }
    }
}

/** The line that ends what is shared from the app, with the way to it. */
val invitation: String get() = "${tr("Learn a new word every day with Bovary")} ${Links.SHARE}"

/** Opens the system's share sheet on a text. */
fun Context.shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(intent, null))
}

/**
 * One answer of a question. Before the choice: a quiet row with a thin edge.
 * After it: the right answer turns lagoon, a wrong choice coral, the others fade.
 */
@Composable
fun AnswerRow(
    text: String,
    revealed: Boolean,
    isAnswer: Boolean,
    isPicked: Boolean,
    /** The colour of the text before the choice; the others fade to half of it. */
    ink: Color,
    idleFill: Color,
    idleStroke: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    minHeight: Dp = 54.dp,
    horizontal: Dp = 18.dp,
    vertical: Dp = 12.dp,
    maxLines: Int = 3,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val fill = when {
        !revealed -> idleFill
        isAnswer -> Palette.lagoon
        isPicked -> Palette.coral
        else -> idleFill
    }
    val color = when {
        !revealed -> ink
        isAnswer || isPicked -> Color.White
        else -> ink.copy(alpha = 0.5f)
    }
    val scale by animateFloatAsState(if (revealed && isPicked && isAnswer) 1.03f else 1f,
        spring(dampingRatio = 0.6f), label = "answer")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fill, shape)
            .border(1.5.dp, if (revealed) Color.Transparent else idleStroke, shape)
            .pressable(enabled = !revealed, onClick = onClick)
            .padding(horizontal = horizontal, vertical = vertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (maxLines == 1) {
            FitText(text, style, color, Modifier.weight(1f), minScale = 0.8f, textAlign = TextAlign.Start)
        } else {
            Text(text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
        }
        if (revealed && isAnswer) {
            Icon(Icons.Filled.CheckCircle, null, tint = color, modifier = Modifier.size(22.dp))
        } else if (revealed && isPicked) {
            Icon(Icons.Filled.Cancel, null, tint = color, modifier = Modifier.size(22.dp))
        }
    }
}
