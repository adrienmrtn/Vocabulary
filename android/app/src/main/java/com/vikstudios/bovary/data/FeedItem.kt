package com.vikstudios.bovary.data

/** One page of the home feed. */
sealed interface FeedItem {
    val key: String

    data class OfWord(val word: Word) : FeedItem {
        override val key: String get() = word.text
    }

    data class OfIdiom(val idiom: Idiom) : FeedItem {
        override val key: String get() = IDIOM_PREFIX + idiom.id
    }

    data class OfQuiz(val quiz: FeedQuiz) : FeedItem {
        override val key: String get() = QUIZ_PREFIX + quiz.slot
    }

    /** A word or a great speech told with pictures. */
    data class OfLesson(val lesson: Lesson) : FeedItem {
        override val key: String get() = LESSON_PREFIX + lesson.id
    }

    /** A question about a word, and the way to its answer. */
    data class OfCuriosity(val curiosity: Curiosity) : FeedItem {
        override val key: String get() = CURIOSITY_PREFIX + curiosity.id
    }

    /**
     * A page added below today's words, numbered so that a word met again
     * further down is a page of its own.
     */
    data class Again(val item: FeedItem, val number: Int) : FeedItem {
        override val key: String get() = "${item.key}#$number"
    }

    /** The word, lesson or expression the page shows. */
    val base: FeedItem get() = if (this is Again) item.base else this

    companion object {
        const val CURIOSITY_PREFIX = "curiosity:"

        /** The page that ends the feed of a free member for the day. */
        const val GATE_KEY = "gate:feed"
        const val IDIOM_PREFIX = "idiom:"
        const val QUIZ_PREFIX = "quiz:"
        const val LESSON_PREFIX = "lesson:"

        /**
         * The feed of a language that has lessons, as on iOS: the words, each
         * as its illustrated lesson when it has one, and a great speech after
         * the third word, the ninth, the fifteenth. Never after the last word.
         */
        fun lessons(words: List<Word>, stories: List<Lesson>, told: (String) -> Lesson?): List<FeedItem> {
            val result = mutableListOf<FeedItem>()
            val pending = ArrayDeque(stories)
            words.forEachIndexed { index, word ->
                val lesson = told(word.text)
                result.add(if (lesson != null) OfLesson(lesson) else OfWord(word))
                val shown = index + 1
                if (shown >= words.size) return@forEachIndexed
                if (shown % 6 == 3) pending.removeFirstOrNull()?.let { result.add(OfLesson(it)) }
            }
            return result
        }

        /**
         * The words, and after every second one something to play with, in
         * turn: a new word to guess, an expression and its story, a question
         * on a word seen a moment ago, another expression. Never after the last word.
         */
        fun layout(words: List<Word>, idioms: List<Idiom>, history: Set<String>): List<FeedItem> {
            val result = mutableListOf<FeedItem>()
            val pending = ArrayDeque(idioms)
            val excluded = words.map { it.text }.toMutableSet().apply { addAll(history) }
            words.forEachIndexed { index, word ->
                result.add(OfWord(word))
                val shown = index + 1
                if (shown % 2 != 0 || shown >= words.size) return@forEachIndexed
                when ((shown / 2 - 1) % 4) {
                    0 -> FeedQuiz.fresh(index, excluded)?.let { fresh ->
                        excluded.add(fresh.text)
                        result.add(OfQuiz(FeedQuiz(index, fresh, FeedQuiz.Kind.GUESS)))
                    }
                    2 -> if (index >= 1) result.add(OfQuiz(FeedQuiz(index, words[index - 1], FeedQuiz.Kind.RECALL)))
                    else -> pending.removeFirstOrNull()?.let { result.add(OfIdiom(it)) }
                }
            }
            return result
        }
    }
}
