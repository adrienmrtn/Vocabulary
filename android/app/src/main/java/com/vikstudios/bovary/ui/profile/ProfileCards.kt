package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.PlanQuote
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

/** The blue of Profile's cards, from one corner to the other. */
internal val blueGround = Brush.linearGradient(listOf(Palette.brandBlue, Palette.blueDark))

/** The top of Profile: the member's initial, name and title, the way to the next title, and their three numbers. */
@Composable
internal fun ProfileHeaderCard(modifier: Modifier = Modifier) {
    val name = UserStore.state.displayName.ifEmpty { "Bovary" }
    val rank = Progression.rank
    val shape = RoundedCornerShape(26.dp)
    Column(modifier.fillMaxWidth().softShadow(12.dp, shape, 0.25f).clip(shape).background(blueGround).padding(18.dp),
        Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(68.dp).border(3.dp, Color.White.copy(alpha = 0.5f), CircleShape).padding(4.dp).background(Color.White, CircleShape)
                .clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                Text(name.take(1).capitals(), style = slab(28), color = Palette.brandBlue)
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                FitText(name, slab(26), Color.White, minScale = 0.6f, textAlign = TextAlign.Start)
                Row(Modifier.background(Color.White.copy(alpha = 0.18f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                    Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    FitImage(rank.art, Modifier.size(20.dp))
                    Text(tr(rank.name), style = sans(14, FontWeight.Bold), color = Color.White)
                }
            }
            FitImage("mascot_cheer", Modifier.width(70.dp).height(80.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(tr("%@ XP", "${Progression.totalPoints}"), style = sans(14, FontWeight.Bold), color = Color.White)
                Progression.nextRank?.let {
                    Text(tr("Next: %@", tr(it.name)), style = sans(13, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
            }
            Box(Modifier.fillMaxWidth().height(10.dp).background(Color.White.copy(alpha = 0.22f), CircleShape)) {
                Box(Modifier.fillMaxHeight().widthIn(min = 10.dp).fillMaxWidth(Progression.rankFraction.coerceIn(0f, 1f))
                    .background(Palette.sunYellow, CircleShape))
            }
        }
        Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
            Chip("bonus_flame", UserStore.streak, "Your streak")
            Chip("obj_openbook", UserStore.state.history.size, "Read")
            Chip("reward_gold", Rewards.earned.size, "Medals")
        }
    }
}

@Composable
private fun RowScope.Chip(art: String, value: Int, label: String) {
    Row(Modifier.weight(1f).fillMaxHeight().background(Color.White, RoundedCornerShape(14.dp)).semantics(mergeDescendants = true) {}
        .padding(8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        FitImage(art, Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text("$value", style = sans(18, FontWeight.Bold), color = Palette.ink, maxLines = 1)
            Text(tr(label), style = sans(11, FontWeight.SemiBold), color = Palette.muted, maxLines = 2)
        }
    }
}

private val missing = listOf("Every speech, read and explained", "Every quote and expression", "Unlimited stories, games and duels")

/**
 * The card of Profile for a member without Premium: what Bovary Premium opens,
 * the free days, and the welcome gift while its 24 hours last.
 */
@Composable
internal fun PremiumUpsellCard(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val gift = Subscriptions.hasDiscount && DiscountWindow.remaining(now) > 0
    LaunchedEffect(gift) {
        while (gift) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(Unit) { Analytics.track("profile_upsell_shown", mapOf("gift" to gift)) }

    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(blueGround).padding(18.dp), Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.Start) {
                TagPill(tr("BOVARY PREMIUM"))
                Text(tr("You're missing the best of Bovary"), style = slab(22), color = Color.White)
            }
            FitImage("bonus_crown", Modifier.size(78.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            missing.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = Palette.sunYellow, modifier = Modifier.size(20.dp))
                    Text(tr(line), style = sans(15, FontWeight.SemiBold), color = Color.White)
                }
            }
        }
        if (gift) GiftLine(DiscountWindow.remaining(now))
        val title = if (gift) tr("Use my gift")
            else Subscriptions.trialDays?.let { tr("Try %@ days for free", "$it") } ?: tr("Unlock Bovary Premium")
        Box(Modifier.fillMaxWidth().clip(CircleShape).background(Color.White).semantics { role = Role.Button }.pressable(haptic = true) {
            Analytics.track("profile_upsell_tapped", mapOf("gift" to gift))
            Nav.present(Sheet.Offer(discountFirst = gift, source = if (gift) "profile_gift" else "profile_card"))
        }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(title, style = sans(17, FontWeight.Bold), color = Palette.blueDark, textAlign = TextAlign.Center)
        }
    }
}

/** The welcome gift, how much lower it is than the yearly plan, and the time it has left. */
@Composable
private fun GiftLine(left: Long) {
    val main = PlanQuote.main
    val percent = if (main == null) 0 else PlanQuote.discount?.discount(main) ?: 0
    Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).padding(12.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Icon(Icons.Filled.CardGiftcard, null, tint = Palette.sunYellow, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(if (percent > 0) tr("Your welcome gift: -%@%%", "$percent") else tr("Your welcome gift"), style = sans(15, FontWeight.Bold),
                color = Color.White)
            Text(tr("Ends in %@", DiscountWindow.clock(left)), style = sans(13, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.8f))
        }
    }
}
