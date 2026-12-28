package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelLinks
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

/** The member's code on a card, for a friend to scan. */
@Composable
fun MyFriendCodeSheet() {
    val handle = SocialService.myHandle
    LaunchedEffect(Unit) { if (handle == null) SocialService.refreshMyHandle() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp), Arrangement.spacedBy(22.dp),
        Alignment.CenterHorizontally) {
        SheetHeader(duelText("profile.qr.mine"))
        CodeCard(handle, Modifier.dsStagger(0))
        Text(duelText("profile.qr.mine.hint"), style = sans(15), color = DS.inkSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp).dsStagger(1))
        Row { CodeButton(Icons.Filled.QrCodeScanner, duelText("profile.qr.scan.title")) { Nav.present(Sheet.ScanFriendCode) } }
    }
}

/** The card of the code, the avatar across its upper edge. */
@Composable
private fun CodeCard(handle: String?, modifier: Modifier = Modifier) {
    val label = duelText("profile.qr.mine")
    val code = remember(handle) { handle?.let(DuelLinks::friendUrl)?.let(FriendCode::image) }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(top = 32.dp).dsCard(padding = 0.dp).padding(start = 24.dp, end = 24.dp, top = 44.dp, bottom = 22.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            FitText(atHandle(handle.orEmpty()), slab(20, FontWeight.ExtraBold), DS.ink, minScale = 0.7f)
            Box(Modifier.widthIn(max = 230.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                if (code == null) CircularProgressIndicator(color = DS.accent)
                else Image(code, label, Modifier.fillMaxSize().dsPopIn(), filterQuality = FilterQuality.None)
            }
            Text("Bovary", style = sans(13, FontWeight.Bold), color = DS.inkSecondary)
        }
        FriendAvatar(Avatars.mine, handle ?: "B", 64.dp, Modifier.dsPopIn(0.15f)
            .background(DS.hairline, CircleShape).padding(1.5.dp).background(DS.surface, CircleShape).padding(3.dp))
    }
}
