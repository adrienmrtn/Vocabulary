package com.vikstudios.bovary.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.vikstudios.bovary.analytics.AcquisitionSource
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.billing.Trial
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.LessonIntro
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Streak
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.SPLASH_MILLIS
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingProgress
import com.vikstudios.bovary.ui.onboarding.kit.StoryPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
 * there is no swipe. Every page change fires a soft haptic. A chevron, and the
 * system back, go back one page.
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

    // The pictures of the first lessons of the feed are fetched now, so none is waited for later.
    // The same goes for the speeches fanned out a few pages on.
    val language = Translations.language
    LaunchedEffect(language) {
        withContext(Dispatchers.IO) {
            val covers = LessonCatalog.today().take(4) + LessonCatalog.all.filter { it.kind == Lesson.SPEECH }.take(3)
            LessonPictures.prefetch(covers.map { it.cover })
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
                val chosen = (session.answers[index] ?: emptySet()).sorted().mapNotNull { step.options.getOrNull(it) }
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

    fun back() {
        if (session.index == 0 || !settled()) return
        Haptics.page()
        val index = session.index
        Analytics.track("onboarding_back", mapOf("step" to steps[index].analyticsName, "index" to index))
        focus.clearFocus()
        keyboard?.hide()
        session.moveTo(OnboardingStep.previousIndex(index))
    }

    // The trial pages run on their own and say when they are done: no tap to
    // debounce there, only a page that must still be the trial.
    fun trialDone() {
        if (steps[session.index] != OnboardingStep.Trial) return
        Haptics.page()
        advance()
    }

    val isTrial = steps[index] == OnboardingStep.Trial
    val showsBar = OnboardingStep.showsBar(index)

    // On the first page the system back leaves the app as usual. The trial pages, and the
    // last one, handle it themselves.
    BackHandler(enabled = index > 0 && !launching && !isTrial) { if (showsBar) back() }

    // The room the status bar and the progress bar take: a page starts under it.
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHeight = 48.dp
    val dark = steps[index].isDark
    DarkStatusBar(dark)

    // The mint wash of the first page reaches the top of the screen, over the empty bar.
    val wash by animateFloatAsState(if (index == 0) 1f else 0f, tween(380), label = "wash")

    val ground by animateColorAsState(if (dark) Color.Black else Palette.cream, tween(350), label = "ground")
    Box(Modifier.fillMaxSize().background(ground)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = wash }
            .background(Brush.verticalGradient(0f to Color(0xFFDCEBFF), 0.78f to Color.White)))
        Box(Modifier.fillMaxSize().imePadding()) {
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
                    val step = steps[shown]
                    // The trial draws from edge to edge, and keeps the room of the system bars itself.
                    val room = if (step == OnboardingStep.Trial) Modifier
                        else Modifier.navigationBarsPadding().padding(top = status + barHeight)
                    Box(Modifier.fillMaxSize().wideMargins(600.dp).then(room)) {
                        Page(step, shown, { next() }, { trialDone() }, onLoggedIn = { returning ->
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
            // The trial fills the whole screen, so it has no bar above it.
            if (!isTrial) {
                // The bar keeps its place on every page, so the pages under it never jump.
                Row(
                    Modifier.statusBarsPadding().fillMaxWidth().wideMargins(600.dp).height(barHeight)
                        .padding(start = OnboardingLayout.side - 14.dp, end = OnboardingLayout.side)
                        .graphicsLayer { alpha = if (showsBar) 1f else 0f }
                        .then(if (showsBar) Modifier else Modifier.clearAndSetSemantics {}),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val label = tr("Back")
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .semantics { contentDescription = label; role = Role.Button }
                        .pressable(enabled = showsBar, onClick = { back() }), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBackIos, null, tint = if (dark) Color.White else Palette.ink,
                            modifier = Modifier.padding(start = 6.dp).size(20.dp))
                    }
                    OnboardingProgress(index.toFloat() / maxOf(steps.size - 1, 1), dark = dark)
                }
            }
        }
    }
}

/** The clock and the battery in white over a black page, then back to their usual ink. */
@Composable
private fun DarkStatusBar(dark: Boolean) {
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !dark
        onDispose { controller?.isAppearanceLightStatusBars = true }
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
            title = step.title, subtitle = step.subtitle, options = step.options, multiple = step.multiple,
            selection = session.answers[index] ?: emptySet(), onSelection = { session.answers[index] = it }, next = next,
        )
        is OnboardingStep.Talk -> TalkPage(step.lines.map { tr(it) }, step.cta, step.pose, next)
        OnboardingStep.Name -> NamePage(session.name, { session.name = it }, session.name.isNotBlank(), next)
        OnboardingStep.Secrets -> SecretsPage(next)
        OnboardingStep.Pocket -> ScenePage("scene_armchair", tr("Made for language lovers"),
            tr("Bovary is all the richness of your language, in your pocket"),
            tr("We created it for those who love their language."), next)
        OnboardingStep.Why -> WhyBovaryPage(next)
        OnboardingStep.Speeches -> SpeechesPage(next)
        OnboardingStep.Quotations -> QuotationsPage(next)
        OnboardingStep.Help -> StoryPage("art_lectern",
            tr("Bovary will help you never search for your words again, and impress the people you talk to."), next,
            tag = tr("We'll help you"))
        OnboardingStep.Dictionary -> DictionaryPage(next)
        OnboardingStep.Books -> BooksPage(next)
        OnboardingStep.Test -> WordTestPage(next)
        OnboardingStep.TestScore -> WordTestResultPage(next)
        OnboardingStep.Ranking -> WordTestRankingPage(next)
        OnboardingStep.LessonIntro -> LessonIntroPage(next)
        OnboardingStep.LessonDemo -> WordDemoLesson(WordTest.demoWord()?.first?.word.orEmpty(), next)
        OnboardingStep.ExpressionDemo -> ExpressionDemoLesson(next)
        OnboardingStep.Friends -> FriendsDuelPage(next)
        OnboardingStep.WeeklyGoal -> WeeklyGoalPage(session.weekly, { session.weekly = it }, next)
        OnboardingStep.Yearly -> YearPage(next)
        OnboardingStep.Streak -> StreakPage(next)
        OnboardingStep.Notifications -> NotificationsPage(next)
        OnboardingStep.MadeBy -> MadeByPage(next)
        OnboardingStep.Loading -> LoadingPage(next)
        OnboardingStep.Profile -> ProfilePage(next)
        OnboardingStep.Growth -> GrowthPage(next)
        OnboardingStep.Languages -> LanguagesPage(next)
        OnboardingStep.Account -> AccountPage(next)
        OnboardingStep.Trial -> TrialFlow(onFinish = trialDone)
        OnboardingStep.Splash -> SplashPage(next)
    }
}
