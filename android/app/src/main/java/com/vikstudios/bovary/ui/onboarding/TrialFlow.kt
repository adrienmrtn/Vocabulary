package com.vikstudios.bovary.ui.onboarding

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.ChunkyButton
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.OfferAlert
import com.vikstudios.bovary.billing.OfferBusy
import com.vikstudios.bovary.billing.OfferCloseButton
import com.vikstudios.bovary.billing.OfferFooter
import com.vikstudios.bovary.billing.OfferHeadline
import com.vikstudios.bovary.billing.OfferLink
import com.vikstudios.bovary.billing.OfferView
import com.vikstudios.bovary.billing.PlanQuote
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.billing.WelcomeDiscount
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.random.Random

// The end of the onboarding, after the manifesto (TrialFlow.swift): a surprise
// to open (the free trial), the promise of a reminder the day before it ends,
// how the trial goes day by day, then the offer itself. Closing the offer, or
// dismissing Google Play's purchase sheet, shows the lower price once.

/** The four pages, with the name the analytics give each. */
private enum class TrialStage(val event: String) {
    Gift("trial_gift"),
    Reminder("trial_reminder"),
    Timeline("trial_timeline"),
    Paywall("trial_paywall");

    companion object {
        /** "gift", "reminder", "timeline" or "paywall" (also as "trial_gift", "trialgift"…); the gift otherwise. */
        fun of(name: String): TrialStage = when (name.lowercase().removePrefix("trial").removePrefix("_")) {
            "reminder" -> Reminder
            "timeline" -> Timeline
            "paywall", "exit" -> Paywall
            else -> Gift
        }
    }
}

/** `.spring(response:dampingFraction:)` on iOS: the stiffness that gives the same period. */
private fun <T> trialSpring(response: Float, damping: Float) =
    spring<T>(dampingRatio = damping, stiffness = ((2 * PI / response) * (2 * PI / response)).toFloat())

/** SwiftUI's `.easeOut`. */
private val TrialEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

private val TrialSoftInk = Color(0xFF4A5257)

/**
 * Runs the four pages, from [start] ("gift", "reminder", "timeline" or
 * "paywall"). A member who can no longer have the free trial goes straight to
 * the plain offer: nothing here promises what Google Play will not give.
 */
@Composable
internal fun TrialFlow(onFinish: () -> Unit, start: String = "gift") {
    val first = remember(start) { TrialStage.of(start) }
    var stage by rememberSaveable { mutableStateOf(first) }
    var forward by remember { mutableStateOf(true) }
    // The yearly plan of the current offering.
    val main = PlanQuote.main
    // Days of free trial on offer. While the plans load, the trial is taken to
    // be the usual three days; once they are known, the plan decides.
    val days: Int? = if (main != null) main.trialDays else 3

    LaunchedEffect(Unit) { Subscriptions.refresh() }
    LaunchedEffect(Unit) { Analytics.track("onboarding_trial_step", mapOf("step" to first.event)) }

    fun go(next: TrialStage, ahead: Boolean = true) {
        Haptics.page()
        forward = ahead
        stage = next
        Analytics.track("onboarding_trial_step", mapOf("step" to next.event))
    }

    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().background(Palette.cream).systemBarsPadding()) {
        if (days != null) {
            // The system back steps back through the pages; on the gift the
            // onboarding decides, on the offer its close button does.
            BackHandler(enabled = stage == TrialStage.Reminder || stage == TrialStage.Timeline) {
                go(if (stage == TrialStage.Timeline) TrialStage.Reminder else TrialStage.Gift, ahead = false)
            }
            AnimatedContent(stage, transitionSpec = {
                val into = with(density) { 48.dp.roundToPx() } * (if (forward) 1 else -1)
                val away = with(density) { 32.dp.roundToPx() } * (if (forward) -1 else 1)
                (fadeIn(tween(380, delayMillis = 100)) + slideInHorizontally(trialSpring(0.42f, 0.9f)) { into })
                    .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { away })
            }, label = "trial") { shown ->
                when (shown) {
                    TrialStage.Gift -> TrialGiftPage(days) { go(TrialStage.Reminder) }
                    TrialStage.Reminder -> TrialReminderPage { go(TrialStage.Timeline) }
                    TrialStage.Timeline -> TrialTimelinePage(days, main) { go(TrialStage.Paywall) }
                    TrialStage.Paywall -> TrialPaywall(main, onFinish)
                }
            }
        } else {
            // No trial to give: the plain offer, with what the subscription opens.
            OfferView(onContinue = onFinish, source = "onboarding")
        }
    }
}

