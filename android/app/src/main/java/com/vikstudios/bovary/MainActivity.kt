package com.vikstudios.bovary

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.vikstudios.bovary.ui.Palette
import androidx.compose.ui.unit.LayoutDirection
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.duels.DuelLinkInbox
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.RootView
import com.vikstudios.bovary.ui.WordLink

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplash()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        Haptics.attach(window.decorView)
        setContent { App() }
        Backend.handle(intent)
        // Not again when the activity is only recreated (a rotation keeps the same intent).
        if (savedInstanceState == null) {
            DuelLinkInbox.take(intent?.dataString)
            trackNotification(intent)
        }
    }

    /** The sign-in link brings the member back here (singleTask). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Backend.handle(intent)
        DuelLinkInbox.take(intent.dataString)
        trackNotification(intent)
    }

    /** Opened from a word, whose lesson opens, or from the trial reminder: the analytics say which. */
    private fun trackNotification(intent: Intent?) {
        if (intent == null) return
        val id = intent.getStringExtra(Notifications.EXTRA_NOTIFICATION) ?: return
        val lemma = intent.getStringExtra(Notifications.EXTRA_LEMMA)
        Analytics.notificationOpened(id, lemma)
        if (lemma != null) WordLink.open(lemma, intent.getStringExtra(Notifications.EXTRA_LANGUAGE))
        intent.removeExtra(Notifications.EXTRA_NOTIFICATION)
    }

    /** Back at the front: the plan of words is renewed, in the language of the moment. */
    override fun onResume() {
        super.onResume()
        Notifications.scheduleWords(this)
    }

    /** The window's starting theme only shows the cream background; the real one follows. */
    private fun installSplash() = setTheme(R.style.Theme_Bovary)
}

/**
 * The whole app, in the language chosen in it: mirrored for Arabic and Hebrew.
 * Edge to edge: each screen keeps its content out of the status and navigation
 * bars; the sides are kept clear here, for a camera cutout or a navigation bar
 * on the side. The test tags are exposed as resource ids for the UI tests.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun App() {
    val language = Translations.language
    CompositionLocalProvider(
        LocalLayoutDirection provides if (language.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        Box(Modifier.fillMaxSize().background(Palette.cream).semantics { testTagsAsResourceId = true }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            // A new language rebuilds every screen, so every text is read again. The
            // onboarding keeps its place (OnboardingSession), the tabs theirs (Nav).
            key(language) {
                RootView(onboarded = Settings.hasOnboarded.value)
            }
        }
    }
}
