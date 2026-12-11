package com.vikstudios.bovary.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.AcquisitionSource
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.OfferView
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.SPLASH_MILLIS
import com.vikstudios.bovary.ui.components.OnboardingProgress
import com.vikstudios.bovary.ui.components.Speech
import com.vikstudios.bovary.ui.components.FloatingArt
import com.vikstudios.bovary.ui.components.OnboardingPage
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.screens.ThemeGrid
import com.vikstudios.bovary.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One page of the onboarding. The list below is the whole flow, in order (as `OnboardingStep` on iOS). */
sealed interface OnboardingStep {
    data object Welcome : OnboardingStep
    /** Which language to learn. The catalogue and the interface follow at once. */
    data object Language : OnboardingStep
    /**
     * A question. `key` is the name the answer is saved under, whatever the
     * title shown. `noneOption` adds a last row that stands for "none of the
     * above" and clears the others.
     */
    data class Choice(
        val key: String, val title: String, val subtitle: String?, val options: List<String>,
        val multiple: Boolean, val noneOption: String?,
    ) : OnboardingStep
    data class Message(val image: String?, val title: String, val subtitle: String, val cta: String) : OnboardingStep
    data object Name : OnboardingStep
    data object Hello : OnboardingStep
    data object WeeklyGoal : OnboardingStep
    data object Yearly : OnboardingStep
    data object Daily : OnboardingStep
    data object Streak : OnboardingStep
    /** Asks for the right to notify (Android 13 and later), with a way to decline. */
    data object Notifications : OnboardingStep
    data object Theme : OnboardingStep
    data object Offer : OnboardingStep
    data object Growth : OnboardingStep
    data object Languages : OnboardingStep
    data object Benefits : OnboardingStep
    data class Manifesto(val part: Int) : OnboardingStep
    data object Gift : OnboardingStep
    data object Reminder : OnboardingStep
    data object Splash : OnboardingStep
    data object Loading : OnboardingStep
    data object Profile : OnboardingStep
    data object Account : OnboardingStep

    /** A page that only plays and moves on: going back does not stop on it. */
    val isInterlude: Boolean get() = this == Loading

    /** The page's name in the analytics, as on iOS: the question for a question, the title for a message. */
    val analyticsName: String
        get() = when (this) {
            Welcome -> "welcome"
            Language -> "language"
            is Choice -> key
            is Message -> title
            Name -> "name"
            Hello -> "hello"
            WeeklyGoal -> "weekly_goal"
            Yearly -> "yearly"
            Daily -> "daily"
            Streak -> "streak"
            Notifications -> "notifications"
            Theme -> "theme"
            Offer -> "offer"
            Growth -> "growth"
            Languages -> "languages"
            Benefits -> "benefits"
            is Manifesto -> "manifesto_${part + 1}"
            Gift -> "gift"
            Reminder -> "trial_reminder"
            Splash -> "splash"
            Loading -> "loading"
            Profile -> "profile"
            Account -> "account"
        }

