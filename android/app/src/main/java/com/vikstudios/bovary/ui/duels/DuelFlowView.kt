package com.vikstudios.bovary.ui.duels

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelError
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelResult
import com.vikstudios.bovary.data.duels.DuelReviewStore
import com.vikstudios.bovary.data.duels.DuelService
import com.vikstudios.bovary.data.duels.SocialService
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DuelHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A step of a ranked duel, with what its screen shows. */
private sealed interface DuelStage {
    data object Subject : DuelStage
    class Matchmaking(val search: DuelMatchmaker) : DuelStage
    class Playing(val game: DuelGameModel) : DuelStage
    class Result(val summary: DuelSummary) : DuelStage
}

/** A session of ranked duels: the subject, the search, the game, its result, and again. */
private class DuelFlow : DuelSession() {
    var stage by mutableStateOf<DuelStage>(DuelStage.Subject)
        private set
    var result by mutableStateOf<DuelResult?>(null)
        private set
    var resultFailed by mutableStateOf(false)
        private set

    /** The page as it was when the game started: the result moves on from it. */
    var homeAtStart: DuelHome? = null
        private set
    private var playing: Job? = null
    private var leftAppAt: Long? = null

    val player: DuelPlayerIdentity
        get() = DuelPlayerIdentity(DuelService.home?.handle ?: SocialService.myHandle.orEmpty(), Avatars.mine,
            DuelService.home?.profile?.trophies ?: 0)

    override fun onShown() {
        DuelService.isPlaying = true
    }

    override fun close() {
        super.close()
        DuelService.isPlaying = false
        DuelService.refreshAfterGame()
    }

    fun search() {
        result = null
        resultFailed = false
        stage = DuelStage.Matchmaking(DuelMatchmaker(scope, ::start).also { it.search() })
    }

    private fun start(match: DuelMatch) {
        homeAtStart = DuelService.home
        val game = DuelGameModel(match)
        stage = DuelStage.Playing(game)
        playing = scope.launch {
            game.run()
            finish(game.summary)
        }
    }

    /** Leaving in the middle of a game: a defeat, sent as it is to the server. */
    fun abandon() {
        val game = (stage as? DuelStage.Playing)?.game ?: return
        playing?.cancel()
        finish(game.abandonedSummary)
    }

    private fun finish(summary: DuelSummary) {
        DuelReviewStore.save(summary.match.matchId, summary.review)
        result = null
        stage = DuelStage.Result(summary)
        send(summary)
    }

    fun send(summary: DuelSummary) {
        resultFailed = false
        scope.launch {
            // The answer of a previous game (slow network, then "Play again") must not show
            // on the result of the next one.
            fun isShown() = (stage as? DuelStage.Result)?.summary === summary
            try {
                val value = DuelService.finishMatch(summary.match.matchId, summary.answers, summary.abandoned, summary.pick)
                if (isShown()) result = value
            } catch (_: DuelError) {
                if (isShown()) resultFailed = true
            }
        }
    }

    fun appLeft() {
        if (stage is DuelStage.Playing && leftAppAt == null) leftAppAt = duelNow()
    }

    /**
     * Beyond fifteen seconds away in the middle of a game, it is lost: an opponent does not
     * wait ten minutes. Within them (a notification, a call declined) it goes on, and the
     * question's clock kept running.
     */
    fun appBack() {
        val left = leftAppAt ?: return
        leftAppAt = null
        if (duelNow() - left > MAX_ABSENCE) abandon()
    }

    private companion object {
        const val MAX_ABSENCE = 15_000L
    }
}

/** A ranked duel over the whole screen; "Play again" goes back to a search without leaving it. */
@Composable
fun DuelFlowView(onClose: () -> Unit) {
    val flow = rememberDuelSession(Sheet.DuelGame) { DuelFlow() }
    LifecycleStartEffect(flow) {
        flow.appBack()
        onStopOrDispose { flow.appLeft() }
    }
    DuelStages(flow.stage, isGame = { it is DuelStage.Playing }) { stage ->
        when (stage) {
            DuelStage.Subject -> DuelSubjectPickView(
                onPlay = {
                    DuelHaptics.countdown(final = true)
                    flow.search()
                },
                onCancel = onClose,
            )
            is DuelStage.Matchmaking -> DuelMatchmakingView(stage.search, flow.player, DuelService.home?.currentLeague, onClose)
            is DuelStage.Playing -> DuelGameView(stage.game, flow.player, onAbandon = flow::abandon)
            is DuelStage.Result ->
                DuelResultView(stage.summary, flow.player, flow.homeAtStart ?: DuelService.home, flow.result, flow.resultFailed,
                    onRetrySend = { flow.send(stage.summary) }, onPlayAgain = flow::search, onDone = onClose)
        }
    }
}

/** The steps of a duel, one fading into the next; the game rises over the search. */
@Composable
internal fun <T : Any> DuelStages(stage: T, isGame: (T) -> Boolean, content: @Composable (T) -> Unit) {
    AnimatedContent(stage, Modifier.fillMaxSize().background(DS.canvas), transitionSpec = {
        (if (isGame(targetState)) (slideInVertically(tween(400)) { it } + fadeIn(tween(300))) togetherWith fadeOut(tween(400))
        else fadeIn(tween(400)) togetherWith fadeOut(tween(300))) using null
    }, label = "stage") { content(it) }
}
