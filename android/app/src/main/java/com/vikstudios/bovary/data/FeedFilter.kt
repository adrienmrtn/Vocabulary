package com.vikstudios.bovary.data


/**
 * One way to narrow the feed. Every filter reads what the catalogue already
 * knows about a word (its topics, its level, its quotation) or what the
 * member did with it. The same filters as `FeedFilter` on iOS.
 */
data class FeedFilter(val kind: Kind, val name: String, val icon: String) {
    sealed interface Kind {
        data object Everything : Kind
        data class OfTopic(val slug: String) : Kind
        data class OfLevel(val level: Int) : Kind
        data object Quoted : Kind
        data object Favorites : Kind
        data object Unseen : Kind
    }

    val id: String
        get() = when (kind) {
            Kind.Everything -> "all"
            is Kind.OfTopic -> "topic-${kind.slug}"
            is Kind.OfLevel -> "level-${kind.level}"
            Kind.Quoted -> "quoted"
            Kind.Favorites -> "favorites"
            Kind.Unseen -> "unseen"
        }

    /** Topics kept for subscribers stay so here. */
    val locked: Boolean
        get() = kind is Kind.OfTopic && Topic.all.firstOrNull { it.slug == kind.slug }?.locked == true

    fun isLocked(premium: Boolean) = locked && !premium

    /** Up to twenty words for today. */
    fun words(): List<Word> {
        val store = UserStore.state
        if (kind == Kind.Everything) {
            val answers = store.onboarding
            val pool = taught
            return everyday(
                pool,
                day = Days.todayOrdinal(),
                level = WordDifficulty.level,
                topics = (answers[TOPICS_ANSWER] ?: emptyList()).mapNotNull { name ->
                    Topic.all.firstOrNull { it.name == name }?.slug
                }.toSet(),
                seen = store.history.map { it.lemma }.toSet(),
                today = Catalog.wordOfTheDay(),
            )
        }
        val seen = store.history.map { it.lemma }.toSet()
        val favorites = store.favorites.toSet()
        val pool = taught.filter { word ->
            when (kind) {
                Kind.Everything -> true
                is Kind.OfTopic -> word.topics?.contains(kind.slug) == true
                is Kind.OfLevel -> word.level == kind.level
                Kind.Quoted -> !word.quote.isNullOrEmpty()
                Kind.Favorites -> word.text in favorites
                Kind.Unseen -> word.text !in seen
            }
        }
        return WordPicker.window(pool, Days.todayOrdinal())
    }

    companion object {
        /** The onboarding answers the feed reads: the level worked out by the test and the topics chosen. */
        const val LEVEL_ANSWER = "Estimated level"
        const val TOPICS_ANSWER = "Which topics are you interested in?"

        val everything = FeedFilter(Kind.Everything, "All words", "sparkles")

        /**
         * The words the feed can show: those told as an illustrated lesson. The
         * feed is made of lessons; a language without any keeps every word.
         */
        val taught: List<Word>
            get() {
                val told = Catalog.all.filter { LessonCatalog.word(it.text) != null }
                return told.ifEmpty { Catalog.all }
            }

        private val topicIcons = mapOf(
            "emotions" to "heart", "character" to "person", "persuasion" to "megaphone",
            "debate" to "forum", "business" to "briefcase", "literature" to "books",
            "science" to "science", "nature" to "leaf", "travel" to "flight", "society" to "account_balance",
        )

        val topics = Topic.all.map { FeedFilter(Kind.OfTopic(it.slug), it.name, topicIcons[it.slug] ?: "tag") }

        val levels = listOf(
            FeedFilter(Kind.OfLevel(1), "Everyday words", "one"),
            FeedFilter(Kind.OfLevel(2), "Refined words", "two"),
            FeedFilter(Kind.OfLevel(3), "Rare words", "three"),
        )

        val personal = listOf(
            FeedFilter(Kind.Quoted, "Quoted by authors", "quote"),
            FeedFilter(Kind.Favorites, "My favorites", "heart_filled"),
            FeedFilter(Kind.Unseen, "New to me", "eye_off"),
        )

        fun find(id: String): FeedFilter = (listOf(everything) + topics + levels + personal)
            .firstOrNull { it.id == id } ?: everything

        /**
         * The unfiltered feed: twenty words of the member's difficulty, those
         * never seen first, then those of the topics they chose. The order
         * changes each day and stays the same all day. The word of the day
         * opens the feed whatever its level: it is the same for everyone.
         */
        fun everyday(
            all: List<Word>,
            day: Long,
            level: Int,
            topics: Set<String>,
            seen: Set<String>,
            today: Word?,
        ): List<Word> {
            val fitting = all.filter { level == 0 || it.level == level }
            // A language with too few words at that level borrows from the others.
            val pool = if (fitting.size >= 20) fitting else all
            if (pool.isEmpty()) return emptyList()
            val dealt = WordPicker.feed(pool, day, size = pool.size)
            fun rank(word: Word): Int {
                val fresh = word.text !in seen
                val onTopic = word.topics?.any { it in topics } == true
                return (if (fresh) 2 else 0) + (if (onTopic) 1 else 0)
            }
            var result = dealt.withIndex()
                .sortedWith(compareByDescending<IndexedValue<Word>> { rank(it.value) }.thenBy { it.index })
                .map { it.value }
                .take(20)
            if (today != null) {
                result = (listOf(today) + result.filter { it.text != today.text }).take(20)
            }
            return result
        }

        /**
         * What follows today's words, so the feed never ends: the other words
         * told as lessons (those never seen first), then every other word of
         * the catalogue. Dealt in a new order each day, the same all day.
         */
        fun endless(excluding: Set<String>, day: Long = Days.todayOrdinal()): List<Word> {
            val seen = UserStore.state.history.map { it.lemma }.toSet()
            val (told, plain) = Catalog.all.filter { it.text !in excluding }.partition { LessonCatalog.word(it.text) != null }
            val (known, fresh) = WordPicker.deal(told, day).partition { it.text in seen }
            return (fresh + known + WordPicker.deal(plain, day)).ifEmpty { WordPicker.deal(Catalog.all, day) }
        }

        /**
         * Today's words, starting with those that fit what the member said in
         * the onboarding: their topics first, then their level. Otherwise in
         * the day's order.
         */
        fun rankForMember(words: List<Word>, level: Int, topics: Set<String>): List<Word> {
            fun fit(word: Word): Int {
                val onTopic = word.topics?.any { it in topics } == true
                return (if (onTopic) 2 else 0) + (if (word.level == level) 1 else 0)
            }
            return words.withIndex()
                .sortedWith(compareByDescending<IndexedValue<Word>> { fit(it.value) }.thenBy { it.index })
                .map { it.value }
        }
    }
}

/**
 * How hard the words are: the level the onboarding test found, unless the
 * member picked another from the feed's options. As `WordDifficulty` on iOS.
 */
object WordDifficulty {
    /** The level found by the test (1 to 3), or 0 when it was not taken. */
    val estimated: Int
        get() = UserStore.state.onboarding[FeedFilter.LEVEL_ANSWER]?.firstOrNull()?.toIntOrNull() ?: 0

    /** The level the words are dealt at: 1 to 3, or 0 for every level. */
    val level: Int
        get() {
            val chosen = Settings.wordDifficulty.value
            return if (chosen in 1..3) chosen else estimated
        }

    fun name(level: Int): String = when (level) {
        1 -> "Everyday words"
        2 -> "Refined words"
        3 -> "Rare words"
        else -> "All words"
    }
}
