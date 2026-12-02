package com.vikstudios.bovary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.ui.onboarding.OnboardingView

/** The onboarding the first time, then the tabs. */
@Composable
fun RootView(onboarded: Boolean) {
    if (!onboarded) {
        OnboardingView(onFinish = { Settings.hasOnboarded.value = true })
    } else {
        Box(Modifier.fillMaxSize().background(Palette.cream), contentAlignment = Alignment.Center) {
            Text("Bovary", style = serif(32), color = Palette.ink)
        }
    }
}
