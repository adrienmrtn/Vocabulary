package com.vikstudios.bovary.billing

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Days
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.delay

/** The day (Days.ordinal) the member last closed the card. */
private const val CLOSED_DAY_KEY = "trialBannerClosedDay"

/**
 * The end of the free trial, said in the app (it is not a notification): a
 * card under the top bar of the home page, the day before the trial ends and
 * on its last day, with the way to Google Play's subscription settings.
 * Closed, it stays away until the next day. As TrialEndingBanner on iOS.
 */
@Composable
fun TrialEndingBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var closedDay by remember { mutableLongStateOf(Prefs.long(CLOSED_DAY_KEY, 0)) }
    // Read again each minute, so "tomorrow" turns into "today" while the app is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val notice = TrialNotice.at(Subscriptions.trialEndsAt, now)
    val shown = notice != null && closedDay != Days.todayOrdinal()
    LaunchedEffect(shown) {
        if (shown) Analytics.track("trial_banner_viewed", mapOf("when" to notice?.name?.lowercase()))
    }
    AnimatedVisibility(shown, modifier, enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut()) {
        val today = notice == TrialNotice.TODAY
        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier.fillMaxWidth().softShadow(14.dp, shape, 0.12f).clip(shape).background(Color.White).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Palette.brandBlue), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.HourglassBottom, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr(if (today) "Your free trial ends today" else "Your free trial ends tomorrow"),
                    style = sans(15, FontWeight.SemiBold), color = Palette.ink)
                Text(tr(if (today) "Your Bovary subscription starts today. You can cancel anytime in your Google Play settings."
                    else "Your Bovary subscription starts tomorrow. You can cancel anytime in your Google Play settings."),
                    style = sans(13), color = Palette.muted)
                // 48 dp to touch around a smaller pill.
                Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
                        .pressable {
                            Haptics.tap()
                            Analytics.track("trial_banner_manage")
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse(Subscriptions.manageUrl(context.packageName))))
                            }
                        }, contentAlignment = Alignment.CenterStart) {
                    Text(tr("Manage"), style = sans(13, FontWeight.SemiBold), color = Palette.brandBlue,
                        modifier = Modifier.clip(CircleShape).background(Palette.blueTint)
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            val close = tr("Close")
            Box(Modifier.offset(x = 8.dp, y = (-8).dp).size(48.dp).clip(CircleShape).semantics { contentDescription = close }.pressable {
                Haptics.tap()
                Analytics.track("trial_banner_closed")
                closedDay = Days.todayOrdinal()
                Prefs.putLong(CLOSED_DAY_KEY, closedDay)
            }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, null, tint = Palette.muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}
