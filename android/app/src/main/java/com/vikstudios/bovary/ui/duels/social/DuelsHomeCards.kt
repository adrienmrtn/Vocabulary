package com.vikstudios.bovary.ui.duels.social

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeaderboardEntry
import com.vikstudios.bovary.data.duels.DuelProfile
import com.vikstudios.bovary.data.duels.DuelRecentMatch
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.DuelTopic
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCountUp
import com.vikstudios.bovary.ui.duels.kit.DSEyebrow
import com.vikstudios.bovary.ui.duels.kit.DuelFriendEntry
import com.vikstudios.bovary.ui.duels.kit.DuelFriendPresenter
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyIcon
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.sans

@Composable
private fun CardTitle(key: String) = DSEyebrow(duelText(key), color = DS.inkSecondary, size = 12)

/** Bovary invites to the duel, says what the last one was about, and the button starts the next. */
@Composable
internal fun PlayBlock(modifier: Modifier = Modifier) {
    val topic = DuelTopic.current
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically) {
            FitImage("mascot_cheer", Modifier.size(56.dp))
            Column(Modifier.weight(1f).background(Palette.mist, RoundedCornerShape(16.dp)).padding(12.dp), Arrangement.spacedBy(6.dp)) {
                Text(tr("Who masters the language best? Pick a subject and challenge a reader."),
                    style = sans(14, FontWeight.SemiBold), color = Palette.ink)
                Row(Modifier.background(topic.tint, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                    Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                    FitImage(topic.art, Modifier.size(14.dp))
                    Text(tr(topic.title), style = sans(11, FontWeight.Bold), color = topic.color, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        ActionButton(duelText("duel.play"), Modifier.beating(), Icons.Filled.Bolt) {
            DuelHaptics.countdown(final = true)
            Nav.present(Sheet.DuelGame)
        }
        Text(duelText("duel.play.caption"), style = sans(13), color = DS.inkSecondary, textAlign = TextAlign.Center)
        // Honest about the opponents: when no reader is free, the app plays.
        Text(tr("When no reader is free, you play a practice opponent run by Bovary."), style = sans(12), color = DS.inkTertiary,
            textAlign = TextAlign.Center)
    }
}

/** A slow, light beat that draws the eye to the button. */
@Composable
private fun Modifier.beating(): Modifier {
    if (reducedMotion) return this
    val beat = rememberInfiniteTransition(label = "beat").animateFloat(1f, 1.015f,
        infiniteRepeatable(tween(1_100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "beat")
    return graphicsLayer {
        scaleX = beat.value
        scaleY = beat.value
    }
}

// Statistics

private val statValue get() = sans(16, FontWeight.Bold)

/** The ring of victories and their share on top; the streaks and the best total of trophies below. */
@Composable
internal fun DuelStats(profile: DuelProfile, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        CardTitle("duel.stats.title")
        Column(Modifier.dsCard(padding = 16.dp), Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                WinRateRing(profile)
                StatsSummary(profile, Modifier.weight(1f))
            }
            Hairline()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCell(Icons.Outlined.LocalFireDepartment, DuelPalette.saffron, "duel.stats.streak", profile.winStreak)
                StatCell(Icons.Outlined.Bolt, DS.accent, "duel.stats.bestStreak", profile.bestWinStreak)
                StatCell(Icons.Outlined.EmojiEvents, DuelPalette.saffron, "duel.stats.best", profile.bestTrophies)
            }
        }
    }
}

@Composable
internal fun Hairline(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(DS.hairline))

/** The share of victories in green, the rest in a pale red. */
@Composable
private fun WinRateRing(profile: DuelProfile) {
    val share = if (profile.games > 0) (profile.wins.toFloat() / profile.games).coerceIn(0f, 1f) else 0f
    val drawn = remember { Animatable(if (reducedMotion) share else 0f) }
    LaunchedEffect(share) { drawn.animateTo(share, tween(900)) }
    Box(Modifier.size(76.dp).semantics(mergeDescendants = true) {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.5.dp)) {
            val width = 7.dp.toPx()
            drawCircle(if (profile.games > 0) DS.dangerTint else DS.accentTint, style = Stroke(width))
            if (drawn.value > 0f) {
                drawArc(DS.success, -90f, 360f * drawn.value, false, Offset.Zero, Size(size.width, size.height),
                    style = Stroke(width, cap = StrokeCap.Round))
            }
        }
        Column(Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FitText(profile.winRate?.let { "$it %" } ?: "–", sans(18, FontWeight.Bold), DS.ink, minScale = 0.6f)
            FitText(duelText("duel.stats.winRate"), sans(10), DS.inkSecondary, minScale = 0.6f)
        }
    }
}

/** "12 Duels", then the bar of victories and defeats, or the invitation to play. */
@Composable
private fun StatsSummary(profile: DuelProfile, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DSCountUp(profile.games, durationMs = 700, style = sans(20, FontWeight.Bold), haptics = false)
            FitText(duelText("duel.stats.games"), sans(20, FontWeight.Bold), DS.ink, Modifier.weight(1f), minScale = 0.7f,
                textAlign = TextAlign.Start)
        }
        if (profile.games == 0) {
            Text(duelText("duel.stats.empty"), style = sans(13), color = DS.inkSecondary)
            return@Column
        }
        Row(Modifier.fillMaxWidth().height(8.dp), Arrangement.spacedBy(3.dp)) {
            if (profile.wins > 0) Box(Modifier.weight(profile.wins.toFloat()).fillMaxSize().background(DS.success, CircleShape))
            if (profile.losses > 0) Box(Modifier.weight(profile.losses.toFloat()).fillMaxSize().background(DS.danger, CircleShape))
            if (profile.wins == 0 && profile.losses == 0) Box(Modifier.fillMaxSize().background(DS.hairline, CircleShape))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Legend(DS.success, profile.wins, "duel.stats.wins")
            Legend(DS.danger, profile.losses, "duel.stats.losses")
        }
    }
}

