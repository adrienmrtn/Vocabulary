package com.vikstudios.bovary.billing

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.revenuecat.purchases.Package
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.PinnedOffer
import com.vikstudios.bovary.billing.PremiumFeatures
import com.vikstudios.bovary.data.DailyLimit
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.Speech
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.feed.MidnightCountdown
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The subscription offer, as `OfferView` on iOS since 1.0.2: one sentence on a
 * white page ("Try 3 days for free, then … per year"), with a single yearly
 * plan and a single button. At the end of the onboarding the close button only
 * shows after a few seconds; everywhere else it is there at once. Closing shows
 * the lower price, if there is one, for as long as its 24 hours last.
 *
 * [limit] is the limit of the day the member has just reached: the offer opens on it.
 * [pitch], for a gate, is the line that says what Premium opens there (a key,
 * translated here): it comes above the free days and the list.
 */
@Composable
fun OfferView(onContinue: () -> Unit, discountFirst: Boolean = false, source: String = "unknown", pitch: String? = null,
    limit: DailyLimit? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMain by remember { mutableStateOf(false) }
    // The one place where the way out comes late: inside the app it shows at once.
    val onboarding = source == "onboarding"
    var canClose by remember { mutableStateOf(!onboarding) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDiscount by remember { mutableStateOf(false) }
    val plan = Subscriptions.plan
    val trialDays = Subscriptions.trialDays
    val offer = PlanQuote.discount
    // For the analytics: since when the offer is on screen, and whether it sold.
    val shownAt = remember { System.currentTimeMillis() }
    var purchased by remember { mutableStateOf(false) }

    /** Which offer a plan belongs to: the lower price, or the regular one. */
    fun paywallOf(item: Package): String {
        val id = item.product.id
        val inDiscount = Subscriptions.discount?.availablePackages?.any { it.product.id == id } == true
        return if (inDiscount && Subscriptions.plan?.product?.id != id) "discount" else "main"
    }

    /** What a plan costs and offers, as sent with each paywall and purchase event. */
    fun details(item: Package?, paywall: String): MutableMap<String, Any?> {
        val details = mutableMapOf<String, Any?>(
            "source" to source,
            "paywall" to paywall,
            "trial_eligible" to Subscriptions.trialEligible,
            "discount_seconds_left" to (DiscountWindow.remaining() / 1000).toInt(),
            "discount_trial_days" to PlanQuote.discount?.trialDays,
        )
        if (item != null) {
            details["product"] = item.product.id
            details["package"] = item.identifier
            details["price"] = item.product.price.amountMicros / 1_000_000.0
            details["currency"] = item.product.price.currencyCode
            details["trial_days"] = item.trialDays
        }
        return details
    }

    fun logView(paywall: String) {
        val item = if (paywall == "discount") PlanQuote.discount?.item else Subscriptions.plan
        val props = details(item, paywall)
        props["has_plans"] = item != null
        Analytics.track("paywall_viewed", props)
    }

    fun seconds() = ((System.currentTimeMillis() - shownAt) / 1000).toInt()

    LaunchedEffect(Unit) {
        val discount = discountFirst && DiscountWindow.remaining() > 0 && Subscriptions.discount != null
        logView(if (discount) "discount" else "main")
    }
    LaunchedEffect(Unit) { Subscriptions.refresh() }
    LaunchedEffect(Unit) {
        if (canClose) return@LaunchedEffect
        delay(7_000)
        canClose = true
    }
    DisposableEffect(Unit) {
        onDispose {
            Analytics.track("paywall_dismissed", mapOf("source" to source, "seconds" to seconds(), "purchased" to purchased))
            // Closed or swiped away without subscribing: the lower price stays
            // within reach for 24 hours, from the crown on the home page.
            if (!Subscriptions.isPremium && Subscriptions.discount != null) DiscountWindow.start()
        }
    }

    fun buy(item: Package) {
        val activity = context.findActivity() ?: return
        val trial = item.trialDays
        val props = details(item, paywallOf(item))
        val started = System.currentTimeMillis()
        Analytics.track("purchase_started", props)
        busy = true
        scope.launch {
            val outcome = Subscriptions.buy(activity, item)
            busy = false
            val result = HashMap(props)
            result["seconds"] = ((System.currentTimeMillis() - started) / 1000).toInt()
            when (outcome) {
                Subscriptions.Outcome.Purchased -> {
                    purchased = true
                    result["trial"] = trial != null
                    Analytics.track("purchase_completed", result)
                    Analytics.flush()
                    Haptics.success()
                    onContinue()
                }
                Subscriptions.Outcome.Cancelled -> Analytics.track("purchase_cancelled", result)
                is Subscriptions.Outcome.Failed -> {
                    result["reason"] = outcome.reason
                    Analytics.track("purchase_failed", result)
                    Haptics.error()
                    message = outcome.reason
                }
            }
        }
    }

    fun restore() {
        busy = true
        Analytics.track("restore_started", mapOf("source" to source))
        scope.launch {
            val found = Subscriptions.restore()
            busy = false
            Analytics.track("restore_finished", mapOf("source" to source, "found" to found))
            if (found) {
                purchased = true
                Haptics.success()
                onContinue()
            } else {
                message = "No active subscription was found for this Google Account."
            }
        }
    }

    /** Closing shows the lower price while its 24 hours last, never after. */
    fun close() {
        Analytics.track("paywall_closed", mapOf("source" to source, "paywall" to "main", "seconds" to seconds()))
        // Shown each time the offer is closed, for as long as its 24 hours last.
        val open = DiscountWindow.end == 0L || DiscountWindow.remaining() > 0
        if (offer != null && open) {
            DiscountWindow.start()
            showDiscount = true
            logView("discount")
        } else {
            onContinue()
        }
    }

    /** The close button of the lower price. */
    fun decline() {
        Analytics.track("paywall_closed", mapOf("source" to source, "paywall" to "discount", "seconds" to seconds()))
        onContinue()
    }

    val discounted = offer != null &&
        (showDiscount || (discountFirst && !showMain && DiscountWindow.remaining() > 0))

    // The system back does what the visible way out does: on the main offer
    // it is the close button (which may bring the lower price), on the lower
    // price it is its own close button. Never while a purchase is under way.
    BackHandler {
        if (busy) return@BackHandler
        when {
            discounted -> decline()
            plan == null -> onContinue()
            else -> close()
        }
    }
    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        AnimatedContent(discounted, transitionSpec = {
            (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 1.04f)) togetherWith fadeOut(tween(300))
        }, label = "discount") { showing ->
            if (showing && offer != null) {
                DiscountView(offer, Subscriptions.plan?.let(::PlanQuote), busy, closeLate = onboarding,
                    buy = { quote -> quote.item?.let { buy(it) } }, decline = { decline() },
                    other = {
                        showDiscount = false
                        showMain = true
                    },
                    restore = { restore() })
            } else {
                MainPage(plan, trialDays, canClose, limit?.pitch ?: pitch, limit, onClose = { close() }, onBuy = { buy(it) }, onContinue = onContinue,
                    onRestore = { restore() })
            }
        }
        if (busy) OfferBusy()
    }
    OfferAlert(message) { message = null }
}

