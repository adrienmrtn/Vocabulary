package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.SocialError
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSOptionState
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.launch

/** The member's own handle, the one friends type to find them. */
@Composable
fun EditHandleSheet() {
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf(SocialService.myHandle.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var refusal by remember { mutableStateOf<String?>(null) }
    var shake by remember { mutableIntStateOf(0) }

    fun save() {
        val handle = cleanHandle(draft)
        if (saving || handle.isEmpty()) return
        saving = true
        refusal = null
        scope.launch {
            try {
                SocialService.updateHandle(handle)
                Haptics.success()
                Nav.dismiss(Sheet.EditHandle)
            } catch (error: SocialError) {
                refusal = error.shown
                Haptics.error()
                shake++
            }
            saving = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp), Arrangement.spacedBy(18.dp)) {
        SheetHeader(duelText("friends.handle.edit.title"))
        Text(duelText("friends.handle.edit.subtitle"), style = sans(15), color = DS.inkSecondary)
        HandleField(draft, if (refusal == null) DSOptionState.IDLE else DSOptionState.WRONG, shake, onDone = { save() }) {
            draft = it
            refusal = null
        }
        Text(duelText("friends.handle.rules"), style = sans(12), color = DS.inkSecondary)
        refusal?.let {
            Text(it, style = sans(13, FontWeight.Medium), color = DS.danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        DSPrimaryButton(duelText("friends.handle.save"), busy = saving, enabled = cleanHandle(draft).isNotEmpty(), onClick = { save() })
    }
}