// Shared pieces

/** Bovary as drawn since 1.0.2: "cheer", "zen", "gift", "explore" or "peek". She pops in, then floats gently. */
@Composable
private fun TrialMascot(size: Dp, pose: String, modifier: Modifier = Modifier) {
    val picture = when (pose) {
        "zen" -> R.drawable.mascot_zen
        "gift" -> R.drawable.mascot_gift
        "explore" -> R.drawable.mascot_explore
        "peek" -> R.drawable.mascot_peek
        else -> R.drawable.mascot_cheer
    }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, trialSpring(0.5f, 0.6f)) }
    val float = rememberInfiniteTransition(label = "float")
    val lift by float.animateFloat(-1f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "lift")
    Image(painterResource(picture), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier.size(size * 1.25f).graphicsLayer {
            val scale = 0.6f + 0.4f * appear.value
            scaleX = scale
            scaleY = scale
            alpha = appear.value.coerceIn(0f, 1f)
            rotationZ = 2f * lift
            translationY = -3.dp.toPx() * lift
        })
}

/** A handwritten line, in Caveat Brush (`HandText` on iOS). [text] is already translated. */
@Composable
private fun TrialHand(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Palette.brandBlue,
                      align: TextAlign = TextAlign.Start) {
    Text(text, style = hand(size), color = color, textAlign = align, modifier = modifier)
}

// 1 · The surprise

private class TrialPiece(val x: Float, val y: Float, val w: Dp, val h: Dp, val angle: Float, val color: Color)

/** Confetti that falls once, behind the ticket. */
@Composable
private fun TrialConfetti(modifier: Modifier = Modifier) {
    val pieces = remember {
        val colors = listOf(Palette.brandBlue, Palette.accentPink, Palette.violet, Color(0xFFF5B700), Color(0xFF7FD3C8))
        List(46) {
            TrialPiece(Random.nextFloat(), Random.nextFloat() * 0.75f, listOf(8, 10, 14).random().dp,
                listOf(14, 18, 8).random().dp, Random.nextFloat() * 90f, colors.random())
        }
    }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1.95f, tween(1950, easing = LinearEasing)) }
    Canvas(modifier.clearAndSetSemantics {}) {
        val t = time.value
        val above = 30.dp.toPx()
        pieces.forEachIndexed { index, piece ->
            // Each piece falls for 1.4 s, a little after the one before it.
            val progress = TrialEaseOut.transform(((t - (index % 12) * 0.05f) / 1.4f).coerceIn(0f, 1f))
            val x = piece.x * size.width
            val y = -above + (piece.y * size.height + above) * progress
            val w = piece.w.toPx()
            val h = piece.h.toPx()
            rotate(piece.angle + 120f * progress, pivot = Offset(x, y)) {
                drawRoundRect(piece.color.copy(alpha = 0.85f), topLeft = Offset(x - w / 2, y - h / 2), size = Size(w, h),
                    cornerRadius = CornerRadius(3.dp.toPx()))
            }
        }
    }
}

/** A ticket's outline: a rounded rectangle with a round notch on each side. */
private val TrialNotchedTicket = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { 14.dp.toPx() }
        val corner = with(density) { 26.dp.toPx() }
        val card = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner))) }
        val notches = Path().apply {
            addOval(Rect(Offset(0f, size.height / 2), radius))
            addOval(Rect(Offset(size.width, size.height / 2), radius))
        }
        return Outline.Generic(Path().apply { op(card, notches, PathOperation.Difference) })
    }
}

