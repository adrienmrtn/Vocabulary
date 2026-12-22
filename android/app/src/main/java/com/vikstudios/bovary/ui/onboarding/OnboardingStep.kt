package com.vikstudios.bovary.ui.onboarding

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import com.vikstudios.bovary.analytics.AcquisitionSource

/** One page of the onboarding. `flow` below is the whole of it, in order (as `OnboardingStep` on iOS). */
sealed interface OnboardingStep {
    data object Welcome : OnboardingStep
    /** Which language to learn. The catalogue and the interface follow at once. */
    data object Language : OnboardingStep
    /** A question. `key` is the name the answer is saved under, whatever the title shown. */
    data class Choice(
        val key: String, val title: String, val subtitle: String?, val options: List<String>, val multiple: Boolean,
    ) : OnboardingStep
    data object Name : OnboardingStep
    /** Bovary speaks, line by line, typed as she talks. `key` names the page in the analytics. */
    data class Talk(val key: String, val lines: List<String>, val cta: String, val pose: String) : OnboardingStep
    /** The wall of words: the secrets of the language, every day. */
    data object Secrets : OnboardingStep
    /** All the richness of the language, in the pocket. */
    data object Pocket : OnboardingStep
    /** Why Bovary exists, in quotations on black. */
    data object Why : OnboardingStep
    data object Speeches : OnboardingStep
    data object Quotations : OnboardingStep
    /** "We'll help you", after the question on where words are missing. */
    data object Help : OnboardingStep
    /** Reading books without the dictionary. */
    data object Dictionary : OnboardingStep
    /** How many books a year, on a slider. */
    data object Books : OnboardingStep
    /** The word test played with cards, its result, and where it puts the member among the readers. */
    data object Test : OnboardingStep
    data object TestScore : OnboardingStep
    data object Ranking : OnboardingStep
    /** A lesson to try on a word not known, then one on an expression of the language. */
    data object LessonIntro : OnboardingStep
    data object LessonDemo : OnboardingStep
    data object ExpressionDemo : OnboardingStep
    /** Duels: challenge friends to see who masters the language best. */
    data object Friends : OnboardingStep
    /** How many words a week, from 10 to 50, on a slider. */
    data object WeeklyGoal : OnboardingStep
    data object Yearly : OnboardingStep
    data object Streak : OnboardingStep
    /** The words through the day, and the right to notify (Android 13 and later), with a way to decline. */
    data object Notifications : OnboardingStep
    /** Made by language lovers, for language lovers, with the rating prompt. */
    data object MadeBy : OnboardingStep
    data object Loading : OnboardingStep
    data object Profile : OnboardingStep
    /** A few minutes a day against no routine at all, as two curves. */
    data object Growth : OnboardingStep
    /** The other languages Bovary teaches, for someone learning one. */
    data object Languages : OnboardingStep
    data object Account : OnboardingStep
    /** The end: thanks, the gift of the free trial, then the offer (TrialFlow). */
    data object Trial : OnboardingStep
    data object Splash : OnboardingStep

    /** A page that only plays and moves on: going back does not stop on it. */
    val isInterlude: Boolean get() = this == Loading

    /** The quotations of the manifesto are read on black, the bar in white above them. */
    val isDark: Boolean get() = this == Why

    /** The page's name in the analytics, as on iOS: the question for a question. */
    val analyticsName: String
        get() = when (this) {
            Welcome -> "welcome"
            Language -> "language"
            is Choice -> key
            Name -> "name"
            is Talk -> "talk_$key"
            Secrets -> "secrets"
            Pocket -> "pocket"
            Why -> "why_bovary"
            Speeches -> "speeches"
            Quotations -> "quotations"
            Help -> "help"
            Dictionary -> "dictionary"
            Books -> "books"
            Test -> "word_test"
            TestScore -> "test_result"
            Ranking -> "test_ranking"
            LessonIntro -> "lesson_intro"
            LessonDemo -> "lesson_demo"
            ExpressionDemo -> "expression_demo"
            Friends -> "friends"
            WeeklyGoal -> "weekly_goal"
            Yearly -> "yearly"
            Streak -> "streak"
            Notifications -> "notifications"
            MadeBy -> "made_by"
            Loading -> "loading"
            Profile -> "profile"
            Growth -> "growth"
            Languages -> "languages"
            Account -> "account"
            Trial -> "trial"
            Splash -> "splash"
        }

