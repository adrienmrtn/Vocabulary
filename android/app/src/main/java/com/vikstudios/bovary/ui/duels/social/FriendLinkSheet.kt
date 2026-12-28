package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCheckBadge
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.launch

/**
 * bovary-app.com/friend/<handle> opened from outside the app. The request only
 * leaves once the member says so, so that a link cannot send one for them.
 */
@Composable
fun FriendLinkSheet(handle: String) {
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<RequestFeedback?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(horizontal = 24.dp, vertical = 20.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        FriendAvatar(null, handle, 72.dp, Modifier.padding(top = 10.dp).dsPopIn(0.1f))
        Text(duelText("profile.friendLink.title", handle), style = slab(20, FontWeight.SemiBold), color = DS.ink,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        feedback?.let {
            Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }.dsPopIn(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (it.success) DSCheckBadge(size = 22.dp)
                Text(it.message, style = sans(15, FontWeight.SemiBold), color = if (it.success) DS.success else DS.danger,
                    textAlign = TextAlign.Center)
            }
        }
        if (feedback?.success == true) {
            DSPrimaryButton(duelText("common.close"), Modifier.padding(top = 8.dp)) { Nav.dismiss(Sheet.FriendLink(handle)) }
        } else {
            DSPrimaryButton(duelText("friends.request.send"), Modifier.padding(top = 8.dp), busy = sending) {
                sending = true
                scope.launch {
                    val result = requestFriend(handle)
                    if (result.success) Haptics.success() else Haptics.error()
                    feedback = result
                    sending = false
                }
            }
            DSSecondaryButton(duelText("settings.reset.alert.cancel")) { Nav.dismiss(Sheet.FriendLink(handle)) }
        }
    }
}
