package com.vikstudios.bovary.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * The member's data. It lives on the device first, so the app works offline
 * and without an account; every change is then sent to Supabase (see
 * `Backend.scheduleSync`).
 */
object UserStore {
    private const val STORAGE_KEY = "userState"

    /** Every field is written, as the database functions expect. */
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    var state by mutableStateOf(UserState())
        private set

    /** Called after every local change; the backend plans a sync. */
    var onChange: () -> Unit = {}

    fun load() {
        state = Prefs.string(STORAGE_KEY)?.let {
            runCatching { json.decodeFromString<UserState>(it) }.getOrNull()
        } ?: UserState()
    }

    private fun commit(new: UserState) {
        state = new
        save()
        onChange()
    }

    /** Write the state to the device without asking for a sync. */
    private fun save() {
        Prefs.putString(STORAGE_KEY, json.encodeToString(UserState.serializer(), state))
    }

    private fun newId() = UUID.randomUUID().toString().lowercase()

    /** A setting kept outside this store (theme, icon) changed: it is synced too. */
    fun settingsChanged() = onChange()

    // Favorites

    fun isFavorite(lemma: String) = lemma in state.favorites

    fun toggleFavorite(lemma: String) {
        val favorites = state.favorites.toMutableList()
        if (!favorites.remove(lemma)) favorites.add(0, lemma)
        commit(state.copy(favorites = favorites))
    }

    // Collections

    fun isSaved(lemma: String) = state.collections.any { lemma in it.words }

    fun isSaved(lemma: String, collectionId: String) =
        state.collections.any { it.id == collectionId && lemma in it.words }

    /** Puts the word in one collection, or takes it out of it. */
    fun toggleSaved(lemma: String, collectionId: String) {
        val collections = state.collections.map { collection ->
            if (collection.id != collectionId) {
                collection
            } else if (lemma in collection.words) {
                collection.copy(words = collection.words - lemma)
            } else {
                collection.copy(words = listOf(lemma) + collection.words)
            }
        }
        commit(state.copy(collections = collections))
    }

    /** Returns the id of the new collection, or null when the name is empty. */
    fun addCollection(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val id = newId()
        commit(state.copy(collections = state.collections + WordCollection(id, trimmed)))
        return id
    }

    fun renameCollection(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || state.collections.none { it.id == id }) return
        commit(state.copy(collections = state.collections.map { if (it.id == id) it.copy(name = trimmed) else it }))
    }

    fun deleteCollection(id: String) {
        commit(state.copy(collections = state.collections.filterNot { it.id == id }))
    }

    fun remove(lemma: String, collectionId: String) {
        commit(state.copy(collections = state.collections.map {
            if (it.id == collectionId) it.copy(words = it.words.filterNot { word -> word == lemma }) else it
        }))
    }

    // Own words

    fun addCustomWord(word: String, partOfSpeech: String, definition: String) {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return
        val entry = CustomWord(newId(), trimmed, partOfSpeech, definition.trim())
        commit(state.copy(customWords = listOf(entry) + state.customWords))
    }

    fun deleteCustomWord(id: String) {
        commit(state.copy(customWords = state.customWords.filterNot { it.id == id }))
    }

    // History and streak

    fun dayString(date: LocalDate): String = date.toString()

    /** Records that a word was shown, and that the member was active today. */
    fun markSeen(lemma: String) {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
        val history = (listOf(HistoryEntry(lemma, now)) + state.history.filterNot { it.lemma == lemma }).take(500)
        commit(withToday(state.copy(history = history)))
    }

    fun markActive() = commit(withToday(state))

    fun reviewChanged() = commit(withToday(state))

    private fun withToday(state: UserState): UserState {
        val today = dayString(Days.today())
        return if (today in state.activityDays) state else state.copy(activityDays = state.activityDays + today)
    }

    fun wasActive(date: LocalDate) = dayString(date) in state.activityDays

    /** Consecutive active days, counting back from today (or from yesterday if today has not started yet). */
    val streak: Int
        get() = Streak.count(state.activityDays.toSet(), Days.today())

    /** The last seven days, oldest first, for the streak row; the labels in the app's language. */
    val week: List<Pair<String, Boolean>>
        get() {
            val today = Days.today()
            val locale = Translations.language.locale
            return (6 downTo 0).map { offset ->
                val date = today.minusDays(offset.toLong())
                date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale) to wasActive(date)
            }
        }

    // Profile

    fun setName(name: String) = commit(state.copy(displayName = name.trim()))

    fun setOnboarding(question: String, answers: List<String>) =
        commit(state.copy(onboarding = state.onboarding + (question to answers)))

    // Sync

    /** The full state to send: what this store holds plus the settings kept elsewhere. */
    fun snapshot(): UserState = state.copy(
        theme = Settings.theme.value,
        iconCharacter = Settings.iconCharacter.value,
        iconBackground = Settings.iconBackground.value,
        review = ReviewStore.allBoxes,
    )

    /** Replace the local state with the given one, settings included. */
    fun adopt(remote: UserState) {
        state = remote
        Settings.theme.value = remote.theme
        Settings.iconCharacter.value = remote.iconCharacter
        Settings.iconBackground.value = remote.iconBackground
        ReviewStore.replace(remote.review)
        save()
    }

    /**
     * Join the server's copy with what is on the device, keep the result, and
     * return it. Nothing is sent from here: `Backend` pushes afterwards.
     */
    fun merge(remote: UserState): UserState {
        val merged = snapshot().merged(remote)
        adopt(merged)
        return merged
    }

    /**
     * Give every collection and own word a new id, keeping their contents.
     * Their ids belong to the account that backed them up: after a sign-out
     * the next account needs its own.
     */
    fun renewIdentifiers() {
        state = state.copy(
            collections = state.collections.map { it.copy(id = newId()) },
            customWords = state.customWords.map { it.copy(id = newId()) },
        )
        save()
    }

    /**
     * Erase everything the member owns on this device. The settings kept
     * outside this store (theme, icon, reminders, voice, language) stay.
     */
    fun wipe() {
        state = UserState()
        ReviewStore.replace(emptyMap())
        save()
    }
}

/** The streak count, with no Android in it. */
object Streak {
    fun count(days: Set<String>, today: LocalDate): Int {
        var day = today
        if (day.toString() !in days) {
            day = day.minusDays(1)
            if (day.toString() !in days) return 0
        }
        var count = 0
        while (day.toString() in days) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}
