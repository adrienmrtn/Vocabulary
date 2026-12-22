package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.DailyChallenge
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.MissedWords
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.StreakFreeze
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.openTopic
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.explore.TopicTile

private fun play(mode: GameMode) = Nav.push(Screen.Game(mode.id, mode.title))

/**
 * The Practice tab, kept short: the path of levels, the day's goal, the
 * challenge of the day, the words waiting for the member and the themes. The
 * kinds of questions (true or false, fill the gap…) come up in the path and in
 * the duels; they have no tiles of their own here.
 */
@Composable
fun PracticeView() {
    LaunchedEffect(Unit) {
        StreakFreeze.refresh()
        Progression.noteGoal()
        Lives.refresh()
    }
    TabColumn {
        ScreenHeader("Practice")

        // The path of levels comes first: it is the heart of the tab.
        SectionTitle("Your path", Modifier.rise(0.02))
        LevelHero(Modifier.rise(0.02))
        TodayCard(Modifier.rise(0.05))
        ChallengeCard(Modifier.rise(0.06))
        WaitingWordsCard(Modifier.rise(0.1))

        SectionTitle("By theme", Modifier.rise(0.14))
        ThemeGrid(Modifier.rise(0.14))
    }
}

@Composable
private fun ChallengeCard(modifier: Modifier = Modifier) {
    val done = DailyChallenge.doneToday
    PracticeFeatureCard(
        kicker = tr("1 minute · +%@ XP", "50"),
        title = tr("Challenge of the day"),
        detail = tr(if (done) "Done for today. A new one tomorrow, same time."
            else "Five rare words, one try a day. Will you get all five?"),
        art = "obj_letter",
        cta = tr(if (done) "Done" else "Take the challenge"),
        tint = Palette.coral, groundAlpha = 0.09f, done = done, modifier = modifier,
    ) { play(GameMode.DAILY) }
}

/** One card at most: the words due for review, else the ones missed. */
@Composable
private fun WaitingWordsCard(modifier: Modifier = Modifier) {
    // Worked out again after a game, a level (a sheet over this page) or a word read.
    val due = remember(UserStore.state, MissedWords.lemmas, Nav.sheets.size, Translations.language) { ReviewStore.due().size }
    if (due == 0) return MissedCard(modifier)
    PracticeFeatureCard(
        kicker = tr("Spaced review"),
        title = if (due == 1) tr("1 word to review") else tr("%@ words to review", "$due"),
        detail = tr("Recall them now, just before they slip away: that's what makes them stay."),
        art = "obj_magnifier", cta = tr("Review now"), tint = Palette.plum, modifier = modifier,
    ) { play(GameMode.REVIEW) }
}

/** The words missed lately, in games, levels and duels. */
@Composable
private fun MissedCard(modifier: Modifier = Modifier) {
    val count = MissedWords.words.size
    if (count == 0) return
    PracticeFeatureCard(
        kicker = tr("Games, levels and duels"),
        title = tr("Your missed words: %@", "$count"),
        detail = tr("Each one leaves the list the day you get it right."),
        art = "obj_lorgnette", cta = tr("Try them again"), tint = Palette.coral, modifier = modifier,
    ) { play(GameMode.MISSED) }
}

/** The themes there are words to play with, two by two. */
@Composable
private fun ThemeGrid(modifier: Modifier = Modifier) {
    val topics = remember(Translations.language) { Topic.all.filter { GameMode.canPlay(it.words) } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        topics.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { topic ->
                    val words = topic.words
                    TopicTile(topic, Modifier.weight(1f), words.size) {
                        openTopic(topic, Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
                    }
                }
                if (pair.size < 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}
