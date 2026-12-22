package com.vikstudios.bovary.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.billing.OfferView
import com.vikstudios.bovary.ui.duels.DuelFlowView
import com.vikstudios.bovary.ui.duels.DuelFriendFlowView
import com.vikstudios.bovary.ui.duels.DuelHistoryReview
import com.vikstudios.bovary.ui.duels.social.AddFriendSheet
import com.vikstudios.bovary.ui.duels.social.DuelLeaguePreview
import com.vikstudios.bovary.ui.duels.social.DuelLeagueRoadView
import com.vikstudios.bovary.ui.duels.social.DuelsHomeView
import com.vikstudios.bovary.ui.duels.social.EditHandleSheet
import com.vikstudios.bovary.ui.duels.social.FriendLinkSheet
import com.vikstudios.bovary.ui.duels.social.FriendProfileView
import com.vikstudios.bovary.ui.duels.social.MyFriendCodeSheet
import com.vikstudios.bovary.ui.duels.social.ScanFriendCodeSheet
import com.vikstudios.bovary.ui.explore.ReadArchiveScreen
import com.vikstudios.bovary.ui.explore.TopicsView
import com.vikstudios.bovary.ui.feed.CuriosityAnswerView
import com.vikstudios.bovary.ui.feed.ExpressionStoryView
import com.vikstudios.bovary.ui.feed.FeedSheet
import com.vikstudios.bovary.ui.feed.StoryGateSheet
import com.vikstudios.bovary.ui.feed.WordDetailView
import com.vikstudios.bovary.ui.feed.WordsView
import com.vikstudios.bovary.ui.lessons.LessonView
import com.vikstudios.bovary.ui.library.AddWordSheet
import com.vikstudios.bovary.ui.library.CollectionScreen
import com.vikstudios.bovary.ui.library.CollectionsScreen
import com.vikstudios.bovary.ui.library.FavoritesScreen
import com.vikstudios.bovary.ui.library.HistoryScreen
import com.vikstudios.bovary.ui.library.OwnWordsScreen
import com.vikstudios.bovary.ui.library.SaveToCollectionSheet
import com.vikstudios.bovary.ui.library.ThemesScreen
import com.vikstudios.bovary.ui.library.TopicScreen
import com.vikstudios.bovary.ui.practice.GameScreen
import com.vikstudios.bovary.ui.practice.GoalPickerSheet
import com.vikstudios.bovary.ui.practice.LevelPathView
import com.vikstudios.bovary.ui.practice.LevelPlayView
import com.vikstudios.bovary.ui.practice.PracticeView
import com.vikstudios.bovary.ui.profile.AppIconScreen
import com.vikstudios.bovary.ui.profile.CustomizeScreen
import com.vikstudios.bovary.ui.profile.DeleteAccountScreen
import com.vikstudios.bovary.ui.profile.LanguageScreen
import com.vikstudios.bovary.ui.profile.LeagueRulesSheet
import com.vikstudios.bovary.ui.profile.LeagueView
import com.vikstudios.bovary.ui.profile.MedalsScreen
import com.vikstudios.bovary.ui.profile.ProfileView
import com.vikstudios.bovary.ui.profile.RateScreen
import com.vikstudios.bovary.ui.profile.RemindersScreen
import com.vikstudios.bovary.ui.profile.SettingsScreen
import com.vikstudios.bovary.ui.profile.StatisticsScreen
import com.vikstudios.bovary.ui.profile.VoiceScreen

/** The tabs' names in the analytics, as on iOS. */
val tabNames = listOf("words", "topics", "practice", "duels", "profile")

/** The first screen of each tab. */
@Composable
fun TabRoot(tab: Int) {
    LaunchedEffect(tab) { Analytics.screen(tabNames.getOrElse(tab) { "tab_$tab" }) }
    when (tab) {
        0 -> WordsView()
        1 -> TopicsView()
        2 -> PracticeView()
        Nav.DUELS -> DuelsHomeView()
        else -> ProfileView()
    }
}

