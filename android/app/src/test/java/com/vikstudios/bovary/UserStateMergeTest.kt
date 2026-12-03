package com.vikstudios.bovary

import com.vikstudios.bovary.data.CustomWord
import com.vikstudios.bovary.data.HistoryEntry
import com.vikstudios.bovary.data.UserState
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.WordCollection
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rules of `UserState.merged(with:)` on iOS, one by one. */
class UserStateMergeTest {
    private val device = UserState(
        displayName = "Emma",
        onboarding = mapOf("How old are you?" to listOf("25 to 34"), "Empty" to emptyList()),
        theme = 2,
        favorites = listOf("ennui", "halcyon"),
        collections = listOf(WordCollection("a", "Saved", listOf("ennui")), WordCollection("b", "Work", listOf("synergy"))),
        customWords = listOf(CustomWord("c1", "flâneur", "n.", "A stroller")),
        history = listOf(HistoryEntry("ennui", "2026-12-02T10:00:00Z"), HistoryEntry("halcyon", "2026-12-01T09:00:00Z")),
        review = mapOf("ennui" to 3, "halcyon" to 1),
        activityDays = listOf("2026-12-01", "2026-12-02"),
    )

    private val server = UserState(
        displayName = "Someone else",
        onboarding = mapOf("How old are you?" to listOf("55+"), "Empty" to listOf("Kept"), "Gender" to listOf("Female")),
        theme = 4,
        iconCharacter = 3,
        iconBackground = 5,
        favorites = listOf("halcyon", "petrichor"),
        collections = listOf(
            WordCollection("other-id", "Saved", listOf("petrichor", "ennui")),
            WordCollection("z", "Travel", listOf("wanderlust")),
        ),
        customWords = listOf(
            CustomWord("c2", "flâneur", "n.", "A stroller"),
            CustomWord("c3", "saudade", "n.", "Longing"),
        ),
        history = listOf(HistoryEntry("halcyon", "2026-12-02T11:00:00Z"), HistoryEntry("petrichor", "2026-11-30T08:00:00Z")),
        review = mapOf("ennui" to 1, "halcyon" to 4, "petrichor" to 2),
        activityDays = listOf("2026-11-30", "2026-12-01"),
    )

    private val merged = device.merged(server)

    @Test fun nameAndAnswersAreTheDevicesWhenItHasThem() {
        assertEquals("Emma", merged.displayName)
        assertEquals(listOf("25 to 34"), merged.onboarding["How old are you?"])
        assertEquals(listOf("Kept"), merged.onboarding["Empty"])
        assertEquals(listOf("Female"), merged.onboarding["Gender"])
        assertEquals("Someone else", UserState().merged(server).displayName)
    }

    @Test fun settingsKeepTheDevicesUnlessItHasTheDefault() {
        assertEquals(2, merged.theme)
        assertEquals(3, merged.iconCharacter)
        assertEquals(5, merged.iconBackground)
        val withIcon = device.copy(iconCharacter = 1, iconBackground = 0).merged(server)
        assertEquals(1, withIcon.iconCharacter)
        assertEquals(0, withIcon.iconBackground)
        assertEquals(4, device.copy(theme = 0).merged(server).theme)
    }

    @Test fun favoritesKeepTheDeviceOrderThenAddTheServers() {
        assertEquals(listOf("ennui", "halcyon", "petrichor"), merged.favorites)
    }

    @Test fun collectionsJoinByIdThenByName() {
        assertEquals(listOf("a", "b", "z"), merged.collections.map { it.id })
        assertEquals(listOf("ennui", "petrichor"), merged.collections[0].words)
        assertEquals(listOf("wanderlust"), merged.collections[2].words)
    }

    @Test fun ownWordsAreKeptOnceWhenWrittenTheSameWay() {
        assertEquals(listOf("c1", "c3"), merged.customWords.map { it.id })
    }

    @Test fun historyKeepsEachWordOnceAtItsLatestDateNewestFirst() {
        assertEquals(
            listOf(
                HistoryEntry("halcyon", "2026-12-02T11:00:00Z"),
                HistoryEntry("ennui", "2026-12-02T10:00:00Z"),
                HistoryEntry("petrichor", "2026-11-30T08:00:00Z"),
            ),
            merged.history,
        )
    }

    @Test fun historyIsCappedAt500() {
        val long = UserState(history = (0 until 400).map { HistoryEntry("a$it", "2026-01-01T00:00:%02dZ".format(it % 60)) })
        val other = UserState(history = (0 until 400).map { HistoryEntry("b$it", "2026-01-02T00:00:00Z") })
        assertEquals(500, long.merged(other).history.size)
    }

    @Test fun reviewKeepsTheHigherBox() {
        assertEquals(mapOf("ennui" to 3, "halcyon" to 4, "petrichor" to 2), merged.review)
    }

    @Test fun activeDaysAreAllKeptInOrder() {
        assertEquals(listOf("2026-11-30", "2026-12-01", "2026-12-02"), merged.activityDays)
    }

    @Test fun mergingTwiceChangesNothing() {
        assertEquals(merged, merged.merged(server))
    }

    @Test fun theServerFormatRoundTrips() {
        val text = UserStore.json.encodeToString(UserState.serializer(), merged)
        // Every key the database function expects is written, defaults included.
        listOf("display_name", "onboarding", "theme", "icon_character", "icon_background", "favorites", "collections",
            "custom_words", "history", "review", "activity_days", "seen_at", "part_of_speech").forEach {
            assert(text.contains("\"$it\"")) { "missing $it" }
        }
        assertEquals(merged, UserStore.json.decodeFromString(UserState.serializer(), text))
    }
}
