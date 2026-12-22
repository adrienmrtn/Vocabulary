package com.vikstudios.bovary.ui.duels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.duels.DuelFriendStart
import com.vikstudios.bovary.data.duels.DuelInviteError
import com.vikstudios.bovary.data.duels.DuelInviteOutcome
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.data.duels.DuelOpponent
import com.vikstudios.bovary.data.duels.DuelReviewStore
import com.vikstudios.bovary.data.duels.DuelSentInvite
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.data.duels.duelScope
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.DuelFriendEntry
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import com.vikstudios.bovary.ui.duels.kit.DuelPalette
import com.vikstudios.bovary.ui.duels.kit.DuelPulseRings
import com.vikstudios.bovary.ui.duels.kit.DuelVersusBadge
import com.vikstudios.bovary.ui.duels.kit.DuelVersusCard
import com.vikstudios.bovary.ui.duels.kit.DuelWaitingDots
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.tracked
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil

/** Before the game: a challenge waiting for its answer, one that failed, or 3, 2, 1. */
private enum class LobbyStep { WAITING, FAILED, COUNTDOWN }

private sealed interface FriendStage {
    data object Lobby : FriendStage
    class Playing(val game: DuelGameModel) : FriendStage
    class Result(val summary: DuelSummary) : FriendStage
}

/** A duel between friends, from the challenge to the result, and its rematches. */
private class DuelFriendFlow(private val entry: DuelFriendEntry) : DuelSession() {
    var stage by mutableStateOf<FriendStage>(FriendStage.Lobby)
        private set
    var step by mutableStateOf(LobbyStep.WAITING)
        private set
    var me by mutableStateOf<DuelOpponent?>(null)
        private set
    var friend by mutableStateOf<DuelOpponent?>(null)
        private set
    var friendOnline by mutableStateOf(false)
        private set

    /** The friend challenged; null when an invitation was accepted. */
    var target by mutableStateOf(entry as? DuelFriendEntry.Challenge)
        private set
    var deadline by mutableStateOf<Long?>(null)
        private set
    var failureKey by mutableStateOf("duel.friend.noAnswer")
        private set
    var countdown by mutableStateOf<Int?>(null)
        private set

    private var inviteId: String? = null
    private var run: Job? = null

    val player: DuelPlayerIdentity
        get() = DuelPlayerIdentity(me?.handle ?: DuelService.home?.handle ?: SocialService.myHandle.orEmpty(), me?.avatarId,
            me?.trophies ?: DuelService.home?.profile?.trophies ?: 0)

    override fun onShown() {
        if (run != null) return
        setBusy(true)
        run = scope.launch {
            when (entry) {
                is DuelFriendEntry.Incoming -> begin(entry.start)
                is DuelFriendEntry.Challenge -> challenge(entry)
            }
        }
    }

    /** Neither an invitation nor a game is left behind when the screen closes. */
    override fun close() {
        super.close()
        (stage as? FriendStage.Playing)?.let { leave(it.game.match.matchId) }
        inviteId?.let { cancelInvite(it) }
        setBusy(false)
    }

    /**
     * Busy as long as a challenge waits or a game is played; on the result the member can be
     * challenged again (which is what allows the rematch), and the server is told at once.
     */
    private fun setBusy(busy: Boolean) {
        DuelLiveService.isInFriendDuel = busy
        if (!busy) DuelLiveService.pingNow()
    }

    private fun leave(matchId: String) {
        duelScope.launch { runCatching { DuelLiveService.leave(matchId) } }
    }

    private fun cancelInvite(id: String) {
        duelScope.launch { runCatching { DuelLiveService.cancelInvite(id) } }
    }

    private suspend fun challenge(who: DuelFriendEntry.Challenge) {
        // The sending goes to its end even if the screen closes meanwhile: the invitation
        // created on the server can then be cancelled, instead of waiting for nobody.
        val sending = duelScope.async { runCatching { DuelLiveService.invite(who.userId) } }
        val sent: DuelSentInvite = try {
            sending.await()
        } catch (error: CancellationException) {
            duelScope.launch { sending.await().getOrNull()?.let { cancelInvite(it.inviteId) } }
            throw error
        }.getOrElse { error ->
            return fail(when (error) {
                is DuelInviteError.FriendBusy -> "duel.friend.busy"
                is DuelInviteError.FriendUnavailable -> "duel.friend.unavailable"
                else -> "duel.friend.failed"
            })
        }
        me = sent.me
        friend = sent.friend
        friendOnline = sent.online
        inviteId = sent.inviteId
        val expires = duelNow() + sent.expiresInMs
        deadline = expires
        val start = answer(sent.inviteId, expires) ?: return
        inviteId = null
        begin(start)
    }

    /** Asks the server every second until the friend answers; null once the failure is shown. */
    private suspend fun answer(id: String, expires: Long): DuelFriendStart? {
        while (true) {
            delay(900)
            val outcome: DuelInviteOutcome? = runCatching { DuelLiveService.inviteStatus(id) }.getOrNull()
            coroutineContext.ensureActive()
            val key = when (outcome?.status) {
                null -> if (duelNow() > expires + 8_000) "duel.friend.noAnswer" else continue
                "pending" -> continue
                "accepted" -> return outcome.match ?: continue
                "declined" -> "duel.friend.declined"
                "busy" -> "duel.friend.busy"
                else -> "duel.friend.noAnswer"
            }
            fail(key)
            return null
        }
    }

    private fun fail(key: String) {
        inviteId = null
        failureKey = key
        step = LobbyStep.FAILED
        DuelHaptics.wrong()
        setBusy(false)
    }

