package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.FriendProfile
import com.vikstudios.bovary.data.duels.SocialError
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.relative
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelFriendEntry
import com.vikstudios.bovary.ui.duels.kit.DuelFriendPresenter
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelLeagueBackdrop
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsCard
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * A friend's page: who they are and whether they are here, the challenge,
 * their league and duels, and what they read this week. Removing the friend is
 * at the bottom.
 */
@Composable
fun FriendProfileView(userId: String, handle: String) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<FriendProfile?>(null) }
    var refusal by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    LaunchedEffect(userId, attempt) {
        refusal = null
        try {
            profile = DuelLiveService.friendProfile(userId)
        } catch (error: SocialError) {
            refusal = error.shown
        }
    }

    fun remove() {
        removing = true
        refusal = null
        scope.launch {
            try {
                SocialService.removeFriend(userId)
                DuelService.refreshLeaderboard()
                Haptics.tap()
                Nav.back()
            } catch (_: SocialError) {
                refusal = duelText("friends.error.generic")
            }
            removing = false
        }
    }

    ScreenFrame(atHandle(profile?.handle ?: handle)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 28.dp)) {
            val friend = profile
            if (friend != null) FriendPage(friend)
            else if (refusal == null) {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = DS.accent)
                }
            }
            refusal?.let {
                Text(it, style = sans(15, FontWeight.Medium), color = DS.danger, modifier = Modifier.padding(top = 16.dp))
                if (friend == null) DSSecondaryButton(duelText("duel.match.retry"), Modifier.padding(top = 16.dp)) { attempt++ }
            }
            if (friend != null) {
                DSSecondaryButton(duelText("friends.remove"), Modifier.padding(top = 24.dp), DS.danger, !removing) { asking = true }
            }
        }
    }
    if (asking) RemoveDialog(onDismiss = { asking = false }) {
        asking = false
        remove()
    }
}

@Composable
private fun RemoveDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Palette.cream,
    title = { Text(duelText("friends.remove.title"), style = sans(18, FontWeight.SemiBold), color = DS.ink) },
    text = { Text(duelText("friends.remove.message"), style = sans(15), color = DS.ink) },
    confirmButton = { TextButton(onConfirm) { Text(duelText("friends.remove.confirm"), color = DS.danger) } },
    dismissButton = { TextButton(onDismiss) { Text(duelText("settings.reset.alert.cancel"), color = DS.inkSecondary) } },
)

@Composable
private fun FriendPage(profile: FriendProfile) {
    Identity(profile, Modifier.padding(top = 10.dp).dsStagger(0))
    val note = languageNote(profile)
    if (profile.canChallenge) Challenge(profile, Modifier.padding(top = 12.dp).dsStagger(1))
    else if (note != null) Text(note, style = sans(13), color = DS.inkSecondary, modifier = Modifier.padding(top = 12.dp).dsStagger(1))
    DuelRecord(profile, Modifier.padding(top = 16.dp).dsStagger(2))
    Reading(profile, Modifier.padding(top = 12.dp).dsStagger(3))
}

@Composable
private fun Identity(profile: FriendProfile, modifier: Modifier = Modifier) {
    val seen = profile.lastSeenSeconds?.let { seconds ->
        relative(Instant.now().minusSeconds(maxOf(seconds, 60).toLong()).toString())?.let { duelText("friends.lastSeen", it) }
    }
    val presence = if (profile.online) duelText("duel.friend.online") else seen
    Row(modifier.dsCard(padding = 16.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        FriendAvatar(profile.avatarId, profile.handle, 80.dp, Modifier.dsPopIn(0.1f), online = profile.online)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            FitText(atHandle(profile.handle), slab(20, FontWeight.ExtraBold), DS.ink, minScale = 0.7f, textAlign = TextAlign.Start)
            if (presence != null) {
                Text(presence, style = sans(13, FontWeight.Bold), color = if (profile.online) DS.success else DS.inkSecondary, maxLines = 2)
            }
        }
    }
}

