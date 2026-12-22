package com.vikstudios.bovary.billing

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.billing.PinnedOffer
import com.vikstudios.bovary.billing.PremiumFeatures
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

// The pieces shared by every offer since 1.0.2 (PaywallKit.swift): a white
// page with one sentence in the middle, a teal button with a hard shadow, and
// a footer with the legal links. The lower price comes with Bovary holding an
// open gift.

/** The big teal button, sitting on its own darker shadow, that sinks when pressed. [title] is already translated. */
@Composable
fun ChunkyButton(
    title: String,
    modifier: Modifier = Modifier,
    fill: Color = Palette.brandBlue,
    shadow: Color = Palette.blueDark,
    text: Color = Color.White,
    enabled: Boolean = true,
    /** Off where the action fires a haptic of its own. */
    haptic: Boolean = true,
    /** An icon or a wheel, before the title. */
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val down by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (down) 4.dp else 0.dp, tween(80), label = "sink")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, tween(200), label = "enabled")
    Box(
        modifier
            .fillMaxWidth()
            // Around the lip too, which a layer of the button's own size would cut.
            .graphicsLayer { this.alpha = alpha }
            .padding(bottom = 5.dp)
            .height(58.dp)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                if (haptic) Haptics.tap()
                onClick()
            },
    ) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(CircleShape).background(shadow))
        Row(Modifier.matchParentSize().offset(y = sink).clip(CircleShape).background(fill).padding(horizontal = 18.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            leading?.invoke()
            BasicText(title, style = sans(19, FontWeight.Bold).copy(color = text, textAlign = TextAlign.Center),
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 19.sp),
                modifier = Modifier.weight(1f, fill = false))
        }
    }
}

/** "Secured by Google Play", above the button of an offer. */
@Composable
fun SecuredLine(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(bottom = 10.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = Palette.muted, modifier = Modifier.size(16.dp))
        Text(tr("Secured by Google Play"), style = sans(14), color = Palette.muted)
    }
}

/** The pale blue band the button of an offer sits on: it reaches 12 dp past the page's margins. */
@Composable
fun OfferBand(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.layout { measurable, constraints ->
        val extra = 12.dp.roundToPx()
        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra * 2,
            minWidth = constraints.minWidth + extra * 2))
        layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
    }.background(Palette.mint, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
        content()
    }
}

/** The round close button, top left. Hidden, it takes no tap. */
@Composable
fun OfferCloseButton(visible: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(600), label = "close")
    val label = tr("Close")
    Box(
        modifier
            .size(48.dp)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .then(if (visible) Modifier.semantics { contentDescription = label } else Modifier.clearAndSetSemantics {})
            .pressable(enabled = visible) {
                Haptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Close, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

/** Opens a web page in the browser; a phone without one changes nothing. */
internal fun Context.openLink(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** One of the small links of the footer. [title] is a key, translated here. */
@Composable
fun RowScope.OfferLink(title: String, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f, fill = false)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(tr(title), style = sans(13).copy(color = Palette.muted, textAlign = TextAlign.Center), maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp))
    }
}

/**
 * "Restore · Terms & Conditions · Privacy Policy", or a last link of the
 * page's own in place of the privacy policy ("Other" on the lower price).
 */
@Composable
fun OfferFooter(onRestore: () -> Unit, modifier: Modifier = Modifier, last: (@Composable RowScope.() -> Unit)? = null) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Google Play wants the renewal said plainly next to the purchase.
        Text(tr("Renews automatically. Cancel anytime in Google Play."), style = sans(12), color = Palette.muted,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp).padding(top = 10.dp))
        // Three links on one line: they stop growing with the text size before they are cut.
        LimitedText(1.1f) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(top = 2.dp).heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OfferLink("Restore", onRestore)
                OfferLink("Terms & Conditions") { context.openLink(Links.TERMS) }
                if (last != null) last() else OfferLink("Privacy Policy") { context.openLink(Links.PRIVACY) }
            }
        }
    }
}

/** No line break right after the slash of "1,67 €/mo". */
private fun String.keepSlash() = replace("/", "/⁠")

/** "19,99 €": the amount and its currency stay on one line. */
private fun String.unbroken() = replace(' ', '\u00A0')

/**
 * The one sentence of the offer: "Try 3 days for free, then 19,99 € per year
 * (1,67 €/mo)", the free days on a mint band. Without a trial: "Unlock all of
 * Bovary", then the price alone.
 */