    companion object {
        fun single(title: String, options: List<String>, subtitle: String? = null) =
            Choice(title, title, subtitle, options, multiple = false, noneOption = null)

        fun multi(title: String, options: List<String>, subtitle: String? = "Several answers are fine.") =
            Choice(title, title, subtitle, options, multiple = true, noneOption = null)

        /** One round of the word test. The answers are saved under `key`. */
        fun test(key: String, round: String, words: List<String>) =
            Choice(key, "Tick the words you know.", round, words, multiple = true, noneOption = "None of these")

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

        /** The illustration drawn in Bovary's place on some questions, by question. */
        val art = mapOf(
            AcquisitionSource.QUESTION to "onb_letter",
            "What drives your curiosity?" to "onb_lamp",
            "What's your vocabulary level?" to "onb_bookmark",
            "How would you describe your vocabulary?" to "onb_typewriter",
        )

        val flow: List<OnboardingStep> = listOf(
            Welcome,
            Language,
            Message("onb_book", "You've come to the right place.",
                "A few questions to choose your words, then we begin.", "Continue"),
            single("How old are you?", listOf("13 to 17", "18 to 24", "25 to 34", "35 to 44", "45 to 54", "55+"),
                subtitle = "So I pick words that speak to you."),
            single("Which option represents you best?", listOf("Female", "Male", "Other", "Prefer not to say")),
            // Where the member heard of Bovary: the split of the installs by channel (see AcquisitionSource).
            single(AcquisitionSource.QUESTION, AcquisitionSource.options, subtitle = AcquisitionSource.SUBTITLE),
            Name,
            Hello,
            WeeklyGoal,
            Yearly,
            Daily,
            Streak,
            multi("What would help make learning a daily habit?",
                listOf("Getting regular reminders", "Tracking my progress", "Personalized quizzes and games")),
            Notifications,
            Theme,
            Message("onb_library", "Let's fill your shelves.",
                "Tell me what you like, I'll choose your words from there.", "Continue"),
            // The names of real topics: the feed starts with the ones chosen here.
            multi("Which topics are you interested in?",
                listOf("Emotions", "Literature", "Nature", "Science", "Travel", "Business", "Society")),
            multi("What drives your curiosity?",
                listOf("Breaking out of my bubble", "Knowing more than others", "I'm a lifelong learner")),
            single("What's your vocabulary level?", listOf("Beginner", "Intermediate", "Advanced"),
                subtitle = "Be frank, it stays between us."),
            single("Do you often encounter words you don't know?", listOf("Daily", "Occasionally", "Never")),
            single("How would you describe your vocabulary?",
                listOf("Struggle to find the right words", "Get by but want to improve",
                    "Comfortable in most situations")),
            multi("Where does your vocabulary feel weakest?",
                listOf("At work", "In social conversations", "I always feel confident", "When reading", "When writing")),
            Message("onb_test", "Let's see where you stand.",
                "Three rounds of six words. Thirty seconds, no more.", "Let's go"),
            test("Beginner words", "Round 1 of 3 · everyday words",
                listOf("Genuine", "Metal", "Squint", "Whisper", "Jumble", "Borrow")),
            test("Intermediate words", "Round 2 of 3 · literary words",
                listOf("Morose", "Impeccable", "Squander", "Whet", "Pervasive", "Deportment")),
            test("Advanced words", "Round 3 of 3 · rare words",
                listOf("Lucubration", "Quixotic", "Numinous", "Superincumbent", "Callipygian", "Logophile")),
            Loading,
            Profile,
            Growth,
            Languages,
            Account,
            Benefits,
            Manifesto(0),
            Manifesto(1),
            Gift,
            Reminder,
            Offer,
            Splash,
        )

        /**
         * The gift and the reminder promise three free days. They are shown
         * only when that is exactly what the member is about to be offered.
         */
        fun skipped(step: OnboardingStep, trialDays: Int?): Boolean = when (step) {
            Gift, Reminder -> trialDays != 3
            else -> false
        }

        /** The page after `index`, past the skipped ones; `steps.size` when the flow is over. */
        fun nextIndex(index: Int, trialDays: Int?, steps: List<OnboardingStep> = flow): Int {
            var target = index + 1
            while (target < steps.size - 1 && skipped(steps[target], trialDays)) target++
            return target
        }

        /** The page before `index`, past the interludes and the skipped ones. */
        fun previousIndex(index: Int, trialDays: Int?, steps: List<OnboardingStep> = flow): Int {
            var target = index - 1
            while (target > 0 && (steps[target].isInterlude || skipped(steps[target], trialDays))) target--
            return maxOf(target, 0)
        }
    }
}

/**
 * Where the member is in the onboarding, kept outside the composition:
 * choosing another language rebuilds every screen, and the member must stay
 * on the page they were on. The page number is also saved, so a member whose
 * app the system closed in the background comes back to it.
 */
internal object OnboardingSession {
    private const val INDEX_KEY = "onboardingIndex"

    var index by mutableIntStateOf(Prefs.int(INDEX_KEY, 0).coerceIn(0, OnboardingStep.flow.size - 1))
        private set
    /** The rows ticked on each question page, by page. */
    val answers = mutableStateMapOf<Int, Set<Int>>()
    var name by mutableStateOf(UserStore.state.displayName)
    var weekly by mutableIntStateOf(WeeklyGoal.current)
    /** True while the launch splash (SplashView, drawn by RootView) is on screen: the first page
     *  waits for it to lift, so it makes its entrance in view. Once per launch of the process. */
    var launching by mutableStateOf(true)
    // For the analytics: when the onboarding and the page on screen began, and the last page recorded.
    var startedAt = 0L
    var pageShownAt = 0L
    var loggedIndex = -1

    fun moveTo(page: Int) {
        index = page
        Prefs.putInt(INDEX_KEY, page)
    }

    /** The onboarding is over: nothing to come back to. The pages on screen stay as they are while they fade out. */
    fun finish() = Prefs.remove(INDEX_KEY)

    /** The onboarding is replayed (a tool for testing): it starts again from the first page. */
    fun reset() {
        index = 0
        Prefs.remove(INDEX_KEY)
        answers.clear()
        name = UserStore.state.displayName
        weekly = WeeklyGoal.current
        launching = true
        startedAt = 0L
        pageShownAt = 0L
        loggedIndex = -1
    }
}