/** The free trial as a violet ticket, with Bovary jumping out of it and confetti all around. */
@Composable
private fun TrialGiftPage(days: Int, next: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    val level by animateFloatAsState(if (shown) 1f else 0f, trialSpring(0.6f, 0.62f), label = "ticket")
    LaunchedEffect(Unit) {
        Analytics.track("trial_gift_opened")
        launch {
            delay(250)
            shown = true
        }
        delay(350)
        Haptics.page()
        delay(450)
        Haptics.success()
    }
    Box(Modifier.fillMaxSize()) {
        TrialConfetti(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(horizontal = OnboardingLayout.side).padding(bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            TrialHand(tr("I have a surprise for you."), 30, Modifier.fillMaxWidth().padding(top = 20.dp).rise(0.05),
                align = TextAlign.Center)
            Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
            TrialTicket(days, Modifier.graphicsLayer {
                val scale = 0.6f + 0.4f * level
                scaleX = scale
                scaleY = scale
                alpha = level.coerceIn(0f, 1f)
                rotationZ = -8f * (1f - level)
            })
            Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
            PrimaryButton("Continue", haptic = false, onClick = next)
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                Text(tr("No commitment. Cancel anytime."), style = sans(14), color = Palette.muted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun TrialTicket(days: Int, modifier: Modifier = Modifier) {
    val items: List<Pair<ImageVector, String>> = listOf(
        Icons.AutoMirrored.Filled.MenuBook to "Every word",
        Icons.Filled.GridView to "Every topic",
        Icons.Filled.School to "Every game",
    )
    val violet = Palette.violet
    Box(modifier.padding(top = 70.dp).fillMaxWidth().semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(15.dp, TrialNotchedTicket, ambientColor = violet.copy(alpha = 0.35f), spotColor = violet.copy(alpha = 0.35f))
                .background(violet, TrialNotchedTicket)
                .padding(start = 24.dp, end = 24.dp, top = 70.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("BOVARY PREMIUM"), style = sans(12, FontWeight.Bold).copy(letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.85f))
            BasicText(tr("%@ days free", "$days"), style = hand(62).copy(color = Color.White, textAlign = TextAlign.Center),
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 31.sp, maxFontSize = 62.sp),
                modifier = Modifier.fillMaxWidth())
            Text(tr("Before you start, all of Bovary is on us."), style = sans(16), color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            Canvas(Modifier.fillMaxWidth().padding(vertical = 18.dp).height(2.dp)) {
                drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
            }
            Row(Modifier.fillMaxWidth()) {
                items.forEach { (icon, title) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        BasicText(tr(title), style = sans(14, FontWeight.Bold).copy(color = Color.White, textAlign = TextAlign.Center),
                            maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp))
                    }
                }
            }
        }
        TrialMascot(112.dp, "cheer", Modifier.offset(y = (-76).dp))
    }
}

// 2 · A reminder the day before the trial ends

/**
 * The notification, as it would show the day before the trial ends: Bovary on
 * a teal tile, the app's name and "now", then the message.
 */
@Composable
private fun TrialNotificationPreview(large: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val tile = RoundedCornerShape(if (large) 10.dp else 7.dp)
    Row(modifier.fillMaxWidth().softShadow(12.dp, shape, 0.12f).background(Color.White, shape)
        .padding(if (large) 14.dp else 10.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(painterResource(R.drawable.mascot_zen), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(if (large) 40.dp else 30.dp).clip(tile).background(Palette.brandBlue).padding(3.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bovary", style = sans(13, FontWeight.Bold), color = Palette.ink, modifier = Modifier.weight(1f))
                Text(tr("now"), style = sans(13), color = Palette.muted, modifier = Modifier.padding(start = 8.dp))
            }
            Text(tr("Your free trial ends tomorrow"), style = sans(if (large) 15 else 13, FontWeight.Bold), color = Palette.ink)
            Text(tr("Your words are waiting for you."), style = sans(if (large) 14 else 12), color = TrialSoftInk)
        }
    }
}

/**
 * A pink bell that rings, with a teal "1" on it, then the promise, the
 * notification itself and Bovary, calm: no bad surprises. "Continue" asks for
 * the right to notify, if Android has not asked yet.
 */
@Composable
private fun TrialReminderPage(next: () -> Unit) {
    val context = LocalContext.current
    // 0: nothing, 1: the bell, 2: the title, 3: the notification, 4: the button.
    var stage by remember { mutableIntStateOf(0) }
    var asking by remember { mutableStateOf(false) }
    val ring = remember { Animatable(0f) }
    val bell by animateFloatAsState(if (stage >= 1) 1f else 0f, trialSpring(0.55f, 0.7f), label = "bell")
    val title by animateFloatAsState(if (stage >= 2) 1f else 0f, trialSpring(0.55f, 0.75f), label = "title")
    val note by animateFloatAsState(if (stage >= 3) 1f else 0f, trialSpring(0.55f, 0.75f), label = "note")
    val button by animateFloatAsState(if (stage >= 4) 1f else 0f, trialSpring(0.5f, 0.85f), label = "button")
    LaunchedEffect(Unit) {
        delay(300)
        stage = 1
        delay(500)
        Haptics.tap()
        // Seven swings of the bell, ending tilted the other way.
        launch { repeat(7) { swing -> ring.animateTo(if (swing % 2 == 0) 1f else 0f, tween(160)) } }
        delay(1_000)
        stage = 2
        Haptics.page()
        delay(800)
        stage = 3
        Haptics.page()
        delay(800)
        stage = 4
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notifications.markAsked()
        Analytics.track("notification_permission", mapOf(
            "granted" to granted,
            "asked" to true,
            "source" to "trial_reminder",
            "per_day" to Settings.remindersPerDay.value,
            "start" to Settings.reminderStart.value,
            "end" to Settings.reminderEnd.value,
        ))
        Notifications.scheduleWords(context)
        next()
    }
    /** A refusal changes nothing: the home page says when the trial ends too. */
    fun allow() {
        asking = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && Notifications.canAsk(context)) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            next()
        }
    }
    Column(Modifier.fillMaxSize().padding(top = 12.dp, bottom = OnboardingLayout.bottom)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 22.dp).size(220.dp).clearAndSetSemantics {}.graphicsLayer {
                val scale = 0.7f + 0.3f * bell
                scaleX = scale
                scaleY = scale
                alpha = bell.coerceIn(0f, 1f)
            }, contentAlignment = Alignment.Center) {
                Box(Modifier.matchParentSize().clip(CircleShape).background(Color(0xFFFFE6F2)))
                Icon(Icons.Filled.Notifications, null, tint = Palette.accentPink, modifier = Modifier.size(124.dp).graphicsLayer {
                    rotationZ = -12f + (-6f + 20f * ring.value)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                })
                Box(Modifier.offset(62.dp, (-62).dp).size(46.dp).graphicsLayer {
                    val scale = 0.2f + 0.8f * title
                    scaleX = scale
                    scaleY = scale
                    alpha = title.coerceIn(0f, 1f)
                }.clip(CircleShape).background(Palette.brandBlue).border(4.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("1", style = slab(22, FontWeight.ExtraBold), color = Color.White)
                }
            }
            Text(tr("We'll remind you 1 day before your free trial ends"), style = slab(27), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 28.dp).graphicsLayer {
                    alpha = title.coerceIn(0f, 1f)
                    translationY = 12.dp.toPx() * (1f - title)
                })
            TrialNotificationPreview(large = true, Modifier.padding(top = 22.dp).graphicsLayer {
                alpha = note.coerceIn(0f, 1f)
                translationY = -18.dp.toPx() * (1f - note)
            })
            Row(Modifier.padding(top = 18.dp).graphicsLayer { alpha = note.coerceIn(0f, 1f) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TrialMascot(40.dp, "zen")
                TrialHand(tr("No bad surprises."), 30)
            }
        }
        // The button comes once the animation is over.
        PrimaryButton("Continue", Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 8.dp)
            .graphicsLayer { alpha = button.coerceIn(0f, 1f) }, enabled = stage >= 4 && !asking, haptic = false,
            onClick = ::allow)
    }
}