@Composable
fun OfferHeadline(
    days: Int?,
    price: String,
    monthly: String?,
    modifier: Modifier = Modifier,
    periodName: String = tr("year"),
    size: Float = 31f,
) {
    val amount = price.unbroken()
    val perMonth = monthly?.unbroken()
    val line: AnnotatedString = if (days == null) {
        AnnotatedString((perMonth?.let { tr("%@ per year (%@/mo)", amount, it) } ?: tr("%@ per %@", amount, periodName)).keepSlash())
    } else {
        val rest = (perMonth?.let { tr(" then %@ per year (%@/mo)", amount, it) } ?: tr(" then %@ per %@", amount, periodName))
        buildAnnotatedString {
            withStyle(SpanStyle(background = Palette.blueTint, color = Palette.deepTeal)) {
                append(tr(" Try %@ days for free, ", "$days"))
            }
            append(rest.keepSlash())
        }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (days == null) {
            Text(tr("Unlock all of Bovary"), style = slab(size, FontWeight.ExtraBold), color = Palette.ink,
                textAlign = TextAlign.Center)
        }
        Text(line,
            style = if (days == null) slab(size * 0.72f, FontWeight.Bold) else slab(size, FontWeight.ExtraBold),
            color = if (days == null) Palette.muted else Palette.ink,
            textAlign = TextAlign.Center,
            lineHeight = (size * (if (days == null) 0.72f else 1f) * 1.5f).sp)
    }
}

/** Keeps the letters of a line that must stay whole on screen from growing past `most`. */
@Composable
private fun LimitedText(most: Float = 1.2f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, most)), content)
}

/**
 * The sentence of the offer, smaller, between a list that scrolls and the
 * button: always whole on screen, whatever the phone, the language and the
 * text size.
 */
@Composable
fun PinnedOffer(days: Int?, price: String, monthly: String?, modifier: Modifier = Modifier, periodName: String = tr("year")) {
    LimitedText {
        OfferHeadline(days, price, monthly, modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
            periodName, size = 21f)
    }
}

/** One thing Premium opens: a drawing of the kit, a name and a line. */
class PremiumFeature(val art: String, val title: String, val detail: String)

/** Everything Premium opens. The first four are the lessons, shown alone at a gate. */
val premiumFeatures = listOf(
    PremiumFeature("obj_bubble", "Speeches", "The great speeches, read and explained"),
    PremiumFeature("obj_quill", "Quotes", "Famous quotations, and what they really mean"),
    PremiumFeature("obj_lorgnette", "Expressions", "Where the sayings you use come from"),
    PremiumFeature("obj_book", "Words", "Rare, precise words, a new one every day"),
    PremiumFeature("obj_trophy", "Games and duels", "Quizzes, practice and duels with friends"),
)

/** What Premium opens, on one white card. Each row rises after the one before. */
@Composable
fun PremiumFeatures(items: List<PremiumFeature> = premiumFeatures, stagger: Double = 0.1) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.5.dp, Palette.line, shape)
        .padding(horizontal = 14.dp, vertical = 6.dp)) {
        items.forEachIndexed { index, item ->
            Row(Modifier.rise(stagger + index * 0.06).fillMaxWidth().padding(vertical = 9.dp)
                .semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Palette.mint),
                    contentAlignment = Alignment.Center) { FitImage(item.art, Modifier.size(34.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr(item.title), style = sans(16, FontWeight.Bold), color = Palette.ink)
                    Text(tr(item.detail), style = sans(14), color = Palette.muted)
                }
                Icon(Icons.Filled.CheckCircle, null, tint = Palette.brandBlue, modifier = Modifier.size(22.dp))
            }
            if (index < items.size - 1) {
                Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Palette.line))
            }
        }
    }
}

/** The spinner over an offer while a purchase or a restore is under way; it also takes every tap. */
@Composable
fun OfferBusy() {
    Box(Modifier.fillMaxSize().pressable(ripple = false) {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Palette.brandBlue)
    }
}

/** What went wrong with a purchase or a restore. [message] is a key, translated here. */
@Composable
fun OfferAlert(message: String?, onDismiss: () -> Unit) {
    if (message == null) return
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color.White,
        title = { Text(tr("Subscription"), style = sans(18, FontWeight.SemiBold), color = Palette.ink) },
        text = { Text(tr(message), style = sans(15), color = Palette.ink) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("OK"), color = Palette.brandBlue) } })
}

/**
 * The lower price, as a gift ticket on mint (`WelcomeDiscount` on iOS): Bovary
 * in her open box above a ticket that says "-25 %", then, past the
 * perforation, "~~19,99 €~~ 14,99 €/year", the price per month and how long
 * the offer lasts. With [trialDays], the ticket becomes a coupon: the
 * reduction and the free days. Prices are already formatted; [last] replaces
 * the privacy link of the footer.
 */