/**
 * Runs the flow. Pages cross-fade with a slight rise; there is no swipe.
 * Every page change fires a soft haptic. The chevron, and the system back
 * gesture, go back one page.
 */
@Composable
fun OnboardingView(onFinish: () -> Unit) {
    val steps = OnboardingStep.flow
    val session = OnboardingSession
    val index = session.index
    val answers = session.answers
    val name = session.name
    val weekly = session.weekly
    val launching = session.launching
    // When the page last changed: two taps in a row must not skip a page.
    val lastMove = remember { mutableLongStateOf(0L) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (session.launching) {
            delay(SPLASH_MILLIS)
            session.launching = false
        }
    }

    // Records the page now on screen, and how long the one before it stayed.
    LaunchedEffect(index, launching) {
        if (launching || index == session.loggedIndex) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val previous = session.loggedIndex.takeIf { it in steps.indices }
        if (previous == null && session.startedAt == 0L) session.startedAt = now
        val details = mutableMapOf<String, Any?>(
            "step" to steps[index].analyticsName,
            "index" to index,
            "total" to steps.size,
        )
        if (previous != null) {
            details["prev_step"] = steps[previous].analyticsName
            details["prev_index"] = previous
            details["prev_seconds"] = Math.round((now - session.pageShownAt) / 100.0) / 10.0
            details["direction"] = if (previous < index) "forward" else "back"
        }
        session.pageShownAt = now
        session.loggedIndex = index
        Analytics.setScreen("onboarding")
        Analytics.track("onboarding_step", details)
    }

    /** Records an answer, under the question's own name. */
    fun logAnswer(question: String, chosen: List<String>, extra: Map<String, Any?> = emptyMap()) {
        val index = session.index
        Analytics.track("onboarding_answer", mapOf(
            "question" to question,
            "answers" to chosen,
            "answer" to chosen.joinToString(", "),
            "index" to index,
            "seconds" to Math.round((System.currentTimeMillis() - session.pageShownAt) / 100.0) / 10.0,
        ) + extra)
    }

    fun settled(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastMove.longValue <= 400) return false
        lastMove.longValue = now
        return true
    }

    val validName = name.isNotBlank()

    // Keep what the member answered on the page they are leaving.
    // Read from the session, not from this composition: a page fading out may still call it.
    fun save(step: OnboardingStep) {
        val index = session.index
        val name = session.name
        val weekly = session.weekly
        val validName = name.isNotBlank()
        when (step) {
            is OnboardingStep.Choice -> {
                val chosen = (answers[index] ?: emptySet()).sorted().mapNotNull {
                    if (it < step.options.size) step.options[it] else step.noneOption
                }
                if (chosen.isNotEmpty()) {
                    UserStore.setOnboarding(step.key, chosen)
                    logAnswer(step.key, chosen, mapOf("multiple" to step.multiple, "options" to step.options.size))
                    if (step.key == AcquisitionSource.QUESTION) AcquisitionSource.record(chosen.first())
                }
            }
            OnboardingStep.Name -> if (validName) {
                UserStore.setName(name)
                Analytics.track("onboarding_name", mapOf("length" to name.trim().length))
            }
            OnboardingStep.WeeklyGoal -> {
                UserStore.setOnboarding(WeeklyGoal.QUESTION, listOf("$weekly"))
                logAnswer(WeeklyGoal.QUESTION, listOf("$weekly"))
            }
            OnboardingStep.Language -> logAnswer("Which language do you want to enrich?", listOf(Translations.language.code),
                mapOf("device_language" to AppLanguage.device().code))
            OnboardingStep.Theme -> logAnswer("Theme", listOf("${Settings.theme.value}"))
            else -> Unit
        }
    }

    fun advance() {
        val index = session.index
        lastMove.longValue = System.currentTimeMillis()
        val target = OnboardingStep.nextIndex(index, Subscriptions.trialDays)
        if (target < steps.size) {
            session.moveTo(target)
        } else {
            Analytics.track("onboarding_completed", mapOf(
                "seconds" to ((System.currentTimeMillis() - session.startedAt) / 1000).toInt(),
                "pages" to steps.size,
                "is_premium" to Subscriptions.isPremium,
                "has_account" to Backend.hasAccount,
            ))
            Analytics.flush()
            session.finish()
            onFinish()
        }
    }

    fun next() {
        if (!settled()) return
        Haptics.page()
        val index = session.index
        save(steps[index])
        if (steps[index] == OnboardingStep.Name) {
            // Let the keyboard go first, or the next page is laid out above it and then stretches.
            focus.clearFocus()
            keyboard?.hide()
            scope.launch {
                delay(300)
                advance()
            }
        } else {
            advance()
        }
    }

    fun back() {
        val index = session.index
        if (index <= 0 || !settled()) return
        Haptics.page()
        Analytics.track("onboarding_back", mapOf("step" to steps[index].analyticsName, "index" to index))
        focus.clearFocus()
        session.moveTo(OnboardingStep.previousIndex(index, Subscriptions.trialDays))
    }

    // The system back follows the arrow; on the first page it leaves the app as usual.
    // The offer handles it itself, as its close button does.
    BackHandler(enabled = index > 0 && !launching && steps[index] != OnboardingStep.Offer) { back() }

    val isOffer = steps[index] == OnboardingStep.Offer
    val showsBar = index > 0 && index < steps.size - 1

    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            if (!isOffer) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                        .graphicsLayer { alpha = if (showsBar) 1f else 0f },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = { back() }, enabled = showsBar,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = tr("Back") }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Palette.ink,
                            modifier = Modifier.size(24.dp))
                    }
                    OnboardingProgress(index.toFloat() / maxOf(steps.size - 1, 1), Modifier.weight(1f))
                    // As wide as the arrow, so the bar is centred.
                    Spacer(Modifier.size(48.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!launching) {
                    AnimatedContent(
                        targetState = index,
                        transitionSpec = {
                            // The page that leaves is gone before the next one rises.
                            (fadeIn(tween(320, delayMillis = 120)) +
                                slideInVertically(tween(320, delayMillis = 120)) { it / 60 })
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "page",
                    ) { shown ->
                        Page(steps[shown], shown, answers, name, { session.name = it }, validName, weekly,
                            { session.weekly = it }, ::next)
                    }
                }
            }
        }
    }
}

