package com.vikstudios.bovary.ui.onboarding

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.ChunkyButton
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.OfferAlert
import com.vikstudios.bovary.billing.OfferBand
import com.vikstudios.bovary.billing.OfferBusy
import com.vikstudios.bovary.billing.OfferCloseButton
import com.vikstudios.bovary.billing.OfferFooter
import com.vikstudios.bovary.billing.OfferView
import com.vikstudios.bovary.billing.PinnedOffer
import com.vikstudios.bovary.billing.PlanQuote
import com.vikstudios.bovary.billing.PremiumFeatures
import com.vikstudios.bovary.billing.SecuredLine
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.billing.WelcomeDiscount
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.Speech
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The end of the onboarding, after the account (TrialFlow.swift): Bovary
// thanks the member by name and lists what she will teach, says that
// everything is ready, then keeps the best for last, a gift (the free trial),
// promises a notification before it ends, then the offer with all it opens.
// Closing the offer, or dismissing Google Play's sheet, brings "Wait, I have
// another offer for you!" and the lower price, once.

/** The pages, with the name the analytics give each. */
private enum class TrialStage(val event: String) {
    Thanks("trial_thanks"), Ready("trial_ready"), Gift("trial_gift"), Reminder("trial_reminder"), Paywall("trial_paywall")
}

/**
 * Runs the pages. A member who can no longer have the free trial skips the
 * gift and the promise of a notification, and gets the plain offer: nothing here promises what Google Play
 * will not give.
 */
@Composable
internal fun TrialFlow(onFinish: () -> Unit) {
    var stage by rememberSaveable { mutableStateOf(TrialStage.Thanks) }
    var forward by remember { mutableStateOf(true) }
    // The yearly plan of the current offering.
    val main = PlanQuote.main
    // While the plans load, the trial is taken to be the usual three days;
    // once they are known, the plan decides.
    val hasTrial = main == null || main.trialDays != null

    LaunchedEffect(Unit) { Subscriptions.refresh() }
    LaunchedEffect(stage) { Analytics.track("onboarding_trial_step", mapOf("step" to stage.event)) }

    fun go(next: TrialStage) {
        Haptics.page()
        forward = next > stage
        stage = next
    }

    // The system back returns to the page before. The offer has its
    // own way out, and on the thanks the onboarding decides.
    BackHandler(enabled = stage == TrialStage.Ready || stage == TrialStage.Gift || stage == TrialStage.Reminder) {
        go(TrialStage.entries[stage.ordinal - 1])
    }
    val density = LocalDensity.current
    AnimatedContent(stage, Modifier.fillMaxSize().background(Palette.cream).wideMargins(600.dp), transitionSpec = {
        val into = with(density) { 48.dp.roundToPx() } * (if (forward) 1 else -1)
        val away = with(density) { 32.dp.roundToPx() } * (if (forward) -1 else 1)
        (fadeIn(tween(380, delayMillis = 100)) + slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 220f)) { into })
            .togetherWith(fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { away })
    }, label = "trial") { shown ->
        when {
            shown == TrialStage.Thanks -> TrialThanksPage { go(TrialStage.Ready) }
            shown == TrialStage.Ready -> TrialReadyPage { go(if (hasTrial) TrialStage.Gift else TrialStage.Paywall) }
            shown == TrialStage.Gift -> TrialGiftPage(main?.trialDays ?: 3) {
                go(if (hasTrial) TrialStage.Reminder else TrialStage.Paywall)
            }
            shown == TrialStage.Reminder -> TrialReminderPage { go(TrialStage.Paywall) }
            hasTrial -> TrialPaywall(main, onFinish)
            // No trial to give: the plain offer, with what the subscription opens.
            else -> OfferView(onContinue = onFinish, source = "onboarding")
        }
    }
}

// 1 · Thanks, and what Bovary will teach

private val taught = listOf("obj_quill" to "Quotes", "obj_bubble" to "Speeches", "obj_book" to "Words",
    "obj_lorgnette" to "Expressions")