@Composable
private fun RowScope.Legend(color: Color, value: Int, label: String) {
    Row(Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(value.localized(), style = sans(13, FontWeight.Bold), color = DS.ink)
        FitText(duelText(label), sans(12, FontWeight.Medium), DS.inkSecondary, Modifier.weight(1f, fill = false), minScale = 0.7f,
            textAlign = TextAlign.Start)
    }
}

@Composable
private fun RowScope.StatCell(icon: ImageVector, tint: Color, label: String, value: Int) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        DSCountUp(value, durationMs = 600, style = statValue, haptics = false)
        Text(duelText(label), style = sans(11), color = DS.inkSecondary, textAlign = TextAlign.Center, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
    }
}

// The friends' trophies

@Composable
internal fun FriendsTrophies(home: DuelHome, modifier: Modifier = Modifier) {
    val table = DuelService.leaderboard
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        CardTitle("duel.friends.title")
        Column(Modifier.dsCard(padding = 8.dp), Arrangement.spacedBy(4.dp)) {
            if (table.none { !it.isMe }) {
                Text(tr("Add a friend below to compare your trophies and challenge them."), style = sans(13), color = DS.inkSecondary,
                    modifier = Modifier.padding(8.dp))
            } else {
                table.forEachIndexed { index, entry -> TrophyRow(index + 1, entry, home) }
            }
        }
    }
}

