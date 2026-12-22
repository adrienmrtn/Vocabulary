package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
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
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.ImageRow
import com.vikstudios.bovary.ui.components.LockBadge
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.SectionTitle
import com.vikstudios.bovary.ui.components.TabColumn
import com.vikstudios.bovary.ui.components.openTopic
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans

private fun play(mode: GameMode) = Nav.push(Screen.Game(mode.id, mode.title))

/**
 * The Practice tab: the path of levels, the day's goal and streak, the
 * challenge of the day, the words to review, the exercises, the games and the
 * themes. Everything on it adds to the daily goal.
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
        ReviewCard(Modifier.rise(0.14))

        SectionTitle("Exercises", Modifier.rise(0.16))
        TwoByTwo(GameMode.playableExercises, Modifier.rise(0.16)) { mode, modifier -> ExerciseTile(mode, modifier) { play(mode) } }
        MissedCard(Modifier.rise(0.17))

        SectionTitle("Against the clock", Modifier.rise(0.18))
        TwoByTwo(listOf(GameMode.WARMUP, GameMode.SPRINT, GameMode.RUSH, GameMode.SHUFFLE), Modifier.rise(0.18)) { mode, modifier ->
            GameTile(mode, modifier) { play(mode) }
        }

        SectionTitle("By theme", Modifier.rise(0.22))
        ThemeStrip(Modifier.rise(0.22))
        RankCard(Modifier.rise(0.26))
        ImageRow("Your history", "obj_openbook", Modifier.rise(0.28)) { Nav.push(Screen.History) }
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

@Composable
private fun ReviewCard(modifier: Modifier = Modifier) {
    // Worked out again after a game, a level (a sheet over this page) or a word read.
    val due = remember(UserStore.state, MissedWords.lemmas, Nav.sheets.size, Translations.language) { ReviewStore.due().size }
    if (due > 0) {
        PracticeFeatureCard(
            kicker = tr("Spaced review"),
            title = tr("%@ words to review", "$due"),
            detail = tr("Recall them now, just before they slip away: that's what makes them stay."),
            art = "obj_magnifier", cta = tr("Review now"), tint = Palette.plum, modifier = modifier,
        ) { play(GameMode.REVIEW) }
    } else {
        PracticeFeatureCard(
            kicker = tr("Spaced review"),
            title = tr("All caught up"),
            detail = tr("%@ words well anchored. Each word you read comes back here the next day.", "${ReviewStore.anchored}"),
            art = "obj_magnifier", cta = tr("See your words"), tint = Palette.plum, done = true, modifier = modifier,
        ) { Nav.push(Screen.History) }
    }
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

/** Tiles two by two; an odd one out keeps its half of the row. */
@Composable
private fun TwoByTwo(modes: List<GameMode>, modifier: Modifier = Modifier, tile: @Composable (GameMode, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        modes.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { tile(it, Modifier.weight(1f)) }
                if (pair.size < 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** The themes there are words to play with, side by side, past the margins of the page. */
@Composable
private fun ThemeStrip(modifier: Modifier = Modifier) {
    val topics = remember(Translations.language) { Topic.all.filter { GameMode.canPlay(it.words) } }
    LazyRow(modifier.layout { measurable, constraints ->
        val side = 20.dp.roundToPx()
        val wide = constraints.maxWidth + 2 * side
        val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-side, 0) }
    }, contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(topics, key = { it.slug }) { topic ->
            val words = topic.words
            Box(Modifier.width(140.dp).clip(RoundedCornerShape(22.dp)).background(Palette.mist).pressable {
                openTopic(topic, Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
            }) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitImage(topic.art, Modifier.fillMaxWidth().height(84.dp))
                    FitText(tr(topic.name), sans(16, FontWeight.Bold), Palette.ink, minScale = 0.7f, textAlign = TextAlign.Start)
                    FitText(tr("%@ words", "${words.size}"), sans(12, FontWeight.Medium), Palette.muted, minScale = 0.7f,
                        textAlign = TextAlign.Start)
                }
                if (topic.isLocked(Subscriptions.isPremium)) LockBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
        }
    }
}
