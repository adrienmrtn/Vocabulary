package com.vikstudios.bovary.ui.screens

import androidx.compose.runtime.Composable
import com.vikstudios.bovary.ui.Screen

/** The first screen of each tab. */
@Composable
fun TabRoot(tab: Int) {
    when (tab) {
        0 -> WordsView()
        1 -> TopicsView()
        2 -> PracticeView()
        3 -> StatsView()
        else -> ProfileView()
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
        is Screen.TopicWords -> TopicScreen(screen.slug)
        is Screen.Game -> GameScreen(screen.mode, screen.title, screen.pool, screen.topic)
        Screen.Settings -> SettingsScreen()
        Screen.Reminders -> RemindersScreen()
        Screen.Voices -> VoiceScreen()
        Screen.AppIcon -> IconScreen()
        Screen.Widget -> WidgetScreen()
        Screen.Language -> LanguageScreen()
    }
}
