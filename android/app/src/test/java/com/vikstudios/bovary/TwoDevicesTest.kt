package com.vikstudios.bovary

import com.vikstudios.bovary.data.CustomWord
import com.vikstudios.bovary.data.HistoryEntry
import com.vikstudios.bovary.data.UserState
import com.vikstudios.bovary.data.WordCollection
import org.junit.Assert.assertEquals
import org.junit.Test

/** One member, two devices: what each does survives the other, removals included. */
class TwoDevicesTest {
    private val agreed = UserState(
        theme = 1,
        favorites = listOf("ennui", "halcyon", "petrichor"),
        collections = listOf(WordCollection("a", "Saved", listOf("ennui", "halcyon")), WordCollection("b", "Work", listOf("synergy"))),
        customWords = listOf(CustomWord("c1", "flâneur", "n.", "A stroller"), CustomWord("c2", "saudade", "n.", "Longing")),
        history = listOf(HistoryEntry("ennui", "2026-12-02T10:00:00Z"), HistoryEntry("halcyon", "2026-12-01T10:00:00Z")),
        review = mapOf("ennui" to 3, "halcyon" to 2),
    )

    private fun UserState.meets(server: UserState) = merged(server, agreed, agreed)

    @Test fun aPushFromHereKeepsWhatTheOtherDeviceAdded() {
        val here = agreed.copy(favorites = agreed.favorites + "limerence")
        val server = agreed.copy(
            favorites = agreed.favorites + "sonder",
            collections = agreed.collections + WordCollection("z", "Travel", listOf("wanderlust")),
            customWords = agreed.customWords + CustomWord("c3", "hygge", "n.", "Cosiness"),
        )
        val all = here.meets(server)
        assertEquals(listOf("ennui", "halcyon", "petrichor", "limerence", "sonder"), all.favorites)
        assertEquals(listOf("a", "b", "z"), all.collections.map { it.id })
        assertEquals(listOf("c1", "c2", "c3"), all.customWords.map { it.id })
    }

    @Test fun whatIsRemovedHereStaysRemoved() {
        val here = agreed.copy(
            theme = 0,
            favorites = listOf("ennui"),
            collections = listOf(WordCollection("a", "Saved", listOf("ennui"))),
            customWords = agreed.customWords.take(1),
            history = agreed.history.take(1),
            review = mapOf("ennui" to 3),
        )
        assertEquals(here, here.meets(agreed))
    }

    @Test fun whatIsRemovedElsewhereIsRemovedHere() {
        val server = agreed.copy(
            favorites = listOf("ennui"),
            collections = listOf(WordCollection("a", "Mine", listOf("halcyon"))),
            customWords = listOf(CustomWord("c1", "flâneur", "n.", "One who strolls")),
        )
        val all = agreed.meets(server)
        assertEquals(server.favorites, all.favorites)
        assertEquals(server.collections, all.collections)
        assertEquals(server.customWords, all.customWords)
    }

    /** The server leaves out the words it does not know: never a reason to lose them here. */
    @Test fun whatTheServerNeverKeptStaysHere() {
        val sent = agreed.copy(favorites = agreed.favorites + "unknown")
        assertEquals(sent.favorites, sent.merged(agreed, sent, agreed).favorites)
    }

    @Test fun aBoxLoweredOnEitherSideStaysLowered() {
        assertEquals(1, agreed.copy(review = mapOf("ennui" to 1, "halcyon" to 2)).meets(agreed).review["ennui"])
        assertEquals(0, agreed.meets(agreed.copy(review = mapOf("ennui" to 3, "halcyon" to 0))).review["halcyon"])
        assertEquals(4, agreed.copy(review = mapOf("ennui" to 4)).meets(agreed.copy(review = mapOf("ennui" to 1))).review["ennui"])
    }

    @Test fun meetingTwiceChangesNothing() {
        val all = agreed.copy(favorites = listOf("sonder")).meets(agreed.copy(theme = 4))
        assertEquals(all, all.merged(all, all, all))
    }
}
