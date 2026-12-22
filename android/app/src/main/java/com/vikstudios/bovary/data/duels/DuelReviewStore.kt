package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.data.Catalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File

/** A question that was played, for the review at the end of the game. */
@Serializable
data class DuelReviewEntry(
    /** Its place in the game, from 0 (20: the deciding question). */
    val index: Int,
    val question: DuelQuestion,
    /** The member's answer; without choice or value when the time ran out. */
    val mine: DuelAnswer?,
    /** The opponent's answer; null when the app does not know it. */
    val theirs: DuelBotAnswer?,
    val playerPoint: Boolean,
    val opponentPoint: Boolean,
    val isTiebreak: Boolean,
) {
    val iAnswered: Boolean get() = mine?.c != null || mine?.v != null
    val theyAnswered: Boolean get() = theirs?.choice != null || theirs?.value != null
}

/**
 * The questions of the last duels, answer by answer (`DuelAdvice.swift`): the
 * server keeps the scores only. Read again from the history of the Duels page.
 */
object DuelReviewStore {
    private const val CAPACITY = 12

    /** For tests: where the duels are written. */
    internal var folderOverride: File? = null
    private val folder: File? get() = folderOverride ?: Catalog.appContext?.let { File(it.filesDir, "DuelReviews") }

    /** The id comes from the server and becomes a file's name: letters, digits and dashes only. */
    private fun file(matchId: String): File? =
        folder?.takeIf { matchId.isNotEmpty() && matchId.all { c -> c.isLetterOrDigit() || c == '-' } }
            ?.let { File(it, "${matchId.lowercase()}.json") }

    private val files: List<File>
        get() = folder?.listFiles { file -> file.extension == "json" }.orEmpty().sortedByDescending { it.lastModified() }

    fun save(matchId: String, entries: List<DuelReviewEntry>) {
        val target = file(matchId) ?: return
        if (entries.isEmpty()) return
        runCatching {
            target.parentFile?.mkdirs()
            val draft = File(target.path + ".tmp")
            draft.writeText(DuelJson.encodeToString(entries))
            draft.renameTo(target)
            files.drop(CAPACITY).forEach { it.delete() }
        }
    }

    fun has(matchId: String): Boolean = file(matchId)?.exists() == true

    fun entries(matchId: String): List<DuelReviewEntry> = file(matchId)?.let(::read).orEmpty()

    /** The entries of the last duels, the latest first. */
    fun latest(count: Int): List<DuelReviewEntry> = files.take(count).flatMap(::read)

    fun clear() {
        folder?.deleteRecursively()
    }

    private fun read(file: File): List<DuelReviewEntry> =
        runCatching { DuelJson.decodeFromString<List<DuelReviewEntry>>(file.readText()) }.getOrDefault(emptyList())
}