/** "Thanks for all these answers, Léa!", then the four kinds of lesson, one after the other with their check. */
@Composable
private fun TrialThanksPage(next: () -> Unit) {
    val name = remember { UserStore.state.displayName.trim() }
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(900)
        while (shown < taught.size) {
            shown++
            Haptics.tap()
            delay(550)
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = OnboardingLayout.side).padding(bottom = OnboardingLayout.gap),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Mascot(130.dp, "cheer", Modifier.padding(top = 18.dp))
            Text(if (name.isEmpty()) tr("Thanks for all these answers!") else tr("Thanks for all these answers, %@!", name),
                style = slab(28).copy(lineHeight = 35.sp), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.rise(0.1).semantics { heading() })
            Text(tr("Now I'll teach you to go deeper into your language by learning…"),
                style = sans(18).copy(lineHeight = 25.sp), color = Palette.muted, textAlign = TextAlign.Center,
                modifier = Modifier.rise(0.2))
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                taught.forEachIndexed { index, (art, title) -> TaughtRow(art, title, index < shown) }
            }
        }
        OnboardingFooter("Continue", enabled = shown >= taught.size, onClick = next)
    }
}

@Composable
private fun TaughtRow(art: String, title: String, on: Boolean) {
    val level by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 195f), label = "row")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().graphicsLayer {
        alpha = 0.35f + 0.65f * level.coerceIn(0f, 1f)
        translationX = 18.dp.toPx() * (1 - level) * (if (rtl) -1 else 1)
    }.clip(shape).background(if (on) Palette.mint else Color.White)
        .border(1.5.dp, if (on) Color.Transparent else Palette.line, shape)
        .padding(horizontal = 16.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        FitImage(art, Modifier.size(44.dp))
        Text(tr(title), style = sans(19, FontWeight.SemiBold), color = Palette.ink, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.CheckCircle, null, tint = Palette.brandBlue, modifier = Modifier.size(26.dp).graphicsLayer {
            scaleX = 0.3f + 0.7f * level
            scaleY = 0.3f + 0.7f * level
            alpha = level.coerceIn(0f, 1f)
        })
    }
}

// Buying, with the events the dashboard reads

