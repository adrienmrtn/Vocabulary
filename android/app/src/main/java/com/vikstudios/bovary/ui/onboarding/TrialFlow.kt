package com.vikstudios.bovary.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
internal fun TrialFlow(onFinish: () -> Unit, start: String = "gift") { LaunchedEffect(Unit) { onFinish() } }
