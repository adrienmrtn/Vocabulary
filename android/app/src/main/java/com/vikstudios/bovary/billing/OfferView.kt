package com.vikstudios.bovary.billing

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.CardLabel
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.Speech
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The subscription offer, as on iOS: Bovary explains how the free trial goes,
 * with a single yearly plan and a single button. Its blocks arrive one after
 * the other. The close button only shows after a few seconds; closing shows the
 * lower price, if there is one, for as long as its 24 hours last.
 */
@Composable
fun OfferView(onContinue: () -> Unit, discountFirst: Boolean = false, source: String = "unknown") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(0) }
    var canClose by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDiscount by remember { mutableStateOf(false) }
    val plan = Subscriptions.plan
    val trialDays = Subscriptions.trialDays
    val offer = Subscriptions.discount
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
        val trial = Subscriptions.trialDays
        val details = mutableMapOf<String, Any?>(
            "source" to source,
            "paywall" to paywall,
            "trial_eligible" to (trial != null),
            "discount_seconds_left" to (DiscountWindow.remaining() / 1000).toInt(),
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
        val item = if (paywall == "discount") {
            Subscriptions.discount?.let { it.annual ?: it.availablePackages.firstOrNull() }
        } else {
            Subscriptions.plan
        }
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
        for ((step, wait) in listOf(250L, 600L, 550L, 550L, 600L).withIndex()) {
            delay(wait)
            phase = step + 1
            Haptics.tap()
        }
    }
    // The way out stays hidden for eight seconds.
    LaunchedEffect(Unit) {
        delay(8_000)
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
                    if (trial != null) Notifications.scheduleTrialReminder(context, trial)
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
        val open = DiscountWindow.end == 0L || DiscountWindow.remaining() > 0
        if (offer != null && open) {
            DiscountWindow.start()
            showDiscount = true
            logView("discount")
        } else {
            onContinue()
        }
    }

    val discounted = offer != null && (showDiscount || (discountFirst && DiscountWindow.remaining() > 0))

    /** "No thanks" on the lower price. */
    fun decline() {
        Analytics.track("paywall_closed", mapOf("source" to source, "paywall" to "discount", "seconds" to seconds()))
        onContinue()
    }

    // The system back does what the visible way out does: on the main offer
    // it is the close button (which may bring the lower price), on the lower
    // price it is "No thanks". Never while a purchase is under way.
    BackHandler {
        if (busy) return@BackHandler
        when {
            discounted -> decline()
            plan == null -> onContinue()
            else -> close()
        }
    }
    Box(Modifier.fillMaxSize().background(Palette.cream).systemBarsPadding()) {
        AnimatedContent(discounted, transitionSpec = {
            (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 1.04f)) togetherWith fadeOut(tween(300))
        }, label = "discount") { showing ->
            if (showing && offer != null) {
                DiscountView(offer, plan, buy = ::buy, decline = ::decline)
            } else {
                Column(Modifier.fillMaxSize().padding(bottom = 8.dp)) {
                    Row(Modifier.padding(horizontal = 8.dp)) {
                        val visible = canClose || plan == null
                        val label = tr("Close")
                        Box(Modifier.size(48.dp).alpha(if (visible) 1f else 0f).semantics { contentDescription = label }
                            .clip(CircleShape).pressable(enabled = visible) { Haptics.tap(); close() },
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
                        }
                    }
                    if (plan != null) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
                            .padding(horizontal = OnboardingLayout.side).padding(bottom = OnboardingLayout.gap),
                            verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            if (trialDays != null) TrialPage(plan, trialDays, phase) else PlainPage(phase)
                        }
                        Column(Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 8.dp).reveal(phase >= 5),
                            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            PrimaryButton(if (trialDays == null) "Subscribe" else "Start my free trial") { buy(plan) }
                            Text(if (trialDays != null) tr("Free for %@ days, then %@ per %@", "$trialDays", plan.price, plan.periodName)
                                else tr("%@ per %@", plan.price, plan.periodName),
                                style = sans(15, FontWeight.Medium), color = Palette.ink, textAlign = TextAlign.Center)
                            Text(tr("Renews automatically. Cancel anytime in Google Play."), style = sans(13), color = Palette.muted,
                                textAlign = TextAlign.Center)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                        Speech(tr("Unlock all of Bovary"), tr("Plans are not available right now."), mascot = 96.dp,
                            modifier = Modifier.padding(horizontal = OnboardingLayout.side))
                        Spacer(Modifier.weight(1f))
                        PrimaryButton("Continue", Modifier.padding(horizontal = OnboardingLayout.side), onClick = onContinue)
                    }
                    Footer(onRestore = ::restore)
                }
            }
        }
        if (busy) {
            Box(Modifier.fillMaxSize().pressable(ripple = false) {}, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Palette.brandBlue)
            }
        }
    }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, containerColor = Palette.cream,
            title = { Text(tr("Subscription"), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
            text = { Text(tr(text), style = sans(15), color = Palette.ink) },
            confirmButton = { TextButton(onClick = { message = null }) { Text(tr("OK"), color = Palette.brandBlue) } })
    }
}

/** The member can still have the trial: what happens today, when the reminder comes and when the first payment is taken. */
@Composable
private fun TrialPage(plan: Package, days: Int, phase: Int) {
    Speech(tr("Free for %@ days.", "$days"), tr("%@ today. Here is how your trial goes.", plan.zeroPrice), mascot = 64.dp)
    Column(Modifier.fillMaxWidth().card(24.dp).padding(18.dp).reveal(phase >= 1)) {
        TimelineRow(Icons.Filled.LockOpen, tr("Today"), "You unlock every topic",
            "All ten, in your feed, your lists and your games.", false, Modifier.reveal(phase >= 2))
        TimelineRow(Icons.Filled.Notifications, if (days - 1 <= 1) tr("Tomorrow") else tr("In %@ days", "${days - 1}"),
            "We send you a reminder", "A notification the day before your trial ends.", false, Modifier.reveal(phase >= 3))
        TimelineRow(Icons.Filled.CreditCard, tr("In %@ days", "$days"), "Your subscription starts",
            tr("You're charged %@ for the year, unless you cancel before.", plan.price), true, Modifier.reveal(phase >= 4))
    }
}

