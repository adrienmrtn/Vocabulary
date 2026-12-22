package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.FriendRequest
import com.vikstudios.bovary.data.duels.SocialError
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSEyebrow
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.launch

/**
 * Under the friends' trophies: the requests received, the member's handle, and
 * the ways to add a friend (by handle, by showing one's code, by scanning theirs).
 */
@Composable
internal fun FriendsSection(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var answering by remember { mutableStateOf(emptySet<String>()) }

    fun respond(request: FriendRequest, accept: Boolean) {
        if (request.requestId in answering) return
        if (accept) Haptics.success() else Haptics.tap()
        answering = answering + request.requestId
        scope.launch {
            try {
                SocialService.respondToRequest(request.requestId, accept)
                if (accept) DuelService.refreshLeaderboard()
            } catch (_: SocialError) {
                // The request stays there: the member can answer again.
            }
            answering = answering - request.requestId
        }
    }

    Column(modifier.animateContentSize(), Arrangement.spacedBy(10.dp)) {
        if (SocialService.pendingRequests.isNotEmpty()) RequestsCard(SocialService.pendingRequests, answering, { a, b -> respond(a, b) })
        HandleCard()
        DSPrimaryButton(duelText("friends.add.title"), icon = Icons.Filled.PersonAdd) {
            Haptics.tap()
            Nav.present(Sheet.AddFriend)
        }
        CodeActions()
    }
}

/** The handle friends type to find the member; a tap opens its editor. */
@Composable
private fun HandleCard() {
    val handle = SocialService.myHandle
    Box(Modifier.dsCard(padding = 0.dp).clip(RoundedCornerShape(DS.radius))) {
        Row(Modifier.fillMaxWidth().pressable(haptic = true) { Nav.present(Sheet.EditHandle) }
            .padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            FriendAvatar(Avatars.mine, handle ?: "B", 42.dp)
            Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                Text(duelText("friends.you"), style = sans(12, FontWeight.Bold), color = DS.inkSecondary)
                FitText(atHandle(handle ?: "…"), sans(16, FontWeight.Bold), DS.ink, minScale = 0.75f, textAlign = TextAlign.Start)
            }
            Box(Modifier.size(34.dp).background(DS.accentTint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Edit, duelText("friends.handle.edit.title"), tint = DS.accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun RequestsCard(requests: List<FriendRequest>, answering: Set<String>, respond: (FriendRequest, Boolean) -> Unit) {
    Column(Modifier.dsCard(padding = 0.dp).padding(bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), Arrangement.SpaceBetween,
            Alignment.CenterVertically) {
            DSEyebrow(duelText("friends.requests.title"), Modifier.weight(1f))
            Text(requests.size.localized(), style = sans(11, FontWeight.Bold), color = Color.White,
                modifier = Modifier.background(DS.accent, CircleShape).padding(horizontal = 7.dp, vertical = 2.dp))
        }
        requests.forEachIndexed { index, request ->
            key(request.requestId) {
                if (index > 0) Hairline(Modifier.padding(horizontal = 16.dp))
                RequestRow(request, request.requestId !in answering, respond)
            }
        }
    }
}

@Composable
private fun RequestRow(request: FriendRequest, enabled: Boolean, respond: (FriendRequest, Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically) {
        FriendAvatar(null, request.handle, 38.dp)
        Text(atHandle(request.handle), style = sans(15, FontWeight.Bold), color = DS.ink, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp))
        AnswerButton(Icons.Filled.Close, duelText("friends.requests.decline"), false, enabled) { respond(request, false) }
        AnswerButton(Icons.Filled.Check, duelText("friends.requests.accept"), true, enabled) { respond(request, true) }
    }
}

@Composable
private fun AnswerButton(icon: ImageVector, label: String, accept: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp).semantics { contentDescription = label }, enabled) {
        Box(Modifier.size(40.dp).background(if (accept) DS.accent else DS.surface, CircleShape)
            .border(1.5.dp, if (accept) DS.accent else DS.hairline, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (accept) Color.White else DS.inkSecondary, modifier = Modifier.size(18.dp))
        }
    }
}