@Composable
private fun Page(
    step: OnboardingStep,
    index: Int,
    answers: MutableMap<Int, Set<Int>>,
    name: String,
    setName: (String) -> Unit,
    validName: Boolean,
    weekly: Int,
    setWeekly: (Int) -> Unit,
    next: () -> Unit,
) {
    when (step) {
        OnboardingStep.Welcome -> WelcomePage(next)
        OnboardingStep.Language -> LanguagePage(next)
        is OnboardingStep.Choice -> ChoicePage(
            title = step.title, subtitle = step.subtitle, art = OnboardingStep.art[step.key],
            options = step.options + listOfNotNull(step.noneOption), multiple = step.multiple,
            exclusiveLast = step.noneOption != null,
            selection = answers[index] ?: emptySet(), onSelection = { answers[index] = it }, next = next,
        )
        is OnboardingStep.Message -> OnboardingPage(cta = step.cta, next = next, centered = true) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(30.dp)) {
                if (step.image != null) FloatingArt(step.image, 210.dp)
                Speech(tr(step.title), tr(step.subtitle), mascot = if (step.image == null) 132.dp else 84.dp)
            }
        }
        OnboardingStep.Name -> NamePage(name, setName, validName, next)
        OnboardingStep.Hello -> HelloPage(next)
        OnboardingStep.WeeklyGoal -> WeeklyGoalPage(weekly, setWeekly, next)
        OnboardingStep.Yearly -> YearPage(next)
        OnboardingStep.Daily -> DailyPage(next)
        OnboardingStep.Streak -> StreakPage(next)
        OnboardingStep.Notifications -> NotificationsPage(next)
        OnboardingStep.Theme -> OnboardingPage(cta = "Continue", next = next,
            title = tr("Which theme would you like to start with?"),
            subtitle = tr("It colours your words. You can change it later."), mascot = 60.dp) {
            Box(Modifier.rise(0.15)) { ThemeGrid() }
        }
        OnboardingStep.Loading -> LoadingPage(next)
        OnboardingStep.Profile -> ProfilePage(next)
        OnboardingStep.Account -> AccountPage(next)
        OnboardingStep.Offer -> OfferView(onContinue = next, source = "onboarding")
        OnboardingStep.Growth -> GrowthPage(next)
        OnboardingStep.Languages -> LanguagesPage(next)
        OnboardingStep.Benefits -> BenefitsPage(next)
        is OnboardingStep.Manifesto -> ManifestoPage(step.part, next)
        OnboardingStep.Gift -> GiftPage(next)
        OnboardingStep.Reminder -> ReminderPage(next)
        OnboardingStep.Splash -> SplashPage(next)
    }
}
