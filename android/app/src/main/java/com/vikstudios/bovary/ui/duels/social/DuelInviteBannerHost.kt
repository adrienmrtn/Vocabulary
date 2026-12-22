package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.DuelIncomingInvite
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.DuelFriendEntry
import com.vikstudios.bovary.ui.duels.kit.DuelFriendPresenter
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelProgressBar
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long the friend has to answer, as the server gives it. */
private const val INVITE_MILLIS = 15_000f

/**
 * The banner of an invitation received, over everything (`DuelInviteBannerView`):
 * shown while `DuelLiveService.incoming` holds one; accepting it opens the game
 * with `DuelFriendPresenter.present`.
 */
@Composable
fun DuelInviteBannerHost(modifier: Modifier = Modifier) {
    // Outlives the banner, which leaves as soon as it is answered.
    val scope = rememberCoroutineScope()
    val invite = DuelLiveService.incoming
    // The last one stays drawn while the banner leaves.
    var last by remember { mutableStateOf<DuelIncomingInvite?>(null) }
    LaunchedEffect(invite) { if (invite != null) last = invite }
    AnimatedVisibility(invite != null && last != null, modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
        enter = slideInVertically(spring(0.78f, 160f)) { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        last?.let { shown ->
            InviteCard(shown) { accept ->
                if (DuelLiveService.incoming?.inviteId != shown.inviteId) return@InviteCard
                DuelHaptics.lock()
                scope.launch {
                    DuelLiveService.respond(shown, accept)?.let { DuelFriendPresenter.present(DuelFriendEntry.Incoming(it)) }
                }
            }
        }
    }
}

/** "@friend challenges you to a duel": who they are, the time left, decline and accept. */
@Composable
private fun InviteCard(invite: DuelIncomingInvite, onAnswer: (Boolean) -> Unit) {
    var left by remember(invite.inviteId) { mutableFloatStateOf(1f) }
    LaunchedEffect(invite.inviteId) {
        while (true) {
            val deadline = DuelLiveService.incomingDeadline ?: return@LaunchedEffect
            left = ((deadline - System.currentTimeMillis()) / INVITE_MILLIS).coerceIn(0f, 1f)
            delay(200)
        }
    }
    Column(Modifier.widthIn(max = 520.dp).softShadow(16.dp, RoundedCornerShape(DS.radius), 0.2f).dsCard(padding = 14.dp),
        Arrangement.spacedBy(12.dp)) {
        Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically) {
            DuelAvatar(invite.from.avatarId, invite.from.initial, size = 46.dp, ring = DuelPalette.saffron)
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(atHandle(invite.from.handle), style = sans(17, FontWeight.Bold), color = DS.ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(duelText("duel.invite.banner"), style = sans(15, FontWeight.Medium), color = DS.inkSecondary, maxLines = 2)
            }
            DuelTrophyCount(invite.from.trophies, size = 14)
        }
        DuelProgressBar(left, tint = DS.accent, track = DS.accentTint, height = 5.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Answer(duelText("friends.requests.decline"), false) { onAnswer(false) }
            Answer(duelText("friends.requests.accept"), true) { onAnswer(true) }
        }
    }
}

@Composable
private fun RowScope.Answer(title: String, accept: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(DS.radiusSmall)
    Text(title, style = sans(15, FontWeight.Bold), color = if (accept) Color.White else DS.ink, textAlign = TextAlign.Center,
        maxLines = 2, modifier = Modifier.weight(1f).clip(shape).background(if (accept) DS.accent else DS.surface)
            .border(1.5.dp, if (accept) DS.accent else DS.hairline, shape).semantics { role = Role.Button }
            .pressable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 13.dp))
}
