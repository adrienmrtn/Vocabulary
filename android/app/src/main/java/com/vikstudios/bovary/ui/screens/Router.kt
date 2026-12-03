package com.vikstudios.bovary.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.ui.Screen

/** The tabs' names in the analytics, as on iOS. */
val tabNames = listOf("words", "topics", "practice", "stats", "profile")

/** The first screen of each tab. */
@Composable
fun TabRoot(tab: Int) {
    LaunchedEffect(tab) { Analytics.screen(tabNames.getOrElse(tab) { "tab_$tab" }) }
    when (tab) {
        0 -> WordsView()
        1 -> TopicsView()
        2 -> PracticeView()
        3 -> StatsView()
        else -> ProfileView()
    }
}

/**
 * A pushed screen's name in the analytics, as on iOS. The lists record
 * themselves (`ListScreen`), and so do the themes; a game keeps the tab's name.
 */
private fun analyticsName(screen: Screen): String? = when (screen) {
    Screen.Settings -> "settings"
    Screen.Reminders -> "reminders"
    Screen.Voices -> "voices"
    Screen.AppIcon -> "app_icon"
    Screen.Widget -> "widgets"
    Screen.Language -> "language"
    else -> null
}

/** A screen pushed on a tab or inside a sheet. */
@Composable
fun ScreenContent(screen: Screen) {
    LaunchedEffect(screen) { analyticsName(screen)?.let { Analytics.screen(it) } }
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