    companion object {
        /** A question shown under its own key, or under a new title with its answers still saved under the old one. */
        private fun ask(key: String, options: List<String>, title: String = key, subtitle: String? = null,
            multiple: Boolean = false) = Choice(key, title, subtitle, options, multiple)

        /** The quieter line under some answers. */
        val hints = mapOf(
            "Beginner" to "I'm going back to basics",
            "Intermediate" to "I know the everyday words",
            "Advanced" to "I want rare, precise words",
            "Struggle to find the right words" to "The right word always comes too late",
            "Get by but want to improve" to "Decent, nothing more",
            "Comfortable in most situations" to "I'm after the rare words",
            "Daily" to "In books, at work, everywhere",
            "Occasionally" to "Now and then, in a book",
            "Never" to "Or I no longer notice them",
        )

        private const val SEVERAL = "Several answers are fine."

        /**
         * The whole flow, as on iOS, but for the widget (there is none here):
         * its two pages give way to the right to notify, which Android 13 asks for.
         */
        val flow: List<OnboardingStep> = listOf(
            Welcome,
            Language,
            Talk("hello", listOf("Hi, I'm Bovary!",
                "I'm the heroine of one of the great novels of French literature.",
                "And every day, I'll help you discover words, speeches and the history of your language."),
                cta = "Hi Bovary!", pose = "wave"),
            Secrets,
            Pocket,
            Why,
            Speeches,
            Quotations,
            Talk("questions",
                listOf("I'm going to ask you a few questions, so you get the best possible experience on Bovary."),
                cta = "Let's go", pose = "think"),
            ask("How old are you?", listOf("13 to 17", "18 to 24", "25 to 34", "35 to 44", "45 to 54", "55+"),
                subtitle = "So I pick words that speak to you."),
            ask("Which option represents you best?", listOf("Female", "Male", "Other", "Prefer not to say"),
                title = "Which of these describes you best?"),
            // Where the member heard of Bovary: the split of the installs by channel (see AcquisitionSource).
            ask(AcquisitionSource.QUESTION, AcquisitionSource.options, subtitle = AcquisitionSource.SUBTITLE),
            Name,
            ask("What's your vocabulary level?", listOf("Beginner", "Intermediate", "Advanced"),
                title = "How would you rate your vocabulary?", subtitle = "Be honest, it stays between us."),
            ask("Do you often encounter words you don't know?", listOf("Daily", "Occasionally", "Never"),
                title = "How often do you meet words you don't know?"),
            ask("How would you describe your vocabulary?",
                listOf("Struggle to find the right words", "Get by but want to improve",
                    "Comfortable in most situations"), title = "Which sounds most like you?"),
            ask("Where does your vocabulary feel weakest?",
                listOf("At work", "In social conversations", "I always feel confident", "When reading", "When writing"),
                title = "When do you most miss the right word?", subtitle = SEVERAL, multiple = true),
            Help,
            Dictionary,
            // The names of real topics: the feed starts with the ones chosen here.
            ask("Which topics are you interested in?",
                listOf("Emotions", "Literature", "Nature", "Science", "Travel", "Business", "Society"),
                title = "What would you like to explore?", subtitle = "Pick as many as you like.", multiple = true),
            ask("What drives your curiosity?",
                listOf("Breaking out of my bubble", "Knowing more than others", "I'm a lifelong learner"),
                subtitle = SEVERAL, multiple = true),
            Books,
            Talk("test", listOf("Now, let's see where you stand in vocabulary.",
                "Fifteen words. Just tell me, honestly, which ones you know."),
                cta = "Start the test", pose = "peek"),
            Test,
            TestScore,
            Ranking,
            LessonIntro,
            LessonDemo,
            Talk("expressions", listOf("I also teach you the meaning of the expressions of your language.",
                "Ones you've surely heard, without always knowing where they come from."),
                cta = "Show me", pose = "explore"),
            ExpressionDemo,
            Friends,
            Talk("program", listOf("That's how you'll learn from now on.",
                "Before we finish, let's build your program."),
                cta = "Build my program", pose = "cheer"),
            WeeklyGoal,
            Yearly,
            Streak,
            ask("What would help you keep it up?",
                listOf("Getting regular reminders", "Tracking my progress", "Personalized quizzes and games"),
                title = "What would help you stick with it?", subtitle = SEVERAL, multiple = true),
            Notifications,
            MadeBy,
            Loading,
            Profile,
            Growth,
            Languages,
            Account,
            Trial,
            Splash,
        )

        /** Pages with nothing to show, when a file of the language is missing: Bovary's line announcing them goes with them. */
        fun skipped(step: OnboardingStep): Boolean = when (step) {
            Why -> OnboardingQuotes.current.manifesto.isEmpty()
            Quotations -> OnboardingQuotes.current.quotations.isEmpty()
            Test, TestScore, Ranking -> WordTest.cards.isEmpty()
            LessonIntro, LessonDemo -> WordTest.demoWord() == null
            ExpressionDemo -> DemoExpression.current == null
            is Talk -> when (step.key) {
                "test" -> WordTest.cards.isEmpty()
                "expressions" -> DemoExpression.current == null
                else -> false
            }
            else -> false
        }

        /** The page after `index`, past the skipped ones; `steps.size` when the flow is over. */
        fun nextIndex(index: Int, steps: List<OnboardingStep> = flow, skip: (OnboardingStep) -> Boolean = ::skipped): Int {
            var target = index + 1
            while (target < steps.size - 1 && skip(steps[target])) target++
            return target
        }

        /** The page before `index`, past the interludes and the skipped ones. */
        fun previousIndex(index: Int, steps: List<OnboardingStep> = flow,
            skip: (OnboardingStep) -> Boolean = ::skipped): Int {
            var target = index - 1
            while (target > 0 && (steps[target].isInterlude || skip(steps[target]))) target--
            return maxOf(target, 0)
        }

        /** The first and the last page stand alone, with no bar. */
        fun showsBar(index: Int, steps: List<OnboardingStep> = flow): Boolean = index > 0 && index < steps.size - 1
    }
}
