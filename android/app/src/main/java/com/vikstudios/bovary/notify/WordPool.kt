package com.vikstudios.bovary.notify

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.WordDifficulty

/**
 * The words the notifications draw from (`Notifications.notificationWords` on
 * iOS): those of the member's level and above, the topics they chose first,
 * and none already seen when there are enough others.
 */
object WordPool {
    /** Fewer words than this and the pool is widened rather than repeated. */
    private const val ENOUGH = 30
    private const val ENOUGH_ON_TOPIC = 20

    fun current(): List<Word> {
        val state = UserStore.state
        val answers = state.onboarding[FeedFilter.TOPICS_ANSWER].orEmpty()
        // Words with an illustrated lesson, which a tap on the notification opens.
        val told = Catalog.all.filter { LessonCatalog.word(it.text) != null }
        return choose(
            if (told.size >= 2 * ENOUGH) told else Catalog.all,
            level = WordDifficulty.level,
            topics = Topic.all.filter { it.name in answers }.map { it.slug }.toSet(),
            seen = state.history.map { it.lemma }.toSet(),
        )
    }

    /** `level` is 0 for a member who did not take the test: they get the refined and rare words. */
    fun choose(all: List<Word>, level: Int, topics: Set<String>, seen: Set<String>): List<Word> {
        val from = if (level == 0) 2 else level
        var pool = all.filter { it.level >= from }
        if (pool.size < ENOUGH) pool = all.filter { it.level >= from - 1 }
        val fresh = pool.filter { it.text !in seen }
        if (fresh.size >= ENOUGH) pool = fresh
        val (chosen, others) = pool.partition { word -> word.topics.orEmpty().any { it in topics } }
        // Two thirds from their topics when there are enough of them.
        if (chosen.size >= ENOUGH_ON_TOPIC) pool = twoForOne(chosen, others)
        return pool.ifEmpty { all }
    }

    private fun twoForOne(first: List<Word>, second: List<Word>): List<Word> {
        val pairs = first.chunked(2)
        return (0 until maxOf(pairs.size, second.size)).flatMap { index ->
            pairs.getOrNull(index).orEmpty() + listOfNotNull(second.getOrNull(index))
        }
    }
}
