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
     * This state (the device's) joined with the server's copy. The same rules
     * as `UserState.merged(with:sent:seen:)` on iOS.
     *
     * Without [sent] (first meeting with this account) both are added up and
     * nothing is lost. With it, a word missing on one side can be told from a
     * word added on the other, so removals are kept too:
     * - [sent] is what device and server last agreed on. What it holds and the
     *   device does not was removed here.
     * - [seen] is the server's copy as last read. What it held and the server no
     *   longer does was removed on another device. ([sent] alone would not tell:
     *   the server leaves out the words it does not know.)
     */
    fun merged(remote: UserState, sent: UserState? = null, seen: UserState? = null): UserState {
        // Name and answers: the device's when it has them.
        val name = displayName.ifEmpty { remote.displayName }
        val answers = onboarding.toMutableMap()
        for ((question, theirs) in remote.onboarding) {
            if (theirs.isNotEmpty() && onboarding[question].isNullOrEmpty()) {
                answers[question] = theirs
            }
        }

        // Settings: the device's. On a first meeting, the server's if the device still has the default.
        val mergedTheme = if (theme == 0 && sent == null) remote.theme else theme
        val keepIcon = sent != null || !(iconCharacter == 0 && iconBackground == 0)
        val character = if (keepIcon) iconCharacter else remote.iconCharacter
        val background = if (keepIcon) iconBackground else remote.iconBackground

        // Collections: joined by id; one the device does not know joins the
        // device's collection of the same name, so that signing out and back
        // in (which renews the ids) does not double them.
        val kept = join(collections.map { it.id }, remote.collections.map { it.id },
            sent?.collections?.map { it.id }, seen?.collections?.map { it.id }).toSet()
        val own = collections.filter { it.id in kept }
        val collectionsOut = own.toMutableList()
        for (theirs in remote.collections) {
            if (theirs.id !in kept) continue
            val before = sent?.collections?.find { it.id == theirs.id }
            val index = own.indexOfFirst { it.id == theirs.id }
            val namesake = own.indexOfFirst { it.name == theirs.name }
            if (index >= 0) {
                val mine = collectionsOut[index]
                collectionsOut[index] = mine.copy(
                    name = if (before != null && before.name == mine.name) theirs.name else mine.name,
                    words = join(mine.words, theirs.words, before?.words,
                        seen?.collections?.find { it.id == theirs.id }?.words),
                )
            } else if (namesake >= 0) {
                val mine = collectionsOut[namesake]
                collectionsOut[namesake] = mine.copy(words = join(mine.words, theirs.words))
            } else {
                collectionsOut.add(theirs)
            }
        }

        // Own words: joined by id; the same word written the same way is kept once.
        val keptWords = join(customWords.map { it.id }, remote.customWords.map { it.id },
            sent?.customWords?.map { it.id }, seen?.customWords?.map { it.id }).toSet()
        val customOut = customWords.filter { it.id in keptWords }.toMutableList()
        for (theirs in remote.customWords) {
            if (theirs.id !in keptWords) continue
            val index = customOut.indexOfFirst { it.id == theirs.id }
            if (index >= 0) {
                // Edited on another device and not here.
                if (customOut[index] == sent?.customWords?.find { it.id == theirs.id }) customOut[index] = theirs
            } else if (customOut.none { it.word == theirs.word && it.partOfSpeech == theirs.partOfSpeech &&
                    it.definition == theirs.definition }) {
                customOut.add(theirs)
            }
        }

        // History: each word once, at its latest date (ISO 8601 dates sort as text), newest first.
        val latest = HashMap<String, String>()
        for (entry in history + remote.history) {
            val date = latest[entry.lemma]
            if (date != null && date >= entry.seenAt) continue
            latest[entry.lemma] = entry.seenAt
        }
        // Taken off the history here since the last push.
        latest.keys.removeAll(sent?.history.orEmpty().map { it.lemma }.toSet() - history.map { it.lemma }.toSet())
        val historyOut = latest.map { HistoryEntry(it.key, it.value) }
            .sortedWith(compareByDescending<HistoryEntry> { it.seenAt }.thenBy { it.lemma })
            .take(500)

        // Review: the box of whichever side moved since the last push (a wrong
        // answer lowers it), the higher one when both or neither can be told.
        val reviewOut = review.toMutableMap()
        for ((lemma, box) in remote.review) {
            val before = sent?.review?.get(lemma)
            val mine = review[lemma]
            if (mine == null) {
                if (before == null) reviewOut[lemma] = box
            } else if (before != box) {
                reviewOut[lemma] = if (mine == before) box else maxOf(mine, box)
            }
        }

        // Active days: all of them, in order.
        val days = (activityDays.toSet() + remote.activityDays).sorted()

        return copy(
            displayName = name,
            onboarding = answers,
            theme = mergedTheme,
            iconCharacter = character,
            iconBackground = background,
            favorites = join(favorites, remote.favorites, sent?.favorites, seen?.favorites),
            collections = collectionsOut,
            customWords = customOut,
            history = historyOut,
            review = reviewOut,
            activityDays = days,
        )
    }

    private companion object {
        /** The device's list, then what only the server has, without what either side removed. */
        fun join(mine: List<String>, theirs: List<String>, sent: List<String>? = null, seen: List<String>? = null): List<String> {
            val agreed = sent.orEmpty().toSet()
            val read = seen.orEmpty().toSet()
            val online = theirs.toSet()
            val known = mine.toMutableSet()
            return mine.filter { it in online || it !in agreed || it !in read } +
                theirs.filter { it !in agreed && known.add(it) }
        }
    }
}