/** One purchase from the trial flow: the same events as the other offers. */
private object Checkout {
    fun details(quote: PlanQuote?, paywall: String): MutableMap<String, Any?> {
        val details = mutableMapOf<String, Any?>(
            "source" to "onboarding",
            "paywall" to paywall,
            "trial_eligible" to Subscriptions.trialEligible,
            "discount_seconds_left" to (DiscountWindow.remaining() / 1000).toInt(),
        )
        if (paywall == "discount") details["discount_trial_days"] = quote?.trialDays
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

// 3 · The offer

/**
 * What Premium opens, the price pinned under it and one button. Closed, or
 * after Google Play's own sheet is dismissed, it brings the lower price, once.
 */
@Composable
private fun TrialPaywall(main: PlanQuote?, onFinish: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var canClose by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // "Wait, I have another offer for you!", for a moment before the lower price.
    var waiting by remember { mutableStateOf(false) }
    var showExit by remember { mutableStateOf(false) }
    var exitSeen by remember { mutableStateOf(false) }
    var purchased by remember { mutableStateOf(false) }
    val shownAt = remember { System.currentTimeMillis() }
    // The lower price, shown once when leaving.
    val discount = PlanQuote.discount

    fun seconds() = ((System.currentTimeMillis() - shownAt) / 1000).toInt()

    LaunchedEffect(Unit) { Checkout.viewed(main, "main") }
    // No plan yet: asks the store again a few times, and after a short wait says
    // so, with Bovary, rather than leaving the page empty.
    var gaveUp by remember { mutableStateOf(false) }
    LaunchedEffect(main == null) {
        if (main != null) return@LaunchedEffect
        repeat(3) {
            delay(2_500)
            if (it == 0) gaveUp = true
            Subscriptions.refresh()
        }
    }
    // The way out stays hidden for seven seconds.
    LaunchedEffect(Unit) {
        delay(7_000)
        canClose = true
    }
    DisposableEffect(Unit) {
        onDispose {
            Analytics.track("paywall_dismissed", mapOf("source" to "onboarding", "seconds" to seconds(), "purchased" to purchased))
        }
    }

    /** Shows the lower price, once. False when there is none to show. */
    fun presentExit(): Boolean {
        val lower = PlanQuote.discount
        if (lower == null || exitSeen || Subscriptions.isPremium) return false
        exitSeen = true
        // The lower price then stays on the home page for 24 hours.
        DiscountWindow.start()
        Haptics.page()
        waiting = true
        scope.launch {
            delay(1_700)
            Checkout.viewed(lower, "discount")
            showExit = true
            waiting = false
        }
        return true
    }

    fun close(paywall: String) {
        Analytics.track("paywall_closed", mapOf("source" to "onboarding", "paywall" to paywall, "seconds" to seconds()))
        if (paywall == "discount" || !presentExit()) onFinish()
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
            val outcome = Checkout.buy(activity, quote, paywall)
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

    // The system back does what the visible way out does, and waits for it too:
    // never while a purchase is under way.
    var canDecline by remember { mutableStateOf(false) }
    BackHandler {
        when {
            busy || waiting -> Unit
            showExit -> if (canDecline) close("discount")
            canClose || main == null -> close("main")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)
            // Under the lower price, nothing of the first offer is read out.
            .then(if (waiting || showExit) Modifier.clearAndSetSemantics {} else Modifier)) {
            Row { OfferCloseButton(canClose) { close("main") } }
            if (main != null) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    FitImage("bonus_crown", Modifier.pop(0.05).size(80.dp))
                    Text(tr("Unlock all of Bovary"), style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink,
                        textAlign = TextAlign.Center, modifier = Modifier.rise(0.08).semantics { heading() })
                    PremiumFeatures(stagger = 0.14)
                }
                // The price never scrolls away: the features do, above it.
                PinnedOffer(main.trialDays, main.price, main.monthly, Modifier.rise(0.3), main.periodName)
                Spacer(Modifier.height(8.dp))
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (gaveUp) Speech(tr("Unlock all of Bovary"), tr("Plans are not available right now."), mascot = 96.dp)
                    else CircularProgressIndicator(color = Palette.brandBlue)
                }
            }
            // One plan only: the button buys the yearly plan of the offer, with its free days.
            SecuredLine()
            OfferBand {
                ChunkyButton(main?.let { if (it.trialDays != null) tr("Try for %@", it.zero) else tr("Subscribe") }
                    ?: tr("Continue")) {
                    if (main != null) buy(main, "main") else onFinish()
                }
            }
            OfferFooter(onRestore = { restore() })
        }
        AnimatedVisibility(waiting, enter = fadeIn(tween(250)), exit = fadeOut(tween(300))) { AnotherOffer() }
        AnimatedVisibility(showExit && discount != null, enter = slideInVertically(tween(400)) { it }, exit = fadeOut()) {
            if (discount != null) {
                LaunchedEffect(Unit) {
                    Haptics.page()
                    // The way out stays hidden for four seconds.
                    delay(4_000)
                    canDecline = true
                }
                WelcomeDiscount(price = discount.price, regular = main?.price, monthly = discount.monthly,
                    percent = main?.let { discount.discount(it) } ?: 0, periodName = discount.periodName,
                    trialDays = discount.trialDays, busy = busy, canClose = canDecline,
                    onAccept = { buy(discount, "discount") }, onClose = { close("discount") }, onRestore = { restore() })
            }
        }
        if (busy) OfferBusy()
    }
    OfferAlert(message) { message = null }
}

/** Bovary stops the member on the way out: another offer is coming. Every tap waits with her. */
@Composable
private fun AnotherOffer() {
    Column(Modifier.fillMaxSize().background(Palette.cream).pressable(ripple = false) {}.systemBarsPadding()
        .padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
        Mascot(150.dp, "gift2")
        Text(tr("Wait, I have another offer for you!"), style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink,
            textAlign = TextAlign.Center, modifier = Modifier.rise(0.1).semantics { liveRegion = LiveRegionMode.Assertive })
    }
}