/**
 * A pushed screen's name in the analytics, as on iOS, for the screens that do
 * not record themselves.
 */
private fun analyticsName(screen: Screen): String? = when (screen) {
    Screen.Settings -> "settings"
    Screen.Reminders -> "reminders"
    Screen.Voices -> "voices"
    Screen.Language -> "language"
    else -> null
}

/** A screen pushed on a tab or inside a sheet. */
@Composable
fun ScreenContent(screen: Screen) {
    LaunchedEffect(screen) { analyticsName(screen)?.let { Analytics.screen(it) } }
    when (screen) {
        Screen.History -> HistoryScreen()
        Screen.HistoryTest -> HistoryScreen(startInTest = true)
        Screen.Themes -> ThemesScreen()
        Screen.Favorites -> FavoritesScreen()
        Screen.Collections -> CollectionsScreen()
        is Screen.Collection -> CollectionScreen(screen.id)
        Screen.OwnWords -> OwnWordsScreen()
        is Screen.TopicWords -> TopicScreen(screen.slug)
        is Screen.ReadArchive -> ReadArchiveScreen(screen.kind)
        is Screen.Game -> GameScreen(screen.mode, screen.title, screen.pool, screen.topic)
        Screen.Levels -> LevelPathView()
        Screen.League -> LeagueView()
        Screen.Medals -> MedalsScreen()
        Screen.Statistics -> StatisticsScreen()
        Screen.Customize -> CustomizeScreen()
        Screen.AppIcon -> AppIconScreen()
        Screen.Settings -> SettingsScreen()
        Screen.Reminders -> RemindersScreen()
        Screen.Voices -> VoiceScreen()
        Screen.Language -> LanguageScreen()
        Screen.DeleteAccount -> DeleteAccountScreen()
        Screen.Rate -> RateScreen()
        Screen.DuelLeagues -> DuelLeagueRoadView()
        is Screen.Friend -> FriendProfileView(screen.userId, screen.handle)
    }
}

/** What a sheet shows. */
@Composable
fun SheetContent(sheet: Sheet) {
    val close = { Nav.dismiss(sheet) }
    when (sheet) {
        is Sheet.WordDetail -> WordDetailView(sheet.word)
        is Sheet.SaveToCollection -> SaveToCollectionSheet(sheet.lemma)
        is Sheet.Offer -> OfferView(onContinue = close, discountFirst = sheet.discountFirst, source = sheet.source,
            pitch = sheet.pitch)
        Sheet.FeedOptions -> FeedSheet()
        Sheet.AddWord -> AddWordSheet()
        is Sheet.ExpressionStory -> ExpressionStoryView(sheet.idiom, close)
        is Sheet.LessonReader -> LessonView(sheet.lesson, close)
        is Sheet.CuriosityAnswer -> CuriosityAnswerView(sheet.curiosity, close)
        is Sheet.StoryGate -> StoryGateSheet(sheet.curiosity)
        is Sheet.LevelPlay -> LevelPlayView(sheet.level, close)
        Sheet.GoalPicker -> GoalPickerSheet()
        Sheet.LeagueRules -> LeagueRulesSheet()
        Sheet.DuelGame -> DuelFlowView(close)
        is Sheet.DuelFriendGame -> DuelFriendFlowView(sheet.entry, close)
        is Sheet.DuelReview -> DuelHistoryReview(sheet.match, close)
        is Sheet.DuelLeaguePreview -> DuelLeaguePreview(sheet.league, sheet.reached, close)
        is Sheet.FriendLink -> FriendLinkSheet(sheet.handle)
        Sheet.EditHandle -> EditHandleSheet()
        Sheet.AddFriend -> AddFriendSheet()
        Sheet.MyFriendCode -> MyFriendCodeSheet()
        Sheet.ScanFriendCode -> ScanFriendCodeSheet()
    }
}
