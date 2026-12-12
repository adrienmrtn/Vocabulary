package com.vikstudios.bovary.analytics

import com.vikstudios.bovary.data.Prefs

/**
 * "How did you hear about Bovary?": the question of the onboarding that splits
 * the installs by channel, as the member tells it. The same as AcquisitionSource.swift.
 *
 * The answer is saved like every other answer (`onboarding_answers` in
 * Supabase), and also recorded on its own:
 * - the event `acquisition_source`, with `source`, a short name that stays the
 *   same whatever the language and the platform (instagram, tiktok, store…);
 * - `acquisition_source` on the install, which Supabase keeps in
 *   `installs.acquisition_source` and counts in the view `acquisition_breakdown`.
 */
object AcquisitionSource {
    const val QUESTION = "How did you hear about Bovary?"
    const val SUBTITLE = "It helps a small team like ours."

    /** The answers, in English: they are the translation keys and what Supabase receives. */
    val options = listOf(
        "Instagram", "Facebook", "TikTok", "YouTube", "Google Play", "Google search",
        "A friend or family member", "An article or a blog", "Other",
    )

    /** The emoji drawn before each answer. */
    val emojis = mapOf(
        "Instagram" to "📸",
        "Facebook" to "👍",
        "TikTok" to "🎵",
        "YouTube" to "📺",
        "App Store" to "📲",
        "Google Play" to "📲",
        "Google search" to "🔎",
        "A friend or family member" to "💬",
        "An article or a blog" to "📰",
        "Other" to "✨",
    )

    /** The short name of each answer, the same on iOS and Android. */
    val slugs = mapOf(
        "Instagram" to "instagram",
        "Facebook" to "facebook",
        "TikTok" to "tiktok",
        "YouTube" to "youtube",
        "App Store" to "store",
        "Google Play" to "store",
        "Google search" to "google",
        "A friend or family member" to "word_of_mouth",
        "An article or a blog" to "press",
        "Other" to "other",
    )

    private const val KEY = "acquisitionSource"

    /** The short name of the member's answer, once given. */
    val current: String? get() = Prefs.string(KEY)

    /** Keeps the answer and records it for Supabase (and Meta, through Analytics). */
    fun record(answer: String) {
        val slug = slugs[answer] ?: "other"
        Prefs.putString(KEY, slug)
        Analytics.track("acquisition_source", mapOf("source" to slug, "answer" to answer))
    }
}
