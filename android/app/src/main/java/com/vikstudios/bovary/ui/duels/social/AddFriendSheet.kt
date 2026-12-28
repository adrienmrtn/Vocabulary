package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCheckBadge
import com.vikstudios.bovary.ui.duels.kit.DSOptionState
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A friend request by handle, or the two ways that need no typing: showing one's code, scanning the friend's. */
@Composable
fun AddFriendSheet() {
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<RequestFeedback?>(null) }
    var shake by remember { mutableIntStateOf(0) }

    fun add() {
        val handle = cleanHandle(draft)
        if (sending || handle.isEmpty()) return
        sending = true
        feedback = null
        scope.launch {
            val result = requestFriend(handle)
            feedback = result
            sending = false
            if (result.success) {
                Haptics.success()
                delay(900)
                Nav.dismiss(Sheet.AddFriend)
            } else {
                Haptics.error()
                shake++
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp), Arrangement.spacedBy(18.dp)) {
        SheetHeader(duelText("friends.add.title"))
        Text(duelText("friends.add.requestSubtitle"), style = sans(15), color = DS.inkSecondary)
        val state = when (feedback?.success) {
            true -> DSOptionState.CORRECT
            false -> DSOptionState.WRONG
            null -> DSOptionState.IDLE
        }
        HandleField(draft, state, shake, onDone = { add() }) {
            draft = it
            feedback = null
        }
        feedback?.let {
            Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }.dsPopIn(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (it.success) DSCheckBadge(size = 22.dp)
                Text(it.message, style = sans(13, if (it.success) FontWeight.Bold else FontWeight.Medium),
                    color = if (it.success) DS.success else DS.danger)
            }
        }
        CodeActions()
        DSPrimaryButton(duelText("friends.request.send"), busy = sending,
            enabled = cleanHandle(draft).isNotEmpty() && feedback?.success != true, onClick = { add() })
    }
}

/** "My QR code" and "Scan". */
@Composable
internal fun CodeActions() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CodeButton(Icons.Filled.QrCode2, duelText("profile.qr.mine")) { Nav.present(Sheet.MyFriendCode) }
        CodeButton(Icons.Filled.QrCodeScanner, duelText("profile.qr.scan")) { Nav.present(Sheet.ScanFriendCode) }
    }
}
