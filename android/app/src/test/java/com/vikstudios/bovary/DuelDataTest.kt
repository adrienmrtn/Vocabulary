package com.vikstudios.bovary

import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.duels.Avatars
import com.vikstudios.bovary.data.duels.DuelAnswer
import com.vikstudios.bovary.data.duels.DuelBotAnswer
import com.vikstudios.bovary.data.duels.DuelFormat
import com.vikstudios.bovary.data.duels.DuelHome
import com.vikstudios.bovary.data.duels.DuelJson
import com.vikstudios.bovary.data.duels.DuelLeagueNames
import com.vikstudios.bovary.data.duels.DuelLinks
import com.vikstudios.bovary.data.duels.DuelMatch
import com.vikstudios.bovary.data.duels.DuelQuestion
import com.vikstudios.bovary.data.duels.DuelQuestionKind
import com.vikstudios.bovary.data.duels.DuelScoring
import com.vikstudios.bovary.data.duels.DuelTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuelDataTest {
    private val slider = DuelQuestion("q", DuelQuestionKind.SLIDER, question = "", correctValue = 1900.0, timeLimitMs = 10_000)

    @Test fun readsTheAnswersOfTheServer() {
        val home = DuelJson.decodeFromString<DuelHome>("""{"handle":null,"profile":{"trophies":120,"best_trophies":150,"games":3,
            "wins":2,"losses":1,"win_streak":1,"best_win_streak":2,"league_position":2,"later":1},"recent":[],"leagues":[
            {"position":1,"slug":"aesop","name":"Aesop","min_trophies":0,"background_url":null,"accent_hex":"#112233"},
            {"position":2,"slug":"homer","name":"Homer","min_trophies":100,"accent_hex":"#112233"},
            {"position":3,"slug":"sappho","name":"Sappho","min_trophies":200,"accent_hex":"#112233"}]}""")
        assertEquals("homer", home.currentLeague?.slug)
        assertEquals(0.2f, home.leagueProgress(120), 0.001f)
        assertEquals(1f, home.leagueProgress(900), 0f)
        assertEquals(67, home.profile.winRate)
        val question = """{"id":"a","kind":"true_false","question":"x","options":["#true","#false"],"correct_index":0,"time_limit_ms":9000}"""
        val match = DuelJson.decodeFromString<DuelMatch>("""{"match_id":"m","search_ms":10,"tiebreak":$question,
            "opponent":{"handle":"ana","country_code":"BR","trophies":1,"league_position":1},
            "rounds":[{"number":1,"kind":"mixed","questions":[$question]},
            {"number":2,"kind":"pick","picker":"me","options":[{"subject":"quotes","questions":[$question,$question]}]}]}""")
        assertEquals(4, match.allQuestions.size)
        assertTrue(match.rounds[1].isMyPick)
        assertEquals("\uD83C\uDDE7\uD83C\uDDF7", match.opponent.flag)
        assertEquals(listOf("True", "False"), match.tiebreak.shownOptions)
    }

    @Test fun anAnswerIsSentWithoutItsEmptyFields() =
        assertEquals("""{"c":2,"t":1500}""", DuelJson.encodeToString(DuelAnswer.serializer(), DuelAnswer(c = 2, t = 1500)))

    @Test fun theClosestScores() {
        fun bot(value: Double?) = DuelBotAnswer(false, value = value, timeMs = 4000)
        assertEquals(DuelScoring.Point(true, false), DuelScoring.round(slider, DuelAnswer(v = 1890.0, t = 1), bot(1950.0)))
        assertEquals(DuelScoring.Point(true, true), DuelScoring.round(slider, DuelAnswer(v = 1890.0, t = 1), bot(1910.0)))
        assertEquals(DuelScoring.Point(false, true), DuelScoring.round(slider, null, bot(1.0)))
        assertTrue(DuelScoring.playerWinsTiebreak(slider, DuelAnswer(v = 1890.0, t = 3999), bot(1910.0)))
        assertFalse(DuelScoring.playerWinsTiebreak(slider, DuelAnswer(v = 1890.0, t = 4001), bot(1910.0)))
    }

    @Test fun friendLinksGiveAHandle() {
        assertEquals("anna12", DuelLinks.friendHandle("https://bovary-app.com/friend/Anna12"))
        assertEquals("anna12", DuelLinks.friendHandle("https://www.bovary-app.com/duel/@anna12/"))
        assertEquals("anna12", DuelLinks.friendHandle("bovary://add-friend/anna12"))
        assertNull(DuelLinks.friendHandle("https://example.com/friend/anna12"))
        assertNull(DuelLinks.friendHandle("bovary://login-callback/?code=1"))
        assertNull(DuelLinks.friendHandle("https://bovary-app.com/friend/1a"))
        assertNull(DuelLinks.friendHandle("not a link"))
    }

    @Test fun textsTakeTheirValuesInOrderOrByNumber() {
        assertEquals("b 3, a", DuelTexts.fill("%2\$@ %3\$d, %1\$@", listOf("a", "b", 3)))
        assertEquals("a 4 %", DuelTexts.fill("%@ %d %", listOf("a", 4)))
        assertEquals("1492", DuelFormat.sliderValue(1492.0, "year"))
        assertEquals("71 %", DuelFormat.sliderValue(71.0, "%"))
        assertEquals("13植民地", DuelFormat.sliderValue(13.0, "植民地"))
    }

    @Test fun leaguesAreNamedInEveryLanguage() {
        assertEquals("Homère", DuelLeagueNames.name("homer", "Homer", AppLanguage.FRENCH))
        assertEquals("Homero", DuelLeagueNames.name("homer", "Homer", AppLanguage.SPANISH_LATAM))
        assertEquals("荷马", DuelLeagueNames.name("homer", "Homer", AppLanguage.CHINESE))
        assertEquals("卡繆", DuelLeagueNames.name("camus", "Camus", AppLanguage.CHINESE_TRADITIONAL))
        assertEquals("New", DuelLeagueNames.name("new", "New", AppLanguage.CHINESE))
    }

    @Test fun anAvatarIsACharacterOnAGround() {
        assertEquals(Avatars.Parts(0, 1), Avatars.parts("c0-b1"))
        assertNull(Avatars.parts("c99-b1"))
        assertNull(Avatars.parts("https://x"))
    }
}