// 3 · How the trial works

/**
 * Three steps on a line: today everything unlocks, the reminder comes the day
 * before the end, then the subscription starts. They appear one by one, all in
 * place within a second and a half.
 */
@Composable
private fun TrialTimelinePage(days: Int, main: PlanQuote?, next: () -> Unit) {
    var revealed by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    val button by animateFloatAsState(if (done) 1f else 0f, trialSpring(0.4f, 0.85f), label = "button")
    LaunchedEffect(Unit) {
        // At 0.25 s, 0.65 s and 1.05 s.
        launch {
            for (step in 1..3) {
                delay(if (step == 1) 250 else 400)
                revealed = step
                Haptics.page()
            }
        }
        delay(1_400)
        done = true
    }
    Column(Modifier.fillMaxSize().padding(horizontal = OnboardingLayout.side + 4.dp)
        .padding(top = 12.dp, bottom = OnboardingLayout.bottom)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(tr("How your free trial works"), style = slab(27), color = Palette.ink,
                modifier = Modifier.padding(top = 22.dp).rise(0.05))
            TrialHand(tr("%@ today", main?.zero ?: "0"), 34, Modifier.padding(top = 6.dp).rise(0.15), color = Palette.accentPink)
            Column(Modifier.padding(top = 26.dp)) {
                TrialStep(1, revealed, Icons.Filled.LockOpen, Palette.brandBlue, Color.White, Palette.brandBlue,
                    tr("Today"), tr("All of Bovary unlocks: every topic, every game."))
                TrialStep(2, revealed, Icons.Filled.Notifications, Palette.blueTint, Palette.deepTeal, Palette.line,
                    tr("Day %@ · your reminder", "${maxOf(1, days - 1)}"), tr("The day before it ends, we let you know."))
                TrialStep(3, revealed, Icons.Filled.Star, Palette.violet, Color.White, null,
                    tr("Day %@ · Bovary Premium", "$days"),
                    main?.let { tr("%@ per year. Cancel before then, in two taps.", it.price) }
                        ?: tr("Cancel before then, in two taps."))
            }
            Spacer(Modifier.height(20.dp))
        }
        PrimaryButton("Continue", Modifier.graphicsLayer { alpha = button.coerceIn(0f, 1f) }, enabled = done,
            haptic = false, onClick = next)
    }
}

