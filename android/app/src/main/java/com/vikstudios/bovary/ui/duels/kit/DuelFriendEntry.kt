package com.vikstudios.bovary.ui.duels.kit

import com.vikstudios.bovary.data.duels.DuelFriendStart
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet

/** Where a game between friends starts from: a challenge I send, or an invitation I just accepted. */
sealed interface DuelFriendEntry {
    data class Challenge(val userId: String, val handle: String, val avatarId: String?) : DuelFriendEntry
    data class Incoming(val start: DuelFriendStart) : DuelFriendEntry
}

/**
 * Opens a game between friends over the screen of the moment, whatever it is.
 * The game sets `DuelLiveService.isInFriendDuel` back to false once it is over.
 */
object DuelFriendPresenter {
    fun present(entry: DuelFriendEntry) {
        // A game (or a challenge) is going on: a second one does not open over it.
        if (DuelLiveService.isInFriendDuel) return
        DuelLiveService.isInFriendDuel = true
        // A previous game left on its result page gives way.
        Nav.sheets.removeAll { it.sheet is Sheet.DuelFriendGame }
        Nav.present(Sheet.DuelFriendGame(entry))
    }
}
