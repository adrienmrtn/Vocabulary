package com.vikstudios.bovary.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WordCollection(
    val id: String,
    val name: String,
    val words: List<String> = emptyList(),
)

@Serializable
data class CustomWord(
    val id: String,
    val word: String,
    @SerialName("part_of_speech") val partOfSpeech: String = "",
    val definition: String = "",
)

@Serializable
data class HistoryEntry(
    val lemma: String,
    @SerialName("seen_at") val seenAt: String,
)

/**
 * Everything the member owns, in the shape the database functions
 * `sync_user_state` and `get_user_state` exchange (the same as on iOS).
 */
@Serializable
data class UserState(
    @SerialName("display_name") val displayName: String = "",
    val onboarding: Map<String, List<String>> = emptyMap(),
    val theme: Int = 0,
    @SerialName("icon_character") val iconCharacter: Int = 0,
    @SerialName("icon_background") val iconBackground: Int = 0,
    val favorites: List<String> = emptyList(),
    val collections: List<WordCollection> = emptyList(),
    @SerialName("custom_words") val customWords: List<CustomWord> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val review: Map<String, Int> = emptyMap(),
    @SerialName("activity_days") val activityDays: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = favorites.isEmpty() && collections.isEmpty() && customWords.isEmpty() && history.isEmpty() &&
            review.isEmpty() && onboarding.isEmpty() && activityDays.isEmpty()

    /**
     * This state (the device's) joined with the server's copy. Nothing is
     * lost on either side, and merging twice with the same copy changes
     * nothing. The same rules as `UserState.merged(with:)` on iOS.
     */
    fun merged(remote: UserState): UserState {
        // Name and answers: the device's when it has them.
        val name = displayName.ifEmpty { remote.displayName }
        val answers = onboarding.toMutableMap()
        for ((question, theirs) in remote.onboarding) {
            if (theirs.isNotEmpty() && onboarding[question].isNullOrEmpty()) {
                answers[question] = theirs
            }
        }

        // Settings: the device's, unless it still has the default and the server does not.
        val mergedTheme = if (theme == 0) remote.theme else theme
        val keepIcon = !(iconCharacter == 0 && iconBackground == 0)
        val character = if (keepIcon) iconCharacter else remote.iconCharacter
        val background = if (keepIcon) iconBackground else remote.iconBackground

        // Favorites: the device's order, then what only the server has.
        val favoritesOut = favorites.toMutableList()
        val known = favorites.toMutableSet()
        for (lemma in remote.favorites) {
            if (known.add(lemma)) favoritesOut.add(lemma)
        }

        // Collections: joined by id; one the device does not know joins the
        // device's collection of the same name, so that signing out and back
        // in (which renews the ids) does not double them.
        val collectionsOut = collections.toMutableList()
        for (theirs in remote.collections) {
            var index = collectionsOut.indexOfFirst { it.id == theirs.id }
            if (index < 0) index = collections.indexOfFirst { it.name == theirs.name }
            if (index >= 0) {
                val words = collectionsOut[index].words.toMutableList()
                for (lemma in theirs.words) {
                    if (lemma !in words) words.add(lemma)
                }
                collectionsOut[index] = collectionsOut[index].copy(words = words)
            } else {
                collectionsOut.add(theirs)
            }
        }

        // Own words: joined by id; the same word written the same way is kept once.
        val customOut = customWords.toMutableList()
        for (theirs in remote.customWords) {
            val present = customOut.any { mine ->
                mine.id == theirs.id || (mine.word == theirs.word && mine.partOfSpeech == theirs.partOfSpeech &&
                    mine.definition == theirs.definition)
            }
            if (!present) customOut.add(theirs)
        }

        // History: each word once, at its latest date (ISO 8601 dates sort as text), newest first.
        val latest = HashMap<String, String>()
        for (entry in history + remote.history) {
            val seen = latest[entry.lemma]
            if (seen != null && seen >= entry.seenAt) continue
            latest[entry.lemma] = entry.seenAt
        }
        val historyOut = latest.map { HistoryEntry(it.key, it.value) }
            .sortedWith(compareByDescending<HistoryEntry> { it.seenAt }.thenBy { it.lemma })
            .take(500)

        // Review: the higher box.
        val reviewOut = review.toMutableMap()
        for ((lemma, box) in remote.review) {
            val mine = reviewOut[lemma]
            if (mine != null && mine >= box) continue
            reviewOut[lemma] = box
        }

        // Active days: all of them, in order.
        val days = (activityDays.toSet() + remote.activityDays).sorted()

        return copy(
            displayName = name,
            onboarding = answers,
            theme = mergedTheme,
            iconCharacter = character,
            iconBackground = background,
            favorites = favoritesOut,
            collections = collectionsOut,
            customWords = customOut,
            history = historyOut,
            review = reviewOut,
            activityDays = days,
        )
    }
}