/** One step: a round icon, the line down to the next step, what happens and when. */
@Composable
private fun TrialStep(step: Int, revealed: Int, icon: ImageVector, fill: Color, tint: Color, line: Color?,
                      title: String, text: String) {
    val shown by animateFloatAsState(if (revealed >= step) 1f else 0f, trialSpring(0.45f, 0.85f), label = "step")
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) {}.graphicsLayer {
        alpha = shown.coerceIn(0f, 1f)
        translationY = 10.dp.toPx() * (1f - shown)
    }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
            }
            if (line != null) {
                Box(Modifier.padding(top = 4.dp, bottom = 4.dp).width(4.dp).weight(1f).clip(CircleShape).background(line))
            }
        }
        Column(Modifier.weight(1f).padding(top = 2.dp, bottom = if (line == null) 0.dp else 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = slab(18), color = Palette.ink)
            Text(text, style = sans(15), color = TrialSoftInk, lineHeight = 21.sp)
        }
    }
}

// Buying, with the events the dashboard reads

/** One purchase from the trial flow: the same events as the other offers. */
private object TrialCheckout {
    fun details(quote: PlanQuote?, paywall: String): MutableMap<String, Any?> {
        val details = mutableMapOf<String, Any?>(
            "source" to "onboarding",
            "paywall" to paywall,
            "trial_eligible" to Subscriptions.trialEligible,
            "discount_seconds_left" to (DiscountWindow.remaining() / 1000).toInt(),
        )
        val item = quote?.item
        if (item != null) {
            details["product"] = item.product.id
            details["package"] = item.identifier
            details["price"] = item.product.price.amountMicros / 1_000_000.0
            details["currency"] = item.product.price.currencyCode
            details["trial_days"] = quote.trialDays
        }
        return details
    }

    fun viewed(quote: PlanQuote?, paywall: String) {
        val props = details(quote, paywall)
        props["has_plans"] = quote?.item != null
        Analytics.track("paywall_viewed", props)
    }

    suspend fun buy(activity: Activity, quote: PlanQuote, paywall: String): Subscriptions.Outcome {
        val item = quote.item ?: return Subscriptions.Outcome.Failed("Plans are not available right now.")
        val props = details(quote, paywall)
        val started = System.currentTimeMillis()
        Analytics.track("purchase_started", props)
        val outcome = Subscriptions.buy(activity, item)
        val result = HashMap(props)
        result["seconds"] = ((System.currentTimeMillis() - started) / 1000).toInt()
        when (outcome) {
            Subscriptions.Outcome.Purchased -> {
                result["trial"] = quote.trialDays != null
                Analytics.track("purchase_completed", result)
                Analytics.flush()
                Haptics.success()
                // The end of the trial is then told on the home page (TrialEndingBanner).
            }
            Subscriptions.Outcome.Cancelled -> Analytics.track("purchase_cancelled", result)
            is Subscriptions.Outcome.Failed -> {
                result["reason"] = outcome.reason
                Analytics.track("purchase_failed", result)
                Haptics.error()
            }
        }
        return outcome
    }
}

