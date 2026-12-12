import Foundation

/// "How did you hear about Bovary?": the question of the onboarding that
/// splits the installs by channel, as the member tells it.
///
/// The answer is saved like every other answer (`onboarding_answers` in
/// Supabase), and also recorded on its own:
/// - the event `acquisition_source`, with `source`, a short name that stays the
///   same whatever the language and the platform (instagram, tiktok, store…);
/// - `acquisition_source` on the install, which Supabase keeps in
///   `installs.acquisition_source` and counts in the view `acquisition_breakdown`.
///
/// The Android app asks the same question with the same keys (AcquisitionSource.kt).
enum AcquisitionSource {
    static let question = "How did you hear about Bovary?"
    static let subtitle = "It helps a small team like ours."

    /// The answers, in English: they are the translation keys and what Supabase receives.
    static let options = [
        "Instagram", "Facebook", "TikTok", "YouTube", "App Store", "Google search",
        "A friend or family member", "An article or a blog", "Other"
    ]

    /// The emoji drawn before each answer.
    static let emojis: [String: String] = [
        "Instagram": "📸",
        "Facebook": "👍",
        "TikTok": "🎵",
        "YouTube": "📺",
        "App Store": "📲",
        "Google Play": "📲",
        "Google search": "🔎",
        "A friend or family member": "💬",
        "An article or a blog": "📰",
        "Other": "✨"
    ]

    /// The short name of each answer, the same on iOS and Android.
    static let slugs: [String: String] = [
        "Instagram": "instagram",
        "Facebook": "facebook",
        "TikTok": "tiktok",
        "YouTube": "youtube",
        "App Store": "store",
        "Google Play": "store",
        "Google search": "google",
        "A friend or family member": "word_of_mouth",
        "An article or a blog": "press",
        "Other": "other"
    ]

    private static let key = "acquisitionSource"

    /// The short name of the member's answer, once given.
    static var current: String? {
        UserDefaults.standard.string(forKey: key)
    }

    /// Keeps the answer and records it for Supabase (and Meta, through Analytics).
    static func record(_ answer: String) {
        let slug = slugs[answer] ?? "other"
        UserDefaults.standard.set(slug, forKey: key)
        Analytics.track("acquisition_source", ["source": slug, "answer": answer])
    }
}
