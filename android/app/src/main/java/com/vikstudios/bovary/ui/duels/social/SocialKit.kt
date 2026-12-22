package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.SendRequestOutcome
import com.vikstudios.bovary.data.duels.SocialError
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSOptionState
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.duels.kit.dsOptionCard
import com.vikstudios.bovary.ui.duels.kit.dsShake
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

// The pieces shared by the friends' pages and sheets.

/** "@anna", kept from left to right inside a text in Arabic or Hebrew. */
internal fun atHandle(handle: String): String = "\u2066@$handle\u2069"

/** The friend has the app open right now. */
@Composable
internal fun OnlineDot(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(modifier.size(size).background(DS.success, CircleShape).border(maxOf(size * 0.16f, 1.5.dp), DS.surface, CircleShape))
}

/** A friend's avatar, or the first letter of their handle, with the green dot when they are here. */
@Composable
internal fun FriendAvatar(avatarId: String?, handle: String, size: Dp, modifier: Modifier = Modifier, online: Boolean = false) {
    val label = duelText("duel.friend.online")
    Box(modifier.semantics { if (online) contentDescription = label }) {
        DuelAvatar(avatarId, handle.take(1).capitals(), size = size, ring = Color.Transparent, ringWidth = 1.dp)
        if (online) OnlineDot(Modifier.align(Alignment.BottomEnd).offset(1.dp, 1.dp), size = maxOf(size * 0.24f, 12.dp))
    }
}

/** The top of a friends' sheet: its title and a round button to close it. */
@Composable
internal fun SheetHeader(title: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        FitText(title, slab(22, FontWeight.SemiBold), DS.ink, Modifier.weight(1f).semantics { heading() }, minScale = 0.75f,
            maxLines = 2, textAlign = TextAlign.Start)
        RoundIconButton(Icons.Filled.Close, duelText("common.close")) { Nav.dismiss() }
    }
}

/** The blue button of the duels with an icon before its title, or a wheel while something is on its way. */
@Composable
internal fun ActionButton(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(DS.radius)
    Box(modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.45f }) {
        Box(Modifier.matchParentSize().padding(top = 3.dp).background(Palette.blueDark, shape))
        Row(Modifier.padding(bottom = 3.dp).offset(y = if (pressed) 3.dp else 0.dp).fillMaxWidth().clip(shape).background(DS.accent)
            .clickable(interaction, ripple(), enabled && !busy, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            else if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(title, style = sans(17, FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center, maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

/** "My QR code", "Scan": a white button with its icon, two side by side. */
@Composable
internal fun RowScope.CodeButton(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.weight(1f).heightIn(min = 52.dp).dsOptionCard().clip(RoundedCornerShape(DS.radius))
        .pressable(haptic = true, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Icon(icon, null, tint = DS.ink, modifier = Modifier.size(20.dp))
        FitText(title, sans(15, FontWeight.Bold), DS.ink, Modifier.weight(1f, fill = false), minScale = 0.7f)
    }
}

/** Where a handle is typed, after its "@"; it shakes each time one is refused. */
@Composable
internal fun HandleField(
    text: String,
    state: DSOptionState,
    shake: Int,
    modifier: Modifier = Modifier,
    onDone: () -> Unit,
    onChange: (String) -> Unit,
) {
    val label = duelText("friends.handle.placeholder")
    val style = slab(20, FontWeight.SemiBold)
    Row(modifier.fillMaxWidth().dsShake(shake).dsOptionCard(state).padding(PaddingValues(16.dp)), Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically) {
        Text("@", style = style, color = DS.accent, modifier = Modifier.clearAndSetSemantics {})
        BasicTextField(text, onChange, Modifier.weight(1f).semantics { contentDescription = label },
            textStyle = style.copy(color = DS.ink), singleLine = true, cursorBrush = SolidColor(DS.accent),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions { onDone() },
            decorationBox = { field ->
                Box {
                    if (text.isEmpty()) Text(label, style = style, color = DS.inkTertiary, maxLines = 1)
                    field()
                }
            })
    }
}

/** What was typed, as the server wants it. */
internal fun cleanHandle(draft: String): String = draft.trim().replace("@", "").lowercase()

/** What came of a friend request, ready to show. */
internal data class RequestFeedback(val success: Boolean, val message: String)

/** Sends a friend request and says how it went; a success refreshes the friends' trophies. */
internal suspend fun requestFriend(handle: String): RequestFeedback = try {
    val outcome = SocialService.sendFriendRequest(handle)
    if (outcome == SendRequestOutcome.ACCEPTED) DuelService.refreshLeaderboard()
    RequestFeedback(true, duelText(
        if (outcome == SendRequestOutcome.ACCEPTED) "friends.request.autoAccepted" else "friends.request.sent"))
} catch (error: SocialError) {
    RequestFeedback(false, error.shown)
}

/** The refusal, in the member's language. */
internal val SocialError.shown: String
    get() = duelText(when (reason) {
        SocialError.Reason.NOT_SIGNED_IN -> "friends.error.notSignedIn"
        SocialError.Reason.INVALID_HANDLE -> "friends.error.invalidHandle"
        SocialError.Reason.HANDLE_TAKEN -> "friends.error.handleTaken"
        SocialError.Reason.HANDLE_NOT_ALLOWED -> "friends.error.handleNotAllowed"
        SocialError.Reason.USER_NOT_FOUND -> "friends.error.userNotFound"
        SocialError.Reason.CANNOT_ADD_SELF -> "friends.error.cannotAddSelf"
        SocialError.Reason.NOT_FRIENDS -> "friends.error.notFriends"
        SocialError.Reason.ALREADY_FRIENDS -> "friends.error.alreadyFriends"
        SocialError.Reason.REQUEST_ALREADY_SENT -> "friends.error.requestAlreadySent"
        SocialError.Reason.REQUEST_NOT_FOUND -> "friends.error.requestNotFound"
        SocialError.Reason.UNDERLYING -> "friends.error.generic"
    })
