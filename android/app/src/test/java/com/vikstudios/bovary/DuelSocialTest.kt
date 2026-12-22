package com.vikstudios.bovary

import com.google.zxing.RGBLuminanceSource
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelJson
import com.vikstudios.bovary.data.duels.DuelLeagueGain
import com.vikstudios.bovary.data.duels.DuelLinks
import com.vikstudios.bovary.data.duels.FriendProfile
import com.vikstudios.bovary.ui.duels.social.FriendCode
import com.vikstudios.bovary.ui.duels.social.LeagueGainScript
import com.vikstudios.bovary.ui.duels.social.LeagueGainScript.Kind
import com.vikstudios.bovary.ui.duels.social.cleanHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuelSocialTest {
    private val home = DuelJson.decodeFromString<DuelHome>("""{"profile":{"trophies":210,"best_trophies":210,"games":3,
        "wins":2,"losses":1,"win_streak":1,"best_win_streak":2,"league_position":3},"recent":[],"leagues":[
        {"position":1,"slug":"a","name":"A","min_trophies":0,"accent_hex":"#112233"},
        {"position":2,"slug":"b","name":"B","min_trophies":100,"accent_hex":"#112233"},
        {"position":3,"slug":"c","name":"C","min_trophies":200,"accent_hex":"#112233"}]}""")

    @Test fun aVictoryClimbsToTheNewTotal() {
        val gain = DuelLeagueGain(110, 140)
        assertEquals(0.1f, LeagueGainScript.start(home, gain).progress, 0.001f)
        val steps = LeagueGainScript.steps(home, gain)
        assertTrue(steps.all { it.kind == Kind.TICK && it.league?.slug == "b" })
        assertEquals(steps.map { it.trophies }.sorted(), steps.map { it.trophies })
        assertEquals(140, steps.last().trophies)
        assertEquals(0.4f, steps.last().progress, 0.001f)
    }

    @Test fun eachLeagueCrossedFillsThenOpens() {
        val steps = LeagueGainScript.steps(home, DuelLeagueGain(90, 210))
        val crossings = steps.filter { it.kind != Kind.TICK }
        assertEquals(listOf(Kind.FULL, Kind.PROMOTED, Kind.FULL, Kind.PROMOTED), crossings.map { it.kind })
        assertEquals(listOf("a", "b", "b", "c"), crossings.map { it.league?.slug })
        assertEquals("c", steps.last().league?.slug)
        assertTrue(steps.count { it.kind == Kind.TICK } <= 30)
    }

    /** The code as a camera would see it: each module [scale] dots wide, a white margin around. */
    private fun picture(text: String, scale: Int = 6, margin: Int = 4): RGBLuminanceSource {
        val code = FriendCode.matrix(text)
        val side = (code.width + 2 * margin) * scale
        val dots = IntArray(side * side) { index ->
            val x = index % side / scale - margin
            val y = index / side / scale - margin
            if (x in 0 until code.width && y in 0 until code.height && code[x, y]) 0x22262E else 0xFFFFFF
        }
        return RGBLuminanceSource(side, side, dots)
    }

    @Test fun aFriendsCodeIsReadBack() {
        val read = FriendCode.read(picture("https://bovary-app.com/friend/anna12"))
        assertEquals("anna12", read?.let(DuelLinks::friendHandle))
        assertNull(FriendCode.read(RGBLuminanceSource(64, 64, IntArray(64 * 64) { 0xFFFFFF })))
    }

    @Test fun aHandleIsCleanedAsItIsTyped() = assertEquals("anna12", cleanHandle(" @Anna12 "))

    @Test fun readsAFriendsProfile() {
        val friend = DuelJson.decodeFromString<FriendProfile>("""{"user_id":"u","handle":"ana","avatar_id":null,"week_points":12,
            "week_key":"2026-52","words_read":9,"streak":2,"trophies":120,"best_trophies":130,"league_position":2,"duel_games":3,
            "duel_wins":1,"lang":"fr","online":false,"can_challenge":true,"friendly_played":2,"friendly_won":1,"friendly_lost":1,
            "last_seen_seconds":null,"later":true}""")
        assertNull(friend.lastSeenSeconds)
        assertEquals(2, friend.friendlyPlayed)
    }
}
