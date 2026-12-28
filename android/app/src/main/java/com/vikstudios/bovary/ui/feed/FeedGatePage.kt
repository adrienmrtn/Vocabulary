package com.vikstudios.bovary.ui.feed

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.DailyLimit
import com.vikstudios.bovary.data.FreeAllowance
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

/** The page after the fifteenth of the day for a free member: the feed stops here until Premium, or until midnight. */
@Composable
internal fun FeedGatePage(theme: AppTheme) {
    FitColumn(Modifier.fillMaxSize().wideMargins().padding(horizontal = 28.dp)) {
        FeedSpacer(feedTopRoom())
        Image(painterResource(EmmaPose.THINK.image), contentDescription = null, modifier = Modifier.height(190.dp))
        Text(tr(DailyLimit.FEED.pitch), style = serif(32).copy(lineHeight = 39.sp), color = theme.text,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 22.dp).semantics { heading() })
        Text(tr("You have read today's %@ free cards.", FreeAllowance.PAGES_PER_DAY.localized()), style = sans(17),
            color = theme.text.copy(alpha = 0.7f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        GatePill(theme, Modifier.padding(top = 28.dp)) {
            Analytics.track("gate_unlock_tapped", mapOf("gate" to "feed"))
            Nav.present(Sheet.Offer(source = DailyLimit.FEED.source, limit = DailyLimit.FEED))
        }
        MidnightCountdown("New cards in %@", theme.text.copy(alpha = 0.6f), Modifier.padding(top = 16.dp))
        FeedSpacer(20.dp)
        Spacer(Modifier.height(feedBottomRoom()))
    }
}

/** A line counting down to midnight. `format` is a key of the strings files with one %@ for the time left. */
@Composable
internal fun MidnightCountdown(format: String, color: Color, modifier: Modifier) {
    val left by produceState(FreeAllowance.untilMidnight()) {
        while (true) {
            delay(10_000)
            value = FreeAllowance.untilMidnight()
        }
    }
    Text(tr(format, left), style = sans(15, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"), color = color,
        textAlign = TextAlign.Center, modifier = modifier)
}

/** The way to the offer, in the colours of the feed's theme. */
@Composable
private fun GatePill(theme: AppTheme, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (theme.isPlain) Color.White else theme.ground
    Row(modifier.heightIn(min = 56.dp).softShadow(8.dp, CircleShape, 0.25f).clip(CircleShape)
        .background(if (theme.isPlain) Palette.brandBlue else theme.text).semantics { role = Role.Button }
        .pressable(haptic = true, onClick = onClick).padding(horizontal = 30.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.WorkspacePremium, null, tint = ink, modifier = Modifier.size(20.dp))
        Text(tr("Unlock Bovary"), style = sans(18, FontWeight.SemiBold), color = ink, maxLines = 2, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false))
    }
}
