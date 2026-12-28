package com.vikstudios.bovary.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/**
 * A page of its own to ask for a rating, opened from Settings: Emma, a word on
 * why it matters to us, and the button that opens the app's page on Google
 * Play. Not Play's own prompt, as on iOS: Play may refuse to show it without
 * saying so, and the button would then seem to do nothing.
 */
@Composable
fun RateScreen() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        Haptics.page()
        Analytics.screen("rate")
    }
    ScreenFrame("Rate Bovary") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 32.dp),
            Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
            FitImage("mascot_zen", Modifier.height(230.dp).rise(0.02))
            Row(Modifier.rise(0.06), Arrangement.spacedBy(6.dp)) {
                repeat(5) { Icon(Icons.Filled.Star, null, tint = Palette.sunYellow, modifier = Modifier.size(30.dp)) }
            }
            Text(tr("Do you like Bovary?"), style = serif(30), color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.rise(0.1))
            Text(tr("If you support our project, leave us a little rating. We are a small team of language lovers, and every rating helps other curious minds find Bovary."),
                style = sans(17), color = Palette.muted, textAlign = TextAlign.Center, modifier = Modifier.rise(0.14))
            PrimaryButton("Rate Bovary", Modifier.padding(top = 10.dp).rise(0.18)) {
                Analytics.track("rating_prompt_requested", mapOf("screen" to "settings_rate"))
                context.openStorePage()
            }
        }
    }
}

/** The app's page on Google Play: in the Play app, or in the browser on a phone without it. */
private fun Context.openStorePage() {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).setPackage("com.android.vending")
    if (runCatching { startActivity(market) }.isFailure) open("https://play.google.com/store/apps/details?id=$packageName")
}
