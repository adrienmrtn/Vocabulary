package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ConfirmDialog
import com.vikstudios.bovary.ui.components.FillImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.launch

/**
 * Deleting the account, step by step: what it erases, then a confirmation.
 * Without an account, it erases the data kept on this device and on our servers.
 */
@Composable
fun DeleteAccountScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // What the page speaks of stays the same once the account is gone.
    val account = rememberSaveable { Backend.hasAccount }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var done by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!done) Analytics.track("delete_account_opened", mapOf("signed_in" to account)) }

    fun erase() {
        busy = true
        scope.launch {
            try {
                if (account) Backend.deleteAccount() else Backend.deleteMyData()
                Haptics.success()
                done = true
                Analytics.track("delete_account_done", mapOf("signed_in" to account))
            } catch (error: Exception) {
                failed = !Backend.isCancellation(error)
            }
            busy = false
        }
    }

    SimpleScreen(if (account) "Delete account" else "Delete my data", 18.dp) {
        FillImage("char_emma", Modifier.align(Alignment.CenterHorizontally).size(120.dp).clip(CircleShape))
        Text(tr(if (account) "Deleting your account erases your account, your words, collections, history and progress, on this device and on our servers. It cannot be undone."
            else "You are not signed in, so there is no account to delete. You can still erase your words, history and progress, on this device and on our servers."),
            style = sans(16), color = Palette.muted)
        Text(tr("An active subscription is not cancelled by this: manage it in Google Play."), style = sans(14), color = Palette.muted)
        Group(null) {
            SettingsRow(Icons.Filled.CreditCard, "Manage subscription", RowEnd.LINK) { context.open(Subscriptions.manageUrl(context.packageName)) }
        }
        if (done) {
            Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Palette.good, modifier = Modifier.size(22.dp))
                Text(tr("Done. Everything was erased."), style = sans(16, FontWeight.SemiBold), color = Palette.good)
            }
        } else {
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(CircleShape).background(Palette.bad)
                .semantics { role = Role.Button }.pressable(enabled = !busy, haptic = true) { confirming = true }
                .heightIn(min = 54.dp).padding(horizontal = 20.dp, vertical = 10.dp),
                Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                Text(tr(if (account) "Delete my account" else "Delete my data"), style = sans(17, FontWeight.SemiBold), color = Color.White,
                    textAlign = TextAlign.Center)
            }
        }
    }
    if (confirming) {
        ConfirmDialog(if (account) "Delete account" else "Delete my data", "Delete", "This cannot be undone.", onDismiss = { confirming = false }) {
            confirming = false
            erase()
        }
    }
    if (failed) InfoDialog("Something went wrong. Please try again.") { failed = false }
}