/** A friendly duel needs both players in the same language: the questions are the same. */
private fun languageNote(profile: FriendProfile): String? {
    val code = profile.lang?.takeIf { it != Translations.language.code } ?: return null
    val name = Locale.forLanguageTag(code).getDisplayName(Translations.language.locale).ifEmpty { code }
    return tr("Duels between friends are played in one language. @%@ plays in %@.", profile.handle, name)
}

/** A friendly duel, without trophies. The friend has fifteen seconds to join. */
@Composable
private fun Challenge(profile: FriendProfile, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        ActionButton(duelText("duel.friend.challenge"), icon = Icons.Filled.Bolt) {
            DuelHaptics.countdown(final = true)
            DuelFriendPresenter.present(DuelFriendEntry.Challenge(profile.userId, profile.handle, profile.avatarId))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (profile.online) OnlineDot(size = 10.dp)
            Text(duelText(if (profile.online) "duel.friend.online" else "duel.friend.offline"), style = sans(13), color = DS.inkSecondary)
        }
    }
}

/** Their league and trophies, then their duels and those between the two friends. */
@Composable
private fun DuelRecord(profile: FriendProfile, modifier: Modifier = Modifier) {
    val league = DuelService.home?.leagueAt(profile.leaguePosition)
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(DS.radius)).heightIn(min = 96.dp).semantics(mergeDescendants = true) {}) {
            DuelLeagueBackdrop(league, Modifier.matchParentSize(), thumb = true)
            Box(Modifier.matchParentSize().background(DS.ink.copy(alpha = 0.45f)))
            Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Text(duelText("tab.duels").capitals(), style = sans(12, FontWeight.Bold).tracked(0.8), color = Color.White)
                    FitText(if (league != null) DuelFormat.leagueName(league) else duelText("duel.league.position", profile.leaguePosition),
                        slab(20, FontWeight.ExtraBold), Color.White, minScale = 0.6f, textAlign = TextAlign.Start)
                }
                DuelTrophyCount(profile.trophies, size = 20, color = Color.White)
            }
        }
        Column(Modifier.dsCard(padding = 0.dp).padding(horizontal = 16.dp, vertical = 2.dp)) {
            RecordRow("duel.stats.games", profile.duelGames.localized())
            Hairline()
            RecordRow("duel.stats.wins", profile.duelWins.localized())
            Hairline()
            RecordRow("duel.stats.best", profile.bestTrophies.localized())
            if (profile.friendlyPlayed > 0) {
                Hairline()
                RecordRow("duel.friend.headToHead", "\u2066${profile.friendlyWon} – ${profile.friendlyLost}\u2069")
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 11.dp), Arrangement.spacedBy(8.dp)) {
        Text(duelText(label), style = sans(15), color = DS.inkSecondary, modifier = Modifier.weight(1f))
        Text(value, style = sans(15, FontWeight.Bold), color = DS.ink)
    }
}

/** What they read: the streak, this week's points, every word read. */
@Composable
private fun Reading(profile: FriendProfile, modifier: Modifier = Modifier) {
    val points = if (profile.weekKey == League.weekKey()) profile.weekPoints else 0
    Row(modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) {
        Figure(Icons.Filled.LocalFireDepartment, DS.warm, profile.streak, duelText("friends.stats.streak"))
        Figure(Icons.Filled.Star, DS.accent, points, tr("Points this week"))
        Figure(Icons.AutoMirrored.Filled.MenuBook, DS.success, profile.wordsRead, tr("Words read"))
    }
}

@Composable
private fun RowScope.Figure(icon: ImageVector, tint: Color, value: Int, label: String) {
    Column(Modifier.weight(1f).fillMaxHeight().dsCard(padding = 0.dp).semantics(mergeDescendants = true) {}
        .padding(horizontal = 6.dp, vertical = 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        // Not `FitText`: the row asks its cells for their own height.
        Text(value.localized(), style = slab(20, FontWeight.ExtraBold), color = DS.ink, maxLines = 1)
        Text(label, style = sans(11), color = DS.inkSecondary, textAlign = TextAlign.Center)
    }
}
