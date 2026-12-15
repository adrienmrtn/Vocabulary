package com.vikstudios.bovary.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.ui.onboarding.OnboardingView
import kotlinx.coroutines.delay

/** The splash plays once per launch of the process, not again when the screens are rebuilt. */
private object Launch {
    var splash by mutableStateOf(true)
}

/**
 * Shows the onboarding once, then the tabbed app. The hand-off is a soft cross-fade.
 * The splash (SplashView) covers everything at each launch, then fades out
 * as the first page of the onboarding rises.
 */
@Composable
fun RootView(onboarded: Boolean) {
    LaunchedEffect(Unit) {
        if (Launch.splash) {
            delay(SPLASH_MILLIS)
            Launch.splash = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(onboarded, transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(500)) },
            label = "root") { done ->
            if (done) MainTabs() else OnboardingView(onFinish = { Settings.hasOnboarded.value = true })
        }
        // It lifts as it fades, a little larger, as on iOS.
        AnimatedVisibility(Launch.splash, enter = EnterTransition.None,
            exit = fadeOut(tween(SPLASH_FADE_MILLIS)) + scaleOut(tween(SPLASH_FADE_MILLIS), targetScale = 1.06f)) {
            SplashView()
        }
    }
}