/** The trial was already used: the same page, with what the subscription opens. */
@Composable
private fun PlainPage(phase: Int) {
    Speech(tr("Unlock all of Bovary"), mascot = 64.dp)
    Column(Modifier.fillMaxWidth().card(24.dp).padding(18.dp).reveal(phase >= 1)) {
        TimelineRow(Icons.Filled.GridView, tr("Topics"), "Every topic",
            "From emotions to science and literature.", false, Modifier.reveal(phase >= 2))
        TimelineRow(Icons.AutoMirrored.Filled.MenuBook, tr("Words"), "Your feed, by topic",
            "Filter your daily words by any of the ten topics.", false, Modifier.reveal(phase >= 3))
        TimelineRow(Icons.Filled.SportsEsports, tr("Games"), "Games on every topic",
            "Short games that make the words stick.", true, Modifier.reveal(phase >= 4))
    }
}

/** One step: a round icon on a line, with when it happens and what happens. */
@Composable
private fun TimelineRow(icon: ImageVector, whenText: String, title: String, detail: String, last: Boolean, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp).background(Palette.brandBlue, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Box(Modifier.width(3.dp).weight(1f).alpha(if (last) 0f else 1f).background(Palette.line))
        }
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 22.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(whenText.uppercase(Translations.language.locale), style = sans(11, FontWeight.Bold).copy(letterSpacing = 1.sp),
                color = Palette.muted)
            Text(tr(title), style = sans(17, FontWeight.SemiBold), color = Palette.ink)
            Text(tr(detail), style = sans(14), color = Palette.muted)
        }
    }
}

/** Under everything: restore, then the terms and the privacy policy. */
@Composable
private fun Footer(onRestore: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Row(Modifier.fillMaxWidth().padding(horizontal = OnboardingLayout.side).padding(top = 4.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        FooterLink("Restore", onRestore)
        FooterLink("Terms & Conditions") { open(Links.TERMS) }
        FooterLink("Privacy Policy") { open(Links.PRIVACY) }
    }
}

@Composable
private fun FooterLink(title: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).pressable(onClick = onClick).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center) {
        Text(tr(title), style = sans(12), color = Palette.muted)
    }
}

/**
 * The lower yearly price, for someone who closed the main offer: Bovary holds
 * it out on a card, with the time it has left. "No thanks" appears after five seconds.
 */
@Composable
private fun DiscountView(offer: Offering, regular: Package?, buy: (Package) -> Unit, decline: () -> Unit) {
    val item = offer.annual ?: offer.availablePackages.firstOrNull()
    val percent = item?.percentOff(regular)
    var canDecline by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        Haptics.success()
        delay(5_000)
        canDecline = true
    }
    Column(Modifier.fillMaxSize().padding(bottom = 8.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = OnboardingLayout.side)
            .padding(top = 36.dp, bottom = OnboardingLayout.gap), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Speech(tr("Wait, I kept something for you."), tr("A lower price, for 24 hours only."), mascot = 84.dp)
            if (item != null) DiscountCard(item, regular, percent, Modifier.rise(0.25))
        }
        Column(Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (item != null) {
                PrimaryButton("Claim my discount") { buy(item) }
                var line = tr("Charged %@ per %@", item.price, item.periodName)
                if (regular != null && percent != null) line += tr(" instead of %@", regular.price)
                Text(line + tr(". Renews automatically. Cancel anytime in Google Play."), style = sans(12), color = Palette.muted,
                    textAlign = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).alpha(if (canDecline) 1f else 0f).clip(CircleShape)
                .pressable(enabled = canDecline) { Haptics.tap(); decline() }, contentAlignment = Alignment.Center) {
                Text(tr("No thanks"), style = sans(16, FontWeight.SemiBold), color = Palette.muted)
            }
        }
    }
}

@Composable
private fun DiscountCard(item: Package, regular: Package?, percent: Int?, modifier: Modifier) {
    Column(modifier.fillMaxWidth().card(28.dp).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardLabel("ONE-TIME OFFER")
        if (percent != null) {
            val label = tr("%@ percent off", "$percent")
            Text(tr("-%@%%", "$percent"), style = serif(76), color = Palette.brandBlue,
                modifier = Modifier.pop(0.35).semantics { contentDescription = label })
        }
        Text(tr("A full %@ of Bovary for only", item.periodName), style = serif(20, bold = false), color = Palette.ink,
            textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(item.price, style = serif(40), color = Palette.ink, maxLines = 1)
            if (regular != null && percent != null) {
                Text(regular.price, style = sans(18).copy(textDecoration = TextDecoration.LineThrough), color = Palette.muted,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(1_000)
                now = System.currentTimeMillis()
            }
        }
        val left = DiscountWindow.remaining(now)
        if (left > 0) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Palette.line))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Schedule, null, tint = Palette.muted, modifier = Modifier.size(17.dp))
                Text(tr("This price is yours for"), style = sans(15), color = Palette.muted)
                Text(DiscountWindow.clock(left), style = sans(16, FontWeight.Bold).copy(fontFeatureSettings = "tnum"),
                    color = Palette.brandBlue)
            }
        }
    }
}
