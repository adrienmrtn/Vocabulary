package com.vikstudios.bovary.ui.duels.kit

import com.vikstudios.bovary.ui.Haptics

/** The vibrations of the duels, gathered here so that a same moment feels the same everywhere. */
object DuelHaptics {
    /** A secondary button, a row of a list. */
    fun tap() = Haptics.tap()

    /** The opponents rolling by during the search, a notch of the slider, a counter. */
    fun tick() = Haptics.select()

    /** The member locks an answer in. */
    fun lock() = Haptics.page()

    fun opponentAnswered() = Haptics.select()

    fun correct() = Haptics.success()

    /** A wrong answer, a search or a challenge that fails. */
    fun wrong() = Haptics.error()

    private var lastClockWarning = 0L

    /** The last seconds of the clock: called at 3, 2 and 1, only the first one vibrates. */
    fun clock(now: Long = System.currentTimeMillis()) {
        if (now - lastClockWarning <= 2_500) return
        lastClockWarning = now
        Haptics.heavy()
    }

    /** 3, 2, 1, then the start, firmer. */
    fun countdown(final: Boolean) = if (final) Haptics.heavy() else Haptics.page()

    fun opponentFound() = Haptics.heavy()

    fun suddenDeath() = Haptics.heavy()

    fun victory() = Haptics.success()

    fun defeat() = Haptics.error()

    fun trophyLanded() = Haptics.page()

    fun promotion() = Haptics.heavy()
}
