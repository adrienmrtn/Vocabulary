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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.RootView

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
        if (savedInstanceState == null) trackNotification(intent)
    }

    /** The sign-in link brings the member back here (singleTask). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Backend.handle(intent)
        trackNotification(intent)
    }

    /** Opened from a word or the trial reminder: the analytics say which. */
    private fun trackNotification(intent: Intent?) {
        if (intent == null) return
        val id = intent.getStringExtra(Notifications.EXTRA_NOTIFICATION) ?: return
        Analytics.notificationOpened(id, intent.getStringExtra(Notifications.EXTRA_LEMMA))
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

/** The whole app, in the language chosen in it: mirrored for Arabic and Hebrew. */
@Composable
fun App() {
    val language = Translations.language
    CompositionLocalProvider(
        LocalLayoutDirection provides if (language.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        // A new language rebuilds every screen, so every text is read again.
        key(language) {
            RootView(onboarded = Settings.hasOnboarded.value)
        }
    }
}
