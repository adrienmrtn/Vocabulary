package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.lessons.standsOnDark
import com.vikstudios.bovary.ui.onboarding.clock
import com.vikstudios.bovary.ui.sans
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay

/** What runs under the bars of the feed. */
object FeedBars {
    /** The page on screen; null when it has no picture (the gate, an empty feed). */
    internal var page by mutableStateOf<FeedItem?>(null)

    /** The status bar's icons turn white over a photograph, and over a dark theme where there is no picture. */
    val darkOnTop: Boolean
        get() = page?.let { standsOnDark(it.cover) } ?: (AppTheme.at(Settings.theme.value).ground.luminance() < 0.5f)
}

/** The white ground of the bar's buttons, with its soft shadow: it reads on a picture as on a plain ground. */
private fun Modifier.barGround(): Modifier = softShadow(7.dp, CircleShape, 0.16f).clip(CircleShape).background(Color.White)

/**
 * The same bar over every page: the feed's options on the leading side, where
 * the member is in the middle, the crown on the trailing side.
 */
@Composable
internal fun TopBar(filterId: String, position: Int, total: Int) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val label = tr("Feed options")
        Box(Modifier.size(48.dp).semantics { contentDescription = label }) {
            Box(Modifier.fillMaxSize().barGround().pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Tune, null, tint = Palette.ink, modifier = Modifier.size(21.dp))
            }
            // A dot says the feed is filtered.
            if (filterId != FeedFilter.everything.id) {
                Box(Modifier.align(Alignment.TopEnd).size(11.dp).clip(CircleShape).background(Palette.accentPink)
                    .border(2.dp, Color.White, CircleShape))
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (total > 0) Progress(position, total)
        }
        if (!Subscriptions.isPremium) Crown() else Spacer(Modifier.size(48.dp))
    }
}

/**
 * Where the member is in today's words: "3/20" and a bar. Opens the feed's
 * options. The count is never cut or wrapped: the bar beside it gives way instead.
 */
@Composable
private fun Progress(position: Int, total: Int) {
    val shown = minOf(position + 1, total)
    val fraction by animateFloatAsState(shown.toFloat() / maxOf(total, 1), tween(250), label = "progress")
    val label = tr("Feed options")
    Row(
        Modifier.heightIn(min = 48.dp).semantics { contentDescription = label; stateDescription = "$shown / $total" }
            .barGround().pressable { Haptics.tap(); Nav.present(Sheet.FeedOptions) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.BookmarkBorder, null, tint = Palette.ink, modifier = Modifier.size(16.dp))
        Text("$shown/$total", style = sans(14, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Palette.ink,
            maxLines = 1, softWrap = false)
        Box(Modifier.weight(1f, fill = false).widthIn(min = 36.dp, max = 70.dp).fillMaxWidth().height(5.dp)
            .clip(CircleShape).background(Palette.line)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(Palette.teal))
        }
    }
}

/** The crown opens the offer. While the lower price has time left, it counts that time down, second by second. */
@Composable
private fun Crown() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val counting = Subscriptions.hasDiscount && DiscountWindow.remaining(now) > 0
    LaunchedEffect(counting) {
        while (counting) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val label = tr("Premium")
    val spoken = Modifier.semantics { contentDescription = label }
    fun open() {
        Haptics.tap()
        Analytics.track("premium_crown_tapped", mapOf("counting" to counting))
        Nav.present(Sheet.Offer(discountFirst = true, source = "home_crown"))
    }
    if (counting) {
        val left = DiscountWindow.remaining(now)
        Row(
            Modifier.height(48.dp).then(spoken).clip(CircleShape).background(Palette.violet).pressable(onClick = { open() }).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(if (left > 0) DiscountWindow.clock(left) else tr("Premium"),
                style = sans(13, FontWeight.Bold).copy(fontFeatureSettings = "tnum"), color = Color.White, maxLines = 1)
        }
    } else {
        Box(Modifier.size(48.dp).then(spoken).barGround().pressable(onClick = { open() }), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.WorkspacePremium, null, tint = Palette.violet, modifier = Modifier.size(22.dp))
        }
    }
}