    /** The game is created: both players start it at the same moment. */
    private suspend fun begin(start: DuelFriendStart) {
        val startsAt = duelNow() + start.startsInMs.coerceAtLeast(0)
        me = start.me
        friend = start.opponent
        DuelPictures.prefetch(start.match.allQuestions.mapNotNull { it.imageUrl })
        step = LobbyStep.COUNTDOWN
        DuelHaptics.opponentFound()
        for (value in 3 downTo 1) {
            delay(startsAt - value * 1_000 - duelNow())
            if (startsAt - duelNow() > (value - 1) * 1_000) {
                countdown = value
                DuelHaptics.countdown(final = false)
            }
        }
        delay(startsAt - duelNow())
        DuelHaptics.countdown(final = true)
        val game = DuelLiveGame(start.match, startsAt)
        stage = FriendStage.Playing(game)
        game.run()
        finish(game.summary)
    }

    /** Leaving in the middle of a game: lost for the member; the friend ends it alone. */
    fun abandon() {
        val game = (stage as? FriendStage.Playing)?.game ?: return
        run?.cancel()
        leave(game.match.matchId)
        finish(game.abandonedSummary)
    }

    private fun finish(summary: DuelSummary) {
        DuelReviewStore.save(summary.match.matchId, summary.review)
        stage = FriendStage.Result(summary)
        setBusy(false)
    }

    /** A new challenge to the same friend. False when the server did not say who they are. */
    fun rematch(): Boolean {
        val opponent = (stage as? FriendStage.Result)?.summary?.match?.opponent ?: return false
        val again = DuelFriendEntry.Challenge(opponent.userId ?: return false, opponent.handle, opponent.avatarId)
        target = again
        deadline = null
        countdown = null
        friendOnline = false
        step = LobbyStep.WAITING
        stage = FriendStage.Lobby
        setBusy(true)
        run = scope.launch { challenge(again) }
        return true
    }
}

/**
 * A duel between friends over the whole screen: the answer to a challenge
 * (fifteen seconds), the countdown both share, the live game, then the
 * result. No trophies at stake.
 */
@Composable
fun DuelFriendFlowView(entry: DuelFriendEntry, onClose: () -> Unit) {
    val flow = rememberDuelSession(entry) { DuelFriendFlow(entry) }
    DuelStages(flow.stage, isGame = { it is FriendStage.Playing }) { stage ->
        when (stage) {
            FriendStage.Lobby -> Lobby(flow, onClose)
            is FriendStage.Playing -> DuelGameView(stage.game, flow.player, onAbandon = flow::abandon)
            is FriendStage.Result -> DuelResultView(stage.summary, flow.player, DuelService.home, result = null, resultFailed = false,
                onRetrySend = {}, onPlayAgain = { if (!flow.rematch()) onClose() }, onDone = onClose)
        }
    }
}

@Composable
private fun Lobby(flow: DuelFriendFlow, onClose: () -> Unit) {
    val waiting = flow.step == LobbyStep.WAITING
    // The countdown runs for both players: leaving is asked for in the game.
    BackHandler(enabled = flow.step == LobbyStep.COUNTDOWN) {}
    val handle = flow.friend?.handle ?: flow.target?.handle.orEmpty()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(duelText("duel.friend.title").capitals(), style = sans(12, FontWeight.Bold).tracked(1.2), color = DS.accent,
            textAlign = TextAlign.Center, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp).semantics { heading() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), Arrangement.Center,
            Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.TopCenter) {
                // The challenge has left: waves around the friend until they answer.
                if (waiting && flow.target != null) DuelPulseRings(Modifier.size(104.dp))
                DuelVersusCard(flow.friend?.avatarId ?: flow.target?.avatarId, handle.initial(), handle,
                    trophies = flow.friend?.trophies, ring = DuelPalette.saffron, online = flow.friendOnline && waiting)
            }
            Badge(flow, Modifier.padding(vertical = 26.dp))
            val player = flow.player
            DuelVersusCard(player.avatarId, player.initial, player.handle, trophies = flow.me?.trophies)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).heightIn(min = 40.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            when (flow.step) {
                LobbyStep.WAITING -> if (flow.target != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(duelText("duel.game.waiting", handle), style = sans(15, FontWeight.SemiBold), color = DS.inkSecondary,
                            textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
                        DuelWaitingDots(color = DS.inkSecondary, size = 5.dp)
                    }
                    DSSecondaryButton(duelText("duel.friend.cancel"), onClick = onClose)
                }
                LobbyStep.FAILED -> {
                    Text(duelText(flow.failureKey, handle), style = sans(17, FontWeight.SemiBold), color = DS.ink,
                        textAlign = TextAlign.Center)
                    DSPrimaryButton(duelText("common.close")) {
                        DuelHaptics.tap()
                        onClose()
                    }
                }
                LobbyStep.COUNTDOWN -> Text(duelText("duel.friend.ready"), style = sans(15, FontWeight.Bold), color = DS.accent,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

private fun String.initial() = take(1).uppercase(Translations.language.locale)

/** The disc in the middle: the seconds the friend has left to answer, then 3, 2, 1. */
@Composable
private fun Badge(flow: DuelFriendFlow, modifier: Modifier) {
    val deadline = flow.deadline.takeIf { flow.step == LobbyStep.WAITING }
    if (deadline == null) {
        DuelVersusBadge(modifier.scale(if (flow.step == LobbyStep.COUNTDOWN) 1.12f else 1f), flow.countdown, counting = true,
            muted = flow.step == LobbyStep.FAILED)
        return
    }
    var now by remember { mutableLongStateOf(duelNow()) }
    LaunchedEffect(deadline) {
        while (true) {
            now = duelNow()
            delay(250)
        }
    }
    DuelVersusBadge(modifier, ceil((deadline - now) / 1000.0).toInt().coerceAtLeast(0))
}
