package com.vikstudios.bovary.ui.duels.social

import androidx.compose.runtime.Composable
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.ui.components.Placeholder

@Composable
fun DuelLeaguePreview(league: DuelLeague, reached: Boolean, onClose: () -> Unit) {
    Placeholder("League")
}