@Composable
fun WelcomeDiscount(
    price: String,
    regular: String?,
    monthly: String?,
    percent: Int,
    onAccept: () -> Unit,
    onClose: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    periodName: String = tr("year"),
    trialDays: Int? = null,
    busy: Boolean = false,
    /** The way out can stay hidden for a few seconds. */
    canClose: Boolean = true,
    last: (@Composable RowScope.() -> Unit)? = null,
) {
    // "-25 %"; the price itself when there is nothing to compare it with.
    val headline = if (percent > 0) tr("-%@%%", "$percent") else tr("%@/%@", price, periodName)
    val plan = if (periodName == tr("year")) tr("on the yearly plan") else tr("on your subscription")
    val priceLine = buildAnnotatedString {
        if (regular != null) {
            withStyle(SpanStyle(color = Palette.muted, textDecoration = TextDecoration.LineThrough)) { append(regular) }
            append(" ")
        }
        withStyle(slab(26, FontWeight.ExtraBold).toSpanStyle()) { append(price) }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("/$periodName") }
    }
    val freeThen = trialDays?.let { tr("%@ days free, then %@/%@", "$it", price.unbroken(), periodName) }
    Box(modifier.fillMaxSize().background(Palette.mint)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Row(Modifier.padding(top = 8.dp)) { OfferCloseButton(canClose, onClick = onClose) }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // The price on the ticket stays in sight: Bovary gets smaller on a short
                // screen, and where the ticket still has to scroll, the price is said
                // again above the button.
                val density = LocalDensity.current
                var ticket by remember { mutableIntStateOf(0) }
                val room = maxHeight - with(density) { ticket.toDp() } - 32.dp
                val fitting = listOf(200.dp, 140.dp, 96.dp).firstOrNull { it * 0.87f <= room }
                val side = fitting ?: 96.dp
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(side * -0.13f, Alignment.CenterVertically)) {
                        Image(painterResource(R.drawable.mascot_gift), contentDescription = null,
                            contentScale = ContentScale.Fit, modifier = Modifier.pop(0.1).size(side))
                        Column(
                            Modifier.onSizeChanged { ticket = it.height }.fillMaxWidth().rise(0.2)
                                .shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = Palette.deepTeal,
                                    spotColor = Palette.deepTeal)
                                .background(Color.White, RoundedCornerShape(22.dp)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TicketHead(headline, large = percent > 0, plan, trialDays)
                            TicketPerforation()
                            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (freeThen != null) TicketLine(freeThen, sans(15, FontWeight.SemiBold), Palette.ink)
                                if (percent > 0) Text(priceLine, style = sans(17), color = Palette.ink, textAlign = TextAlign.Center)
                                if (monthly != null) TicketLine(tr("That's %@ per month", monthly.unbroken()))
                                TicketLine(tr("Valid for 24 hours, one time only."))
                            }
                        }
                    }
                    if (fitting == null) {
                        LimitedText {
                            val line = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp)
                            if (freeThen != null) Text(freeThen, line, Palette.ink, style = sans(17, FontWeight.Bold),
                                textAlign = TextAlign.Center)
                            else Text(priceLine, line, Palette.ink, style = sans(17), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            ChunkyButton(trialDays?.let { tr("Start my %@ free days", "$it") } ?: tr("Use my gift"), fill = Palette.deepTeal,
                shadow = Color(0xFF0045B5), enabled = !busy, onClick = onAccept)
            OfferFooter(onRestore, last = last)
        }
        if (busy) OfferBusy()
    }
}

/** The top of the ticket: the gift, "-25 %", the free days that come with it, and the plan it is for. */
@Composable
private fun TicketHead(headline: String, large: Boolean, plan: String, trialDays: Int?) {
    val size = if (large) 72 else 40
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 34.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tr(if (trialDays == null) "Your welcome gift" else "Coupon unlocked!"), style = hand(24),
            color = Color(0xFF0045B5), textAlign = TextAlign.Center)
        BasicText(headline, maxLines = 1, style = slab(size, FontWeight.ExtraBold).copy(color = Palette.deepTeal),
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = size.sp))
        if (trialDays != null) GiftPill(tr("+ %@ days free", "$trialDays"), Modifier.padding(vertical = 4.dp))
        TicketLine(plan, sans(16, FontWeight.SemiBold), Palette.ink)
    }
}

@Composable
private fun TicketLine(text: String, style: TextStyle = sans(14), color: Color = Palette.muted) {
    Text(text, style = style, color = color, textAlign = TextAlign.Center)
}

/** Free days on a blue pill, with a little gift: "+ 7 days free", "Free for 3 days". */
@Composable
internal fun GiftPill(text: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(CircleShape).background(Palette.brandBlue).heightIn(min = 36.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.CardGiftcard, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(text, style = sans(16, FontWeight.Bold), color = Color.White)
    }
}

/** The dashed line across the ticket, with a half circle bitten out of each side. */
@Composable
private fun TicketPerforation() {
    Canvas(Modifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
        val r = 12.dp.toPx()
        drawCircle(Palette.mint, r, Offset(0f, size.height / 2))
        drawCircle(Palette.mint, r, Offset(size.width, size.height / 2))
        drawLine(Color(0xFFB9D6FF), Offset(22.dp.toPx(), size.height / 2), Offset(size.width - 22.dp.toPx(), size.height / 2),
            strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
    }
}
