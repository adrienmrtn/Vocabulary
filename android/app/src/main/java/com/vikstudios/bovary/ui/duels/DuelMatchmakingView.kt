package com.vikstudios.bovary.ui.duels

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelError
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelLeague
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.DuelTopic
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelAvatar
import com.vikstudios.bovary.ui.duels.kit.DuelFacingPage
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelSearchRadar
import com.vikstudios.bovary.ui.duels.kit.DuelVersusBadge
import com.vikstudios.bovary.ui.duels.kit.DuelVersusCard
import com.vikstudios.bovary.ui.duels.kit.DuelVersusLabels
import com.vikstudios.bovary.ui.duels.kit.DuelWaitingDots
import com.vikstudios.bovary.ui.duels.kit.RoundIconButton
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.duels.kit.dsStagger
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/** The search for an opponent, then 3, 2, 1. It can be cancelled as long as the game is not created. */
class DuelMatchmaker(private val scope: CoroutineScope, private val onReady: (DuelMatch) -> Unit) {
    enum class Step { SEARCHING, FOUND, FAILED }

    var step by mutableStateOf(Step.SEARCHING)
        private set
    var match by mutableStateOf<DuelMatch?>(null)
        private set
    var canCancel by mutableStateOf(true)
        private set
    var shuffleAvatar by mutableStateOf<String?>(null)
        private set
    var countdown by mutableStateOf<Int?>(null)
        private set

    fun search() {
        step = Step.SEARCHING
        match = null
        countdown = null
        canCancel = true
        scope.launch { run() }
    }

    private suspend fun run() {
        val avatars = Avatars.all
        // The profiles roll by until the opponent is known.
        val shuffler = scope.launch {
            while (true) {
                shuffleAvatar = avatars.random()
                DuelHaptics.tick()
                delay(120)
            }
        }
        val fetched = try {
            // As long as the game does not exist on the server, cancelling costs nothing.
            delay(Random.nextLong(2_200, 4_200))
            canCancel = false
            // Bounded: a request that never returns must not leave the member in front of an
            // endless search with no way out.
            withTimeoutOrNull(12_000) { DuelService.startMatch() }
        } catch (_: DuelError) {
            null
        } finally {
            shuffler.cancel()
        }
        if (fetched == null) {
            step = Step.FAILED
            DuelHaptics.wrong()
            return
        }
        // The game's pictures are fetched while the opponent is introduced.
        DuelPictures.prefetch(fetched.allQuestions.mapNotNull { it.imageUrl })
        match = fetched
        step = Step.FOUND
        DuelHaptics.opponentFound()
        delay(1_700)
        for (value in 3 downTo 1) {
            countdown = value
            DuelHaptics.countdown(final = false)
            delay(800)
        }
        DuelHaptics.countdown(final = true)
        onReady(fetched)
    }
}

/** The search on screen: the profiles roll by, the opponent drawn by the server lands, then 3, 2, 1. */
@Composable
fun DuelMatchmakingView(search: DuelMatchmaker, player: DuelPlayerIdentity, league: DuelLeague?, onCancel: () -> Unit) {
    val found = search.step == DuelMatchmaker.Step.FOUND
    val failed = search.step == DuelMatchmaker.Step.FAILED
    val canClose = search.canCancel || failed
    // Once the game exists, leaving it would be a defeat: the system back waits for the game's own question.
    BackHandler { if (canClose) onCancel() }
    val scale by animateFloatAsState(if (found) 1.12f else 1f, spring(0.6f, 200f), label = "versus")
    DuelFacingPage(
        header = {
            Box(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp).heightIn(min = 48.dp)) {
                LeagueAndTopic(league, Modifier.align(Alignment.Center).padding(horizontal = 56.dp))
                androidx.compose.animation.AnimatedVisibility(canClose, enter = fadeIn(), exit = fadeOut()) {
                    RoundIconButton(Icons.Filled.Close, duelText("common.close"), onClick = onCancel)
                }
            }
        },
        opponent = { OpponentSlot(search, it, Modifier.dsStagger(0, lift = (-40).dp)) },
        badge = { DuelVersusBadge(Modifier.scale(scale), search.countdown, counting = true) },
        player = {
            DuelVersusCard(player.avatarId, player.initial, player.handle, Modifier.dsStagger(0, lift = 40.dp),
                trophies = player.trophies, size = it)
        },
        footer = {
            Box(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).heightIn(min = 40.dp), Alignment.Center) {
                if (failed) {
                    DSPrimaryButton(duelText("duel.match.retry")) {
                        DuelHaptics.tap()
                        search.search()
                    }
                } else {
                    Text(duelText(if (found) "duel.match.found" else "duel.match.hint"), style = sans(13, FontWeight.SemiBold),
                        color = if (found) DS.accent else DS.inkSecondary, textAlign = TextAlign.Center)
                }
            }
        },
    )
}

/** The league the game is played in, and the subject picked for it. */
@Composable
private fun LeagueAndTopic(league: DuelLeague?, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        if (league != null) {
            FitText(DuelFormat.leagueName(league).capitals(), sans(12, FontWeight.Bold).tracked(1), Color.White, minScale = 0.7f)
        }
        val topic = DuelTopic.current
        Row(Modifier.background(Color.White, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
            Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
            FitImage(topic.art, Modifier.size(16.dp))
            FitText(tr(topic.title), sans(12, FontWeight.Bold), topic.color, minScale = 0.7f)
        }
    }
}

/** The opponent's place: profiles rolling by in the radar, then the one drawn by the server. */
@Composable
private fun OpponentSlot(search: DuelMatchmaker, avatar: Dp, modifier: Modifier = Modifier) {
    val opponent = search.match?.opponent
    val failed = search.step == DuelMatchmaker.Step.FAILED
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        // Room for the waves around the avatar.
        Box(Modifier.heightIn(min = avatar * 1.44f), Alignment.Center) {
            if (search.step == DuelMatchmaker.Step.SEARCHING) DuelSearchRadar(color = Color.White, size = avatar)
            if (opponent != null) {
                DuelAvatar(opponent.avatarId, opponent.initial, Modifier.dsPopIn(), size = avatar, ring = DuelPalette.saffron,
                    ringWidth = 4.dp)
            } else {
                DuelAvatar(search.shuffleAvatar, "?", Modifier.blur(if (failed) 6.dp else 1.5.dp).alpha(if (failed) 0.4f else 0.9f),
                    size = avatar, ring = DS.surface, ringWidth = 4.dp)
            }
        }
        if (opponent != null) {
            DuelVersusLabels(opponent.handle, Modifier.dsStagger(0, lift = (-14).dp), opponent.flag, opponent.trophies,
                onSky = true)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(duelText(if (failed) "duel.match.failed.title" else "duel.match.searching"), style = slab(20),
                    color = Color.White, textAlign = TextAlign.Center)
                Text(duelText(if (failed) "duel.match.failed.body" else "duel.match.searching.body"),
                    style = sans(15, FontWeight.Medium), color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
                if (!failed) {
                    Spacer(Modifier.size(2.dp))
                    DuelWaitingDots(color = Color.White)
                }
            }
        }
    }
}
