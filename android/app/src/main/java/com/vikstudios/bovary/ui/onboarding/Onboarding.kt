package com.vikstudios.bovary.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.AcquisitionSource
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.SPLASH_MILLIS
import com.vikstudios.bovary.ui.onboarding.kit.MessagePage
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingProgress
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
    /** Bovary says something, on her own. */
    data class Message(val image: String?, val title: String, val subtitle: String, val cta: String) : OnboardingStep
    data object Name : OnboardingStep
    /** Bovary introduces herself, by the member's name. */
    data object Hello : OnboardingStep
    /** How many words a week, from 10 to 50, on a slider. */
    data object WeeklyGoal : OnboardingStep
    data object Yearly : OnboardingStep
    /** The word of the day, card by card: the word, its story, a quotation, its use. */
    data object Daily : OnboardingStep
    data object Streak : OnboardingStep
    /** The words through the day, and the right to notify (Android 13 and later), with a way to decline. */
    data object Notifications : OnboardingStep
    data object Theme : OnboardingStep
    /** A few minutes a day against no routine at all, as two curves. */
    data object Growth : OnboardingStep
    /** The other languages Bovary teaches, for someone learning one. */
    data object Languages : OnboardingStep
    /** What a richer vocabulary brings, written out word by word. */
    data object Benefits : OnboardingStep
    /** In two pages: the conviction first, then the name and the promise. */
    data class Manifesto(val part: Int) : OnboardingStep
    /**
     * The end: the gift of the free trial, the reminder promised, how the
     * trial goes, then the offer (TrialFlow).
     */
    data object Trial : OnboardingStep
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
            Growth -> "growth"
            Languages -> "languages"
            Benefits -> "benefits"
            is Manifesto -> "manifesto_${part + 1}"
            Trial -> "trial"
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

        /** The drawing of Bovary and the handwritten word on each page where she only talks. */
        val messageLook = mapOf(
            "You've come to the right place." to ("zen" to "Welcome!"),
            "Let's fill your shelves." to ("explore" to "Next up"),
            "Let's see where you stand." to ("cheer" to "Quick test"),
        )

        /**
         * The whole flow, as on iOS, without the three pages Android has no
         * use for: the Home Screen widget and its colour (there is no widget),
         * and the icon (Android keeps a single launcher icon).
         */
        val flow: List<OnboardingStep> = listOf(
            Welcome,
            Language,
            Message("onb_book", "You've come to the right place.",
                "A few questions, then we start.", "Continue"),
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
            multi("What would help you keep it up?",
                listOf("Getting regular reminders", "Tracking my progress", "Personalized quizzes and games")),
            Notifications,
            Theme,
            Message("onb_library", "Let's fill your shelves.",
                "Tell me what you like, I'll pick your words.", "Continue"),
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
            Trial,
            Splash,
        )

        /**
         * No page is skipped any more: the trial pages decide for themselves
         * what can be promised (TrialFlow).
         */
        @Suppress("UNUSED_PARAMETER")
        fun skipped(step: OnboardingStep): Boolean = false

        /** The page after `index`, past the skipped ones; `steps.size` when the flow is over. */
        fun nextIndex(index: Int, steps: List<OnboardingStep> = flow): Int {
            var target = index + 1
            while (target < steps.size - 1 && skipped(steps[target])) target++
            return target
        }

        /** The page before `index`, past the interludes and the skipped ones. */
        fun previousIndex(index: Int, steps: List<OnboardingStep> = flow): Int {
            var target = index - 1
            while (target > 0 && (steps[target].isInterlude || skipped(steps[target]))) target--
            return maxOf(target, 0)
        }

        /** The first and the last page stand alone, with no bar. */
        fun showsBar(index: Int, steps: List<OnboardingStep> = flow): Boolean = index > 0 && index < steps.size - 1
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
    /** Which way the last move went: pages glide in from that side. */
    var forward by mutableStateOf(true)
        private set
    /** The rows ticked on each question page, by page. */
    val answers = mutableStateMapOf<Int, Set<Int>>()
    var name by mutableStateOf(UserStore.state.displayName)
    var weekly by mutableIntStateOf(WeeklyGoal.current)
    /** The log-in sheet, opened from the first page by someone who already has an account. */
    var loggingIn by mutableStateOf(false)
    /** True while the launch splash (SplashView, drawn by RootView) is on screen: the first page
     *  waits for it to lift, so it makes its entrance in view. Once per launch of the process. */
    var launching by mutableStateOf(true)
    // For the analytics: when the onboarding and the page on screen began, and the last page recorded.
    var startedAt = 0L
    var pageShownAt = 0L
    var loggedIndex = -1

    fun moveTo(page: Int) {
        forward = page >= index
        index = page
        Prefs.putInt(INDEX_KEY, page)
    }

    /** The onboarding is over: nothing to come back to. The pages on screen stay as they are while they fade out. */
    fun finish() = Prefs.remove(INDEX_KEY)

    /** The onboarding is replayed (a tool for testing): it starts again from the first page. */
    fun reset() {
        index = 0
        forward = true
        Prefs.remove(INDEX_KEY)
        answers.clear()
        name = UserStore.state.displayName
        weekly = WeeklyGoal.current
        loggingIn = false
        launching = true
        startedAt = 0L
        pageShownAt = 0L
        loggedIndex = -1
    }
}

