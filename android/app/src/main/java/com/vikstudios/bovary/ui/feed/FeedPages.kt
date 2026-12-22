package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.components.FeedArt
import com.vikstudios.bovary.ui.components.FeedArtTile
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min
import kotlinx.coroutines.flow.first

/** The kit drawing of the world an expression was born in (`IdiomTheme.art` on iOS). */
val Idiom.art: String
    get() = when (theme) {
        "court" -> "obj_lorgnette"
        "war" -> "obj_trophy"
        "sea" -> "obj_letter"
        "farm" -> "obj_rose"
        "kitchen" -> "obj_flame"
        "trade" -> "obj_idea"
        "stage" -> "obj_bubble"
        "church" -> "obj_book"
        else -> "obj_quill"
    }

/**
 * An expression in the home feed: the question it raises, a guess at what it
 * means, then the way into its story. (`ExpressionPage` on iOS.)
 */
@Composable
fun ExpressionPage(item: Idiom, theme: AppTheme, open: () -> Unit) {
    val choices = remember(item.id) { ExpressionCatalog.choices(item) }
    var picked by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val ink = theme.text
    val read = item.id in ExpressionProgress.read

    FitColumn(Modifier.fillMaxSize().padding(horizontal = 26.dp)) {
        FeedSpacer(feedTopRoom())
        FeedArtTile(item.art, Modifier.padding(bottom = 12.dp), size = 92.dp,
            tint = if (Settings.theme.value == 0) FeedArt.tint(item.theme) else ink.copy(alpha = 0.12f))
        Row(Modifier.graphicsLayer { alpha = 0.6f }, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(trCapitals("Expression"), style = sans(12, FontWeight.Bold).tracked(2), color = ink)
            if (item.era.isNotEmpty()) {
                Text("·", style = sans(12, FontWeight.Bold), color = ink)
                Text(item.era.capitals(), style = sans(12, FontWeight.Bold).tracked(1), color = ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        // An expression is said, so it stands between the language's quotation marks.
        FitText(Quotes.ensure(item.expression), serif(31), ink, Modifier.padding(top = 14.dp).fillMaxWidth(), minScale = 0.6f, maxLines = 3)
        if (item.hook.isNotEmpty()) {
            Text(item.hook, style = serif(19, bold = false).copy(lineHeight = 25.sp).readingItalic(), color = ink.copy(alpha = 0.75f),
                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp))
        }

        Text(tr("What do you think it means?"), style = sans(15, FontWeight.SemiBold), color = ink.copy(alpha = 0.7f),
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            choices.first.forEachIndexed { index, option ->
                AnswerRow(
                    option, revealed = picked != null, isAnswer = index == choices.second, isPicked = index == picked,
                    ink = ink, idleFill = ink.copy(alpha = 0.06f), idleStroke = ink.copy(alpha = 0.22f),
                    style = sans(16, FontWeight.Medium), modifier = Modifier.testTag("expression_answer"),
                ) {
                    if (picked == null) {
                        val right = index == choices.second
                        if (right) Haptics.success() else Haptics.error()
                        picked = index
                        if (right) League.add(5)
                        Analytics.track("expression_guessed", mapOf("id" to item.id, "right" to right))
                    }
                }
            }
        }

        // Once the guess is made, the story button calls softly.
        val calls = picked != null && !reducedMotion
        val calling = rememberInfiniteTransition(label = "story")
        val bob by calling.animateFloat(1f, 1.05f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "bob")
        Row(
            Modifier.padding(top = 20.dp).heightIn(min = 52.dp)
                .graphicsLayer { val scale = if (calls) bob else 1f; scaleX = scale; scaleY = scale }
                .clip(CircleShape).background(ink)
                .pressable { Haptics.tap(); open() }
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(if (read) Icons.Filled.Check else Icons.AutoMirrored.Filled.MenuBook, null, tint = theme.ground,
                modifier = Modifier.size(18.dp))
            Text(tr(if (read) "Already read" else "Read the story"), style = sans(17, FontWeight.SemiBold),
                color = theme.ground, maxLines = 1)
        }

        FeedSpacer(16.dp)
        MoreBelow(ink)
        Spacer(Modifier.height(feedBottomRoom()))
    }
}
