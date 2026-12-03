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
            return rankForMember(
                Catalog.feed,
                level = answers[LEVEL_ANSWER]?.firstOrNull()?.toIntOrNull() ?: 0,
                topics = (answers[TOPICS_ANSWER] ?: emptyList()).mapNotNull { name ->
                    Topic.all.firstOrNull { it.name == name }?.slug
                }.toSet(),
            )
        }
        val seen = store.history.map { it.lemma }.toSet()
        val favorites = store.favorites.toSet()
        val pool = Catalog.all.filter { word ->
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
