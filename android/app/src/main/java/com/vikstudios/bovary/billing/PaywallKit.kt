package com.vikstudios.bovary.billing

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Links
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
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
    shadow: Color = Palette.deepTeal,
    text: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val down by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (down) 4.dp else 0.dp, tween(80), label = "sink")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, tween(200), label = "enabled")
    Box(
        modifier
            .fillMaxWidth()
            .padding(bottom = 5.dp)
            .height(58.dp)
            .graphicsLayer { this.alpha = alpha }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                Haptics.tap()
                onClick()
            },
    ) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(CircleShape).background(shadow))
        Box(Modifier.matchParentSize().offset(y = sink).clip(CircleShape).background(fill),
            contentAlignment = Alignment.Center) {
            BasicText(title, style = sans(19, FontWeight.Bold).copy(color = text, textAlign = TextAlign.Center),
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 19.sp),
                modifier = Modifier.padding(horizontal = 18.dp))
        }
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
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp))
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

/** No line break right after the slash of "1,67 €/mo". */
private fun String.keepSlash() = replace("/", "/⁠")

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
    val line: AnnotatedString = if (days == null) {
        AnnotatedString((monthly?.let { tr("%@ per year (%@/mo)", price, it) } ?: tr("%@ per %@", price, periodName)).keepSlash())
    } else {
        val rest = (monthly?.let { tr(" then %@ per year (%@/mo)", price, it) } ?: tr(" then %@ per %@", price, periodName))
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

/** A line with a mint check disc, for the list of what Premium opens. [text] is already translated. */
@Composable
fun OfferCheck(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = Palette.deepTeal, modifier = Modifier.size(17.dp))
        }
        Text(text, style = sans(17), color = Palette.ink)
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
 * The lower price: Bovary with an open gift, the discount, what it opens,
 * then "Only ~~19,99 €~~ 14,99 €/year" and the button. Prices are already
 * formatted; [last] replaces the privacy link of the footer.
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
    busy: Boolean = false,
    /** The way out can stay hidden for a few seconds. */
    canClose: Boolean = true,
    last: (@Composable RowScope.() -> Unit)? = null,
) {
    val title = if (percent > 0) tr("Welcome discount: -%@%%!", "$percent") else tr("Welcome discount!")
    val priceLine = buildAnnotatedString {
        append(tr("Only") + " ")
        if (regular != null && percent > 0) {
            withStyle(SpanStyle(color = Palette.muted, textDecoration = TextDecoration.LineThrough)) { append(regular) }
            append(" ")
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(tr("%@/%@", price, periodName)) }
    }
    Box(modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Row(Modifier.padding(top = 8.dp)) { OfferCloseButton(canClose, onClick = onClose) }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(R.drawable.mascot_gift2), contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.size(190.dp, 183.dp).pop(0.1))
                Text(title, style = slab(29, FontWeight.ExtraBold), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp))
                Column(Modifier.padding(top = 20.dp).rise(0.2), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OfferCheck(tr("Unlimited access to everything"))
                    OfferCheck(tr("Reminders to help you learn"))
                    if (monthly != null) OfferCheck(tr("Only %@/month, billed annually", monthly))
                }
            }
            Text(priceLine, style = sans(17), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
            ChunkyButton(tr("Continue"), enabled = !busy, onClick = onAccept)
            OfferFooter(onRestore, last = last)
        }
        if (busy) OfferBusy()
    }
}