/**
 * Runs the flow. Pages cross-fade and glide in from the side they come from;
 * there is no swipe. Every page change fires a soft haptic. The chevron, and
 * the system back gesture, go back one page.
 */
@Composable
fun OnboardingView(onFinish: () -> Unit) {
    val steps = OnboardingStep.flow
    val session = OnboardingSession
    val index = session.index
    val launching = session.launching
    // When the page last changed: two taps in a row must not skip a page.
    val lastMove = remember { mutableLongStateOf(0L) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    // How far a page glides as it comes in, and as it leaves.
    val enter = with(LocalDensity.current) { 48.dp.roundToPx() }
    val leave = with(LocalDensity.current) { 32.dp.roundToPx() }

    LaunchedEffect(Unit) {
        if (session.launching) {
            // The app's splash covers the first moments: the first page rises as it fades.
            delay(SPLASH_MILLIS - 50)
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
        Analytics.track("onboarding_answer", mapOf(
            "question" to question,
            "answers" to chosen,
            "answer" to chosen.joinToString(", "),
            "index" to session.index,
            "seconds" to Math.round((System.currentTimeMillis() - session.pageShownAt) / 100.0) / 10.0,
        ) + extra)
    }

    fun settled(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastMove.longValue <= 400) return false
        lastMove.longValue = now
        return true
    }

    // Keep what the member answered on the page they are leaving.
    // Read from the session, not from this composition: a page fading out may still call it.
    fun save(step: OnboardingStep) {
        val index = session.index
        val name = session.name
        val weekly = session.weekly
        when (step) {
            is OnboardingStep.Choice -> {
                val chosen = (session.answers[index] ?: emptySet()).sorted().mapNotNull {
                    if (it < step.options.size) step.options[it] else step.noneOption
                }
                if (chosen.isNotEmpty()) {
                    UserStore.setOnboarding(step.key, chosen)
                    logAnswer(step.key, chosen, mapOf("multiple" to step.multiple, "options" to step.options.size))
                    if (step.key == AcquisitionSource.QUESTION) AcquisitionSource.record(chosen.first())
                }
            }
            OnboardingStep.Name -> if (name.isNotBlank()) {
                UserStore.setName(name)
                Analytics.track("onboarding_name", mapOf("length" to name.trim().length))
            }
            OnboardingStep.WeeklyGoal -> {
                UserStore.setOnboarding(WeeklyGoal.QUESTION, listOf("$weekly"))
                logAnswer(WeeklyGoal.QUESTION, listOf("$weekly"))
            }
            OnboardingStep.Language -> logAnswer("Which language do you want to enrich?", listOf(Translations.language.code),
                mapOf("device_language" to AppLanguage.device().code))
            OnboardingStep.Notifications -> {
                val start = Settings.reminderStart.value
                val end = Settings.reminderEnd.value
                logAnswer("Words per day", listOf("${Settings.remindersPerDay.value}"))
                logAnswer("Reminder hours", listOf("%02d:%02d-%02d:%02d".format(start / 60, start % 60, end / 60, end % 60)))
            }
            OnboardingStep.Theme -> logAnswer("Theme", listOf("${Settings.theme.value}"))
            else -> Unit
        }
    }

    fun finish() {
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

    fun advance() {
        // Counted from the moment the page really changes.
        lastMove.longValue = System.currentTimeMillis()
        val target = OnboardingStep.nextIndex(session.index)
        if (target < steps.size) session.moveTo(target) else finish()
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

    // The trial pages run on their own and say when they are done: no tap to
    // debounce there, only a page that must still be the trial.
    fun trialDone() {
        if (steps[session.index] != OnboardingStep.Trial) return
        Haptics.page()
        advance()
    }

    fun back() {
        val index = session.index
        if (index <= 0 || !settled()) return
        Haptics.page()
        Analytics.track("onboarding_back", mapOf("step" to steps[index].analyticsName, "index" to index))
        focus.clearFocus()
        session.moveTo(OnboardingStep.previousIndex(index))
    }

    val isTrial = steps[index] == OnboardingStep.Trial
    val showsBar = OnboardingStep.showsBar(index)

    // The system back follows the chevron; on the first page it leaves the app as usual.
    // The trial pages handle it themselves.
    BackHandler(enabled = index > 0 && !launching && !isTrial) { back() }

    // The mint wash of the first page reaches the top of the screen, over the empty bar.
    val wash by animateFloatAsState(if (index == 0) 1f else 0f, tween(380), label = "wash")

    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = wash }
            .background(Brush.verticalGradient(0f to Color(0xFFBFFFF9), 0.78f to Color.White)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // The trial fills the whole screen, so it has no bar above it.
            if (!isTrial) {
                // The bar keeps its place on every page, so the pages under it never jump.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                        .graphicsLayer { alpha = if (showsBar) 1f else 0f },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = { back() }, enabled = showsBar,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = tr("Back") }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBackIos, null, tint = Palette.ink,
                            modifier = Modifier.size(20.dp).padding(start = 4.dp))
                    }
                    OnboardingProgress(index.toFloat() / maxOf(steps.size - 1, 1), Modifier.weight(1f))
                    // As wide as the chevron, so the bar is centred.
                    Spacer(Modifier.size(48.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!launching) {
                    AnimatedContent(
                        targetState = index,
                        transitionSpec = {
                            val ahead = session.forward
                            // The page that leaves is gone before the next one glides in, so two
                            // titles are never read through each other.
                            (fadeIn(tween(300, delayMillis = 100)) +
                                slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 300f,
                                    visibilityThreshold = IntOffset(1, 1))) { if (ahead) enter else -enter })
                                .togetherWith(fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(tween(180, easing = FastOutLinearInEasing)) {
                                        if (ahead) -leave else leave
                                    })
                        },
                        label = "page",
                    ) { shown ->
                        Page(steps[shown], shown, ::next, ::trialDone, onLoggedIn = { returning ->
                            session.loggingIn = false
                            // An account that went through the onboarding before goes
                            // straight to the app; a new one carries on from the start.
                            if (returning) {
                                Analytics.track("onboarding_skipped_login", mapOf("index" to session.index))
                                Analytics.flush()
                                session.finish()
                                onFinish()
                            } else {
                                next()
                            }
                        })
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
    next: () -> Unit,
    trialDone: () -> Unit,
    onLoggedIn: (Boolean) -> Unit,
) {
    val session = OnboardingSession
    when (step) {
        OnboardingStep.Welcome -> {
            WelcomePage(next, login = { session.loggingIn = true })
            if (session.loggingIn) LoginSheet(onDismiss = { session.loggingIn = false }, done = onLoggedIn)
        }
        OnboardingStep.Language -> LanguagePage(next)
        is OnboardingStep.Choice -> ChoicePage(
            title = step.title, subtitle = step.subtitle,
            options = step.options + listOfNotNull(step.noneOption), multiple = step.multiple,
            exclusiveLast = step.noneOption != null,
            selection = session.answers[index] ?: emptySet(), onSelection = { session.answers[index] = it }, next = next,
        )
        is OnboardingStep.Message -> {
            val (pose, accent) = OnboardingStep.messageLook[step.title] ?: ("zen" to "Welcome!")
            MessagePage(pose, tr(accent), tr(step.title), tr(step.subtitle), step.cta, next)
        }
        OnboardingStep.Name -> NamePage(session.name, { session.name = it }, session.name.isNotBlank(), next)
        OnboardingStep.Hello -> HelloPage(next)
        OnboardingStep.WeeklyGoal -> WeeklyGoalPage(session.weekly, { session.weekly = it }, next)
        OnboardingStep.Yearly -> YearPage(next)
        OnboardingStep.Daily -> DailyPage(next)
        OnboardingStep.Streak -> StreakPage(next)
        OnboardingStep.Notifications -> NotificationsPage(next)
        OnboardingStep.Theme -> OnboardingPage(cta = "Continue", next = next,
            title = tr("Which theme would you like to start with?"),
            subtitle = tr("It colours your words. You can change it later.")) {
            OnboardingThemeCards()
        }
        OnboardingStep.Loading -> LoadingPage(next)
        OnboardingStep.Profile -> ProfilePage(next)
        OnboardingStep.Account -> AccountPage(next)
        OnboardingStep.Growth -> GrowthPage(next)
        OnboardingStep.Languages -> LanguagesPage(next)
        OnboardingStep.Benefits -> BenefitsPage(next)
        is OnboardingStep.Manifesto -> ManifestoPage(step.part, next)
        OnboardingStep.Trial -> TrialFlow(onFinish = trialDone)
        OnboardingStep.Splash -> SplashPage(next)
    }
}
