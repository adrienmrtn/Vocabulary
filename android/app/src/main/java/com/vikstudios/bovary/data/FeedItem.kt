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
        const val LESSON_PREFIX = "lesson:"

        /** The page of a word: its illustrated lesson when it has one. */
        private fun page(word: Word, told: (String) -> Lesson?): FeedItem = told(word.text)?.let(::OfLesson) ?: OfWord(word)

        /**
         * Today's words, each as its illustrated lesson when it has one, and
         * among them a great speech or a quotation after the third word, the
         * ninth, the fifteenth; an expression after every fifth; a question
         * after the first, the seventh, the thirteenth. Never after the last word.
         */
        fun layout(
            words: List<Word>,
            stories: List<Lesson>,
            idioms: List<Idiom>,
            curiosities: List<Curiosity>,
            told: (String) -> Lesson?,
        ): List<FeedItem> {
            val pendingStories = ArrayDeque(stories)
            val pendingIdioms = ArrayDeque(idioms)
            val pendingQuestions = ArrayDeque(curiosities)
            return words.flatMapIndexed { index, word ->
                val shown = index + 1
                val between = shown < words.size
                listOfNotNull(
                    page(word, told),
                    if (between && shown % 6 == 3) pendingStories.removeFirstOrNull()?.let(::OfLesson) else null,
                    if (between && shown % 5 == 0) pendingIdioms.removeFirstOrNull()?.let(::OfIdiom) else null,
                    if (between && shown % 6 == 1) pendingQuestions.removeFirstOrNull()?.let(::OfCuriosity) else null,
                )
            }
        }
    }

    /**
     * The pages added below today's, a batch at a time, so the feed never
     * ends. It goes round each list from where today's pages stopped, and
     * numbers what it adds.
     */
    class Tail(private var story: Int = 0, private var idiom: Int = 0, private var curiosity: Int = 0) {
        private var serial = 0
        private var word = 0

        fun next(
            words: List<Word>,
            stories: List<Lesson>,
            idioms: List<Idiom>,
            curiosities: List<Curiosity>,
            told: (String) -> Lesson?,
        ): List<FeedItem> {
            if (words.isEmpty()) return emptyList()
            val added = mutableListOf<FeedItem>()
            fun add(item: FeedItem) = added.add(Again(item, ++serial))
            repeat(BATCH) { step ->
                add(page(words[word++ % words.size], told))
                if (step % 3 == 2 && stories.isNotEmpty()) add(OfLesson(stories[story++ % stories.size]))
                // A question about a word, twice in ten pages, away from the stories.
                if (step % 6 == 0 && curiosities.isNotEmpty()) add(OfCuriosity(curiosities[curiosity++ % curiosities.size]))
                // An expression of the language every five pages or so, unread ones first.
                if (step % 5 == 4 && idioms.isNotEmpty()) add(OfIdiom(idioms[idiom++ % idioms.size]))
            }
            return added
        }

        private companion object {
            const val BATCH = 10
        }
    }
}