// 4 · The offer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrialPaywall(main: PlanQuote?, onFinish: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var canClose by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showPlans by remember { mutableStateOf(false) }
    var showExit by remember { mutableStateOf(false) }
    var exitSeen by remember { mutableStateOf(false) }
    var purchased by remember { mutableStateOf(false) }
    val shownAt = remember { System.currentTimeMillis() }
    // Both sheets open at their full height, as the iOS ones do.
    val plansSheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val exitSheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    // The lower price, shown once when leaving.
    val discount = PlanQuote.discount

    fun seconds() = ((System.currentTimeMillis() - shownAt) / 1000).toInt()

    LaunchedEffect(Unit) { TrialCheckout.viewed(main, "main") }
    // The way out stays hidden for eight seconds.
    LaunchedEffect(Unit) {
        delay(8_000)
        canClose = true
    }
    DisposableEffect(Unit) {
        onDispose {
            Analytics.track("paywall_dismissed", mapOf("source" to "onboarding", "seconds" to seconds(), "purchased" to purchased))
        }
    }

    /** Closes a sheet with its animation, then takes it away. */
    fun hide(sheet: SheetState, then: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { then() }
    }

    /** Shows the lower price, once. False when there is none to show. */
    fun presentExit(): Boolean {
        val lower = PlanQuote.discount
        if (lower == null || exitSeen || Subscriptions.isPremium) return false
        exitSeen = true
        // The lower price then stays on the home page for 24 hours.
        DiscountWindow.start()
        Haptics.page()
        TrialCheckout.viewed(lower, "discount")
        showExit = true
        return true
    }

    fun close() {
        Analytics.track("paywall_closed", mapOf("source" to "onboarding", "paywall" to "main", "seconds" to seconds()))
        if (!presentExit()) onFinish()
    }

    fun buy(quote: PlanQuote, paywall: String) {
        if (quote.item == null) {
            showExit = false
            onFinish()
            return
        }
        val activity = context.findActivity() ?: return
        busy = true
        scope.launch {
            val outcome = TrialCheckout.buy(activity, quote, paywall)
            busy = false
            when (outcome) {
                Subscriptions.Outcome.Purchased -> {
                    purchased = true
                    showExit = false
                    onFinish()
                }
                // Google Play's sheet was opened, then dismissed: the moment for the lower price.
                Subscriptions.Outcome.Cancelled -> if (!showExit) {
                    delay(450)
                    presentExit()
                }
                is Subscriptions.Outcome.Failed -> message = outcome.reason
            }
        }
    }

    fun restore() {
        busy = true
        Analytics.track("restore_started", mapOf("source" to "onboarding"))
        scope.launch {
            val found = Subscriptions.restore()
            busy = false
            Analytics.track("restore_finished", mapOf("source" to "onboarding", "found" to found))
            if (found) {
                purchased = true
                Haptics.success()
                showExit = false
                onFinish()
            } else {
                message = "No active subscription was found for this Google Account."
            }
        }
    }

    // The system back does what the close button does. Never while a purchase is under way.
    BackHandler { if (!busy) close() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row { OfferCloseButton(canClose, onClick = ::close) }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OfferHeadline(main?.trialDays, main?.price ?: "", main?.monthly,
                        Modifier.padding(horizontal = 8.dp).rise(0.15).graphicsLayer { alpha = if (main == null) 0f else 1f },
                        periodName = main?.periodName ?: tr("year"))
                }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.heightIn(min = 40.dp).clip(CircleShape).semantics { role = Role.Button }
                    .pressable(haptic = true) { showPlans = true }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center) {
                    Text(tr("View other plans"), style = sans(15, FontWeight.Medium), color = Palette.muted)
                }
            }
            ChunkyButton(main?.let { if (it.trialDays != null) tr("Try for %@", it.zero) else tr("Subscribe") }
                ?: tr("Continue")) {
                if (main != null) buy(main, "main") else onFinish()
            }
            OfferFooter(onRestore = ::restore)
        }
        if (busy) OfferBusy()
    }
    OfferAlert(message) { message = null }

    if (showPlans) {
        ModalBottomSheet(onDismissRequest = { showPlans = false }, sheetState = plansSheet, containerColor = Color.White) {
            TrialPlansSheet(main) { quote ->
                hide(plansSheet) {
                    showPlans = false
                    buy(quote, "plans")
                }
            }
        }
    }
    if (showExit && discount != null) {
        ModalBottomSheet(onDismissRequest = { showExit = false }, sheetState = exitSheet, containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)) {
            TrialExitSheet(discount, main, busy,
                onAccept = { buy(discount, "discount") },
                onDecline = {
                    Analytics.track("paywall_closed", mapOf("source" to "onboarding", "paywall" to "discount",
                        "seconds" to seconds()))
                    hide(exitSheet) {
                        showExit = false
                        onFinish()
                    }
                },
                onOther = {
                    hide(exitSheet) {
                        showExit = false
                        showPlans = true
                    }
                },
                onRestore = ::restore)
        }
    }
}