/** A tap on the row opens the friend's profile, the bolt challenges them. */
@Composable
private fun TrophyRow(rank: Int, entry: DuelLeaderboardEntry, home: DuelHome) {
    val challenge = duelText("duel.friend.challenge")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (entry.isMe) DS.accentTint else Color.Transparent)
        .clickable(enabled = !entry.isMe) {
            DuelHaptics.tap()
            Nav.push(Screen.Friend(entry.userId, entry.handle))
        }.padding(horizontal = 8.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Text(rank.localized(), style = sans(14, FontWeight.Bold), color = if (rank == 1) DuelPalette.saffron else DS.inkSecondary,
            maxLines = 1, modifier = Modifier.widthIn(min = 18.dp))
        FriendAvatar(entry.avatarId, entry.handle, 36.dp, online = entry.online)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text(atHandle(entry.handle), style = sans(14, FontWeight.Bold), color = DS.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            home.leagueAt(entry.leaguePosition)?.let {
                Text(DuelFormat.leagueName(it), style = sans(12), color = DS.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DuelTrophyCount(entry.trophies, size = 14)
        if (entry.canChallenge) {
            IconButton({
                DuelHaptics.countdown(final = true)
                DuelFriendPresenter.present(DuelFriendEntry.Challenge(entry.userId, entry.handle, entry.avatarId))
            }, Modifier.size(48.dp).padding(2.dp).background(DuelPalette.saffron, CircleShape).semantics { contentDescription = challenge }) {
                Icon(Icons.Filled.Bolt, null, tint = DuelPalette.night, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// The last games

private const val RECENT_PAGE = 5

/** Five games at first, five more at each "See more"; once all are shown the button folds the list. */
@Composable
internal fun RecentDuels(matches: List<DuelRecentMatch>, kept: Set<String>, modifier: Modifier = Modifier) {
    var limit by rememberSaveable { mutableIntStateOf(RECENT_PAGE) }
    val shown = matches.take(limit)
    val more = shown.size < matches.size
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        CardTitle("duel.recent.title")
        Column(Modifier.dsCard(padding = 0.dp).padding(horizontal = 16.dp, vertical = 2.dp).animateContentSize()) {
            shown.forEachIndexed { index, match ->
                if (index > 0) Hairline()
                RecentRow(match, opens = match.matchId in kept)
            }
            if (matches.size > RECENT_PAGE) {
                Hairline()
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                    DuelHaptics.tap()
                    limit = if (more) shown.size + RECENT_PAGE else RECENT_PAGE
                }, Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                    Text(duelText(if (more) "duel.recent.more" else "duel.recent.less"), style = sans(14, FontWeight.Bold), color = DS.accent)
                    Icon(if (more) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, null, tint = DS.accent,
                        modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** `opens`: the duel was played on this phone, its questions can be read again. */
@Composable
private fun RecentRow(match: DuelRecentMatch, opens: Boolean) {
    val outcome = duelText(when {
        match.abandoned -> "duel.result.abandoned"
        match.won -> "duel.result.victory"
        else -> "duel.result.defeat"
    })
    // The member's score first, whichever way the language reads.
    val score = "\u2066${match.playerScore} – ${match.opponentScore}\u2069"
    val open = if (!opens) Modifier else Modifier.clickable(role = Role.Button) {
        DuelHaptics.tap()
        Analytics.track("duel_history_opened")
        Nav.present(Sheet.DuelReview(match))
    }
    Row(Modifier.fillMaxWidth().then(open).semantics(mergeDescendants = true) {}.padding(vertical = 10.dp), Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically) {
        FriendAvatar(match.opponent.avatarId, match.opponent.handle, 36.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text("${atHandle(match.opponent.handle)} ${match.opponent.flag}", style = sans(14, FontWeight.Bold), color = DS.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (match.abandoned) outcome else "$outcome · $score", style = sans(13, FontWeight.Bold),
                color = if (match.won) DS.success else DS.danger, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val delta = match.trophiesDelta
            Text("\u2066${if (delta > 0) "+" else ""}$delta\u2069", style = sans(14, FontWeight.Bold), color = when {
                delta > 0 -> DS.success
                delta < 0 -> DS.danger
                else -> DS.inkTertiary
            })
            DuelTrophyIcon(size = 12.dp)
        }
        if (opens) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DS.inkTertiary, modifier = Modifier.size(18.dp))
        }
    }
}