/** Paywall A: one sentence in the middle of a white page, one button. With a pitch, what Premium opens over it. */
@Composable
private fun MainPage(
    plan: Package?,
    trialDays: Int?,
    canClose: Boolean,
    pitch: String?,
    limit: DailyLimit?,
    onClose: () -> Unit,
    onBuy: (Package) -> Unit,
    onContinue: () -> Unit,
    onRestore: () -> Unit,
) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
        Row { OfferCloseButton(canClose || plan == null, onClick = onClose) }
        if (plan != null && pitch != null) {
            Pitch(pitch, limit, trialDays, Modifier.weight(1f))
            PinnedOffer(trialDays, plan.price, plan.monthlyEquivalent, Modifier.rise(0.3), plan.periodName)
            Spacer(Modifier.height(8.dp))
        } else {
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (plan != null) {
                        FitImage("iso_premium", Modifier.padding(bottom = 14.dp).size(200.dp).rise(0.08))
                        OfferHeadline(trialDays, plan.price, plan.monthlyEquivalent,
                            Modifier.padding(horizontal = 8.dp).rise(0.15), periodName = plan.periodName)
                    } else {
                        Speech(tr(limit?.pitch ?: "Unlock all of Bovary"), tr("Plans are not available right now."), mascot = 96.dp)
                    }
                }
            }
        }
        if (plan != null) {
            if (pitch == null) {
                Text(tr("No commitment. Cancel anytime."), style = sans(14), color = Palette.muted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp))
            }
            SecuredLine()
            OfferBand {
                ChunkyButton(if (trialDays == null) tr("Subscribe") else tr("Try for %@", plan.zeroPrice)) { onBuy(plan) }
            }
        } else {
            OfferBand { ChunkyButton(tr("Continue"), onClick = onContinue) }
        }
        OfferFooter(onRestore)
    }
}

