package com.vikstudios.bovary.ui.profile

import androidx.compose.runtime.Composable
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.ui.components.Placeholder

@Composable
fun LeagueOutcomeView(outcome: League.Outcome, onClose: () -> Unit) {
    Placeholder("League")
}
