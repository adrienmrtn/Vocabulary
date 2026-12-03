package com.vikstudios.bovary.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.ui.onboarding.OnboardingView

/**
 * Shows the onboarding once, then the tabbed app. The hand-off is a soft cross-fade.
 * The few test tags in the app are exposed as resource ids, for the UI tests (Maestro).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RootView(onboarded: Boolean) {
    AnimatedContent(onboarded, Modifier.semantics { testTagsAsResourceId = true },
        transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(500)) },
        label = "root") { done ->
        if (done) MainTabs() else OnboardingView(onFinish = { Settings.hasOnboarded.value = true })
    }
}