// The other plans

@Composable
private fun TrialPlansSheet(main: PlanQuote?, choose: (PlanQuote) -> Unit) {
    val plans = PlanQuote.plans.ifEmpty { listOfNotNull(main) }
    var selected by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { Analytics.track("paywall_viewed", mapOf("source" to "onboarding", "paywall" to "plans")) }
    Column(Modifier.fillMaxWidth().padding(horizontal = OnboardingLayout.side).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(tr("Choose your plan"), style = slab(26, FontWeight.ExtraBold), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp))
        plans.forEachIndexed { index, plan ->
            TrialPlanRow(plan, selected == index) {
                Haptics.select()
                selected = index
            }
        }
        Spacer(Modifier.height(8.dp))
        val plan = plans.getOrNull(selected)
        PrimaryButton(if (plan?.trialDays == null) "Subscribe" else "Start my free trial", enabled = plan != null) {
            if (plan != null) choose(plan)
        }
        Text(tr("No commitment. Cancel anytime."), style = sans(13), color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun TrialPlanRow(plan: PlanQuote, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val days = plan.trialDays
    Row(
        Modifier
            .clip(shape)
            .semantics(mergeDescendants = true) {
                selected = on
                role = Role.RadioButton
            }
            .fillMaxWidth()
            .heightIn(min = if (days == null) 62.dp else 76.dp)
            .background(if (on) Palette.blueTint.copy(alpha = 0.5f) else Color.White, shape)
            .border(2.dp, if (on) Palette.brandBlue else Palette.line, shape)
            .pressable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (days != null) {
                Text(tr("%@ days free", "$days"), style = sans(12, FontWeight.Bold), color = Palette.brandBlue,
                    modifier = Modifier.clip(CircleShape).background(Palette.blueTint).padding(horizontal = 8.dp, vertical = 3.dp))
            }
            Text(plan.planName, style = sans(17, FontWeight.Bold), color = Palette.ink)
        }
        Text(tr("%@ per %@", plan.price, plan.periodName), style = sans(15, FontWeight.SemiBold), color = Palette.ink)
        ChoiceMark(on)
    }
}

// "Welcome discount": the lower price, with Bovary and a gift

@Composable
private fun TrialExitSheet(
    offer: PlanQuote,
    base: PlanQuote?,
    busy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    /** "Other": the other plans. */
    onOther: () -> Unit,
    onRestore: () -> Unit,
) {
    LaunchedEffect(Unit) { Haptics.page() }
    WelcomeDiscount(price = offer.price, regular = base?.price, monthly = offer.monthly,
        percent = base?.let { offer.discount(it) } ?: 0, onAccept = onAccept, onClose = onDecline, onRestore = onRestore,
        modifier = Modifier.navigationBarsPadding(), periodName = offer.periodName, busy = busy,
        last = { OfferLink("Other", onOther) })
}

// Previews

@Preview(showBackground = true)
@Composable
private fun TrialGiftPreview() {
    TrialGiftPage(3) {}
}

@Preview(showBackground = true)
@Composable
private fun TrialTimelinePreview() {
    TrialTimelinePage(3, PlanQuote.previewMain) {}
}

@Preview(showBackground = true)
@Composable
private fun TrialExitPreview() {
    TrialExitSheet(PlanQuote.previewDiscount, PlanQuote.previewMain, busy = false, onAccept = {}, onDecline = {},
        onOther = {}, onRestore = {})
}
