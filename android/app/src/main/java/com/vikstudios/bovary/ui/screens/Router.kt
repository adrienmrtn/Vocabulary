package com.vikstudios.bovary.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.serif

/** The first screen of each tab. */
@Composable
fun TabRoot(tab: Int) {
    when (tab) {
        0 -> WordsView()
        1 -> Pending("Topics")
        2 -> Pending("Practice")
        3 -> Pending("Stats")
        else -> Pending("Profile")
    }
}

/** A screen pushed on a tab or inside a sheet. */
@Composable
fun ScreenContent(screen: Screen) {
    when (screen) {
        Screen.History -> HistoryScreen()
        Screen.Themes -> ThemesScreen()
        Screen.Favorites -> FavoritesScreen()
        Screen.Collections -> CollectionsScreen()
        is Screen.Collection -> CollectionScreen(screen.id)
        Screen.OwnWords -> OwnWordsScreen()
        else -> ScreenFrame("") { Pending("") }
    }
}

/** Filled in the next step. */
@Composable
private fun Pending(title: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(tr(title), style = serif(28), color = Palette.ink)
    }
}
