package com.vikstudios.bovary.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

// The two pages around the gift (TrialFlow.swift): everything is ready, and
// the notification promised before the trial ends.

private val praises = listOf("Where did you learn that word?", "You know so many things!", "Tell us another story!")

/**
 * "Everything is ready, Léa! Soon you'll impress your friends and family with
 * everything you know." Around Bovary, what they will say then.
 */
@Composable
internal fun TrialReadyPage(next: () -> Unit) {
    val name = remember { UserStore.state.displayName.trim() }
    val small = LocalConfiguration.current.screenHeightDp < 700
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (shown == 0) Haptics.success()
        delay(500)
        while (shown < praises.size) {
            shown++
            Haptics.tap()
            delay(600)
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side).padding(bottom = OnboardingLayout.gap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (small) 14.dp else 22.dp)) {
            Column(Modifier.fillMaxWidth().padding(top = if (small) 14.dp else 34.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                praises.forEachIndexed { index, text -> Praise(text, index < shown, start = index % 2 == 0) }
            }
            Box(Modifier.rise(0.05), contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (small) 176.dp else 236.dp).background(Palette.blueTint, CircleShape))
                Mascot(if (small) 150.dp else 200.dp, "cheer")
            }
            Text(if (name.isEmpty()) tr("Everything is ready!") else tr("Everything is ready, %@!", name),
                style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.rise(0.15).semantics { heading() })
            Text(tr("Soon you'll impress your friends and family with everything you know."),
                style = sans(18).copy(lineHeight = 25.sp), color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.rise(0.25))
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

/** What someone says to the member, on their side of the page. */
@Composable
private fun Praise(text: String, on: Boolean, start: Boolean) {
    val level by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = 195f), label = "praise")
    val left = start == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = if (start) 20.dp else 5.dp,
        bottomStart = if (start) 5.dp else 20.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd) {
        Text(tr(text), style = sans(17, FontWeight.SemiBold).copy(lineHeight = 23.sp),
            color = if (start) Palette.ink else Color.White,
            modifier = Modifier.graphicsLayer {
                scaleX = 0.6f + 0.4f * level
                scaleY = 0.6f + 0.4f * level
                alpha = level.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(if (left) 0f else 1f, 1f)
            }.background(if (start) Color.White else Palette.brandBlue, shape)
                .border(1.dp, if (start) Palette.line else Color.Transparent, shape)
                .padding(horizontal = 18.dp, vertical = 12.dp))
    }
}

/**
 * "We'll send you a notification 1 day before your free trial ends. No bad
 * surprises." The button asks Android 13 and later for the permission, for
 * this one notification only: the daily words stay off until they are turned
 * on in the profile. Refused, the home page still says it.
 */
@Composable
internal fun TrialReminderPage(next: () -> Unit) {
    val context = LocalContext.current
    val canAsk = remember { Notifications.canAsk(context) }
    val refused = remember { !Notifications.allowed(context) && !canAsk }
    var dropped by rememberSaveable { mutableStateOf(false) }
    val ring = remember { Animatable(0f) }
    val level by animateFloatAsState(if (dropped) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 130f), label = "card")
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notifications.wantWords(false)
        Notifications.markAsked()
        Analytics.track("trial_reminder_permission", mapOf("granted" to granted))
        next()
    }
    LaunchedEffect(Unit) {
        if (dropped) return@LaunchedEffect
        delay(450)
        dropped = true
        Haptics.tap()
        repeat(4) {
            ring.animateTo(11f, tween(90))
            ring.animateTo(-8f, tween(90))
        }
        ring.animateTo(0f, tween(120))
    }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side).padding(top = 40.dp, bottom = OnboardingLayout.gap),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
            Box(Modifier.size(148.dp).background(Palette.blueTint, CircleShape).clearAndSetSemantics {},
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Notifications, null, tint = Palette.brandBlue, modifier = Modifier.size(88.dp).graphicsLayer {
                    rotationZ = ring.value
                    transformOrigin = TransformOrigin(0.5f, 0.1f)
                })
                Box(Modifier.offset(36.dp, (-34).dp).graphicsLayer {
                    scaleX = 0.4f + 0.6f * level
                    scaleY = 0.4f + 0.6f * level
                }.size(46.dp).background(Color.White, CircleShape).padding(3.dp).background(Palette.coral, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("1", style = sans(22, FontWeight.Bold), color = Color.White)
                }
            }
            NotificationSample(Modifier.graphicsLayer {
                translationY = -46.dp.toPx() * (1 - level)
                scaleX = 0.86f + 0.14f * level
                scaleY = 0.86f + 0.14f * level
                alpha = level.coerceIn(0f, 1f)
            })
            Column(Modifier.rise(0.2), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr(if (refused) "We'll remind you in the app 1 day before your free trial ends."
                    else "We'll send you a notification 1 day before your free trial ends."),
                    style = slab(28).copy(lineHeight = 35.sp), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Text(tr("No bad surprises."), style = sans(18), color = Palette.muted, textAlign = TextAlign.Center)
            }
        }
        OnboardingFooter("Continue") {
            if (canAsk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                next()
            }
        }
    }
}

/** The notification as the member will get it. */
@Composable
private fun NotificationSample(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Row(modifier.fillMaxWidth().background(Color.White, shape).border(1.5.dp, Palette.line, shape).padding(14.dp)
        .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FitImage("icon_default", Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Your free trial ends tomorrow"), style = sans(16, FontWeight.Bold), color = Palette.ink,
                    modifier = Modifier.weight(1f))
                Text(tr("now"), style = sans(13), color = Palette.muted)
            }
            Text(tr("Your words are waiting for you."), style = sans(15), color = Palette.ink.copy(alpha = 0.75f))
        }
    }
}