/** What is locked at a gate, centred, the free days on a pill, then the lessons Premium opens. */
@Composable
private fun Pitch(pitch: String, limit: DailyLimit?, trialDays: Int?, modifier: Modifier) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
            (limit ?: DailyLimit.COURSE).art.forEachIndexed { index, art ->
                Box(Modifier.pop(0.05 + index * 0.08).size(74.dp).clip(CircleShape).background(Palette.mint)
                    .border(4.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    FitImage(art, Modifier.size(48.dp))
                }
            }
        }
        Text(tr(pitch), style = slab(25).copy(lineHeight = 32.sp), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.1).semantics { heading() })
        // A limit of the day comes back at midnight, and says when.
        if (limit != null) MidnightCountdown("or come back in %@", Palette.muted, Modifier.rise(0.13))
        if (trialDays != null) GiftPill(tr("Free for %@ days", "$trialDays"), Modifier.rise(0.16))
        PremiumFeatures(premiumFeatures.take(4), stagger = 0.2)
    }
}

/**
 * The lower yearly price, for someone who closed the main offer: Bovary holds
 * out an open gift, with the time the price has left. At the end of the
 * onboarding only ([closeLate]), the way out comes after four seconds; "Other"
 * goes back to the regular offer.
 */
@Composable
private fun DiscountView(
    offer: PlanQuote,
    regular: PlanQuote?,
    busy: Boolean,
    closeLate: Boolean,
    buy: (PlanQuote) -> Unit,
    decline: () -> Unit,
    other: () -> Unit,
    restore: () -> Unit,
) {
    var canDecline by remember { mutableStateOf(!closeLate) }
    LaunchedEffect(Unit) {
        Haptics.success()
        delay(4_000)
        canDecline = true
    }
    Box(Modifier.fillMaxSize()) {
        WelcomeDiscount(price = offer.price, regular = regular?.price, monthly = offer.monthly,
            percent = regular?.let { offer.discount(it) } ?: 0, periodName = offer.periodName,
            trialDays = offer.trialDays, busy = busy, canClose = canDecline, onAccept = { buy(offer) }, onClose = decline, onRestore = restore,
            last = { OfferLink("Other", other) })
        DiscountClock(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 14.dp))
    }
}

/** The time the lower price has left, "23:59:07", ticking each second. Nothing once it is over. */
@Composable
internal fun DiscountClock(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    val left = DiscountWindow.remaining(now)
    if (left <= 0) return
    Row(modifier.height(32.dp).clip(CircleShape).background(Palette.blueTint).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Schedule, null, tint = Palette.deepTeal, modifier = Modifier.size(16.dp))
        Text(DiscountWindow.clock(left), style = sans(14, FontWeight.Bold).copy(fontFeatureSettings = "tnum"),
            color = Palette.deepTeal)
    }
}
