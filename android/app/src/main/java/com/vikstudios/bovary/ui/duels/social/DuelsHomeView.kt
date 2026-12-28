package com.vikstudios.bovary.ui.duels.social

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.duels.DuelAccount
import com.vikstudios.bovary.data.duels.DuelAdvice
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelLeagueGain
import com.vikstudios.bovary.data.duels.DuelRecentMatch
import com.vikstudios.bovary.data.duels.DuelReviewEntry
import com.vikstudios.bovary.data.duels.DuelReviewStore
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.ScreenHeader
import com.vikstudios.bovary.ui.components.StatusBarScrim
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.DuelAdviceCard
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelTrophyCount
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reads the whole page again: the account first, then trophies, friends and requests. */
private suspend fun refreshDuels() {
    val signedIn = DuelAccount.ensureSignedIn()
    DuelAccount.noteAccount()
    if (!signedIn) return
    DuelService.refreshHome()
    DuelService.refreshLeaderboard()
    SocialService.refreshAll()
}

/**
 * The Duels tab: the member's league and trophies, the button that starts a
 * game, their statistics, the friends' trophies and the last games. Without
 * an account the page asks for one: trophies and games are kept on the server.
 */
@Composable
fun DuelsHomeView() {
    val scope = rememberCoroutineScope()
    val account by DuelAccount.changes.collectAsStateWithLifecycle(DuelAccount.userId)
    val playing = Nav.sheets.any { it.sheet == Sheet.DuelGame }
    val home = DuelService.home
    val scroll = rememberScrollState()
    val gain = rememberLeagueGain(playing, scroll)

    LaunchedEffect(account) { if (!playing) refreshDuels() }
    // The green dots of the friends, kept fresh while the page is on screen.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playing) {
        if (playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(15_000)
                if (DuelAccount.isSignedIn) DuelService.refreshLeaderboard()
            }
        }
    }
    // A new handle changes the friends' table too.
    LaunchedEffect(Unit) {
        snapshotFlow { SocialService.myHandle }.drop(1).collect { DuelService.refreshLeaderboard() }
    }

    Box(Modifier.fillMaxSize().background(DS.canvas)) {
        when {
            // Signed in, but the session cannot be renewed without a network.
            account == null && !DuelAccount.isBootstrapping && !Backend.isSignedOut -> DuelsFailed { scope.launch { refreshDuels() } }
            account == null && !DuelAccount.isBootstrapping -> DuelsSignIn()
            account != null && home != null -> DuelsPage(home, gain, scroll)
            account != null && DuelService.homeFailed -> DuelsFailed { scope.launch { refreshDuels() } }
            else -> DuelsLoading()
        }
    }
}

/** What this phone kept of the last duels: the answers to advise from, and the games that can be read again. */
private data class KeptDuels(val latest: List<DuelReviewEntry> = emptyList(), val matches: Set<String> = emptySet()) {
    companion object {
        fun read(recent: List<DuelRecentMatch>) =
            KeptDuels(DuelReviewStore.latest(5), recent.map { it.matchId }.filter(DuelReviewStore::has).toSet())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DuelsPage(home: DuelHome, gain: HeroGain?, scroll: ScrollState) {
    val scope = rememberCoroutineScope()
    // The answers of the last duels, kept on this phone: read again after each game.
    val gameOpen = Nav.sheets.any { it.sheet == Sheet.DuelGame || it.sheet is Sheet.DuelFriendGame }
    val kept by produceState(KeptDuels(), home.recent, gameOpen) {
        if (!gameOpen) value = withContext(Dispatchers.IO) { KeptDuels.read(home.recent) }
    }
    val advice = remember(kept) { DuelAdvice(kept.latest).takeIf { it.items.isNotEmpty() } }
    var refreshing by remember { mutableStateOf(false) }
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(refreshing, onRefresh = {
        refreshing = true
        scope.launch {
            try { refreshDuels() } finally { refreshing = false }
        }
    }, state = pull, indicator = {
        PullToRefreshDefaults.Indicator(pull, refreshing, Modifier.align(Alignment.TopCenter).statusBarsPadding(),
            containerColor = Color.White, color = DS.accent)
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).wideMargins().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            ScreenHeader("Duels") {
                Box(Modifier.heightIn(min = 36.dp).background(Color.White, CircleShape).border(1.5.dp, Palette.line, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                    DuelTrophyCount(gain?.trophies ?: home.profile.trophies, size = 14)
                }
            }
            LeagueHero(home, gain, Modifier.padding(top = 14.dp).dsStagger(0)) { Nav.push(Screen.DuelLeagues) }
            PlayBlock(Modifier.padding(top = 14.dp).dsStagger(1))
            DuelStats(home.profile, Modifier.padding(top = 24.dp).dsStagger(2))
            FriendsTrophies(home, Modifier.padding(top = 24.dp).dsStagger(3))
            FriendsSection(Modifier.padding(top = 12.dp).dsStagger(3))
            if (advice != null) {
                DuelAdviceCard(advice, "home", Modifier.padding(top = 24.dp).dsStagger(4), limit = 3,
                    note = tr("From the mistakes of your last duels."))
            }
            if (home.recent.isNotEmpty()) RecentDuels(home.recent, kept.matches, Modifier.padding(top = 24.dp).dsStagger(4))
        }
        StatusBarScrim { scroll.value }
    }
}

/**
 * Back from a game won, the gauge fills from the old total to the new one,
 * once: the service forgets the gain as soon as it is taken. Null the rest
 * of the time.
 */
@Composable
private fun rememberLeagueGain(playing: Boolean, scroll: ScrollState): HeroGain? {
    var shown by remember { mutableStateOf<HeroGain?>(null) }
    LaunchedEffect(playing) {
        shown = null
        if (playing) return@LaunchedEffect
        val gain = DuelService.takePendingLeagueGain() ?: return@LaunchedEffect
        val home = DuelService.home ?: return@LaunchedEffect
        // It must lead to the total on the page: a result that came late, or another game since, is not replayed.
        if (gain.after <= gain.before || home.profile.trophies != gain.after) return@LaunchedEffect
        scroll.scrollTo(0)
        play(home, gain) { shown = it }
        shown = null
    }
    return shown
}

private suspend fun play(home: DuelHome, gain: DuelLeagueGain, show: (HeroGain) -> Unit) {
    val delta = gain.after - gain.before
    val start = LeagueGainScript.start(home, gain)
    show(HeroGain(start.trophies, start.league, start.progress, delta))
    // The time for the game to finish closing.
    delay(750)
    for (step in LeagueGainScript.steps(home, gain)) {
        val card = HeroGain(step.trophies, step.league, step.progress, delta, chip = true)
        when (step.kind) {
            LeagueGainScript.Kind.TICK -> DuelHaptics.tick()
            LeagueGainScript.Kind.FULL -> Unit
            LeagueGainScript.Kind.PROMOTED -> {
                DuelHaptics.promotion()
                show(card.copy(pulse = true))
                delay(step.pauseMillis / 2)
            }
        }
        show(card)
        delay(if (step.kind == LeagueGainScript.Kind.PROMOTED) step.pauseMillis / 2 else step.pauseMillis)
    }
    DuelHaptics.trophyLanded()
    delay(1_800)
}
