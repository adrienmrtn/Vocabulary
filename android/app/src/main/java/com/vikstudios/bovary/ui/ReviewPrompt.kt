package com.vikstudios.bovary.ui

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.UserStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Google Play's own rating prompt, as on iOS: once in the onboarding, on the
 * page that says why Bovary was made, once in the first lesson, then twice at most from the tabs, once
 * after three days of use and once more after a week of use and at least a
 * week later. Play decides whether it is shown at all.
 */
object ReviewPrompt {
    /** 0: never asked. 1: asked after three days of use. 2: asked again after a week. */
    private const val STAGE_KEY = "reviewStage"
    /** When the first request was made, in milliseconds since 1970. */
    private const val FIRST_KEY = "reviewFirstAsk"
    /** Whether the onboarding already asked. */
    private const val ONBOARDING_KEY = "reviewOnboardingAsked"
    /** Whether the first lesson already asked. */
    private const val LESSON_KEY = "reviewLessonAsked"

    /** Whether to ask now. Pure, for the tests. */
    fun shouldAsk(stage: Int, activeDays: Int, now: Long, firstAsk: Long): Boolean =
        (stage == 0 && activeDays >= 3) ||
            (stage == 1 && activeDays >= 7 && now - firstAsk >= 7 * 86_400_000L)

    suspend fun maybeAsk(activity: Activity) {
        val stage = Prefs.int(STAGE_KEY, 0)
        val now = System.currentTimeMillis()
        if (!shouldAsk(stage, UserStore.state.activityDays.size, now, Prefs.long(FIRST_KEY, 0))) return
        delay(2_500)
        if (stage == 0) Prefs.putLong(FIRST_KEY, now)
        Prefs.putInt(STAGE_KEY, stage + 1)
        Analytics.track("rating_prompt_requested", mapOf("screen" to Analytics.currentScreen, "stage" to stage + 1))
        launch(activity)
    }

    /** Once, on the onboarding page that says why Bovary was made. */
    suspend fun askInOnboarding(activity: Activity) {
        if (Prefs.bool(ONBOARDING_KEY, false)) return
        Prefs.putBool(ONBOARDING_KEY, true)
        Analytics.track("rating_prompt_requested", mapOf("screen" to Analytics.currentScreen, "stage" to 0))
        launch(activity)
    }

    /** The last "Continue" but one of a lesson: a single passage is still hidden. */
    fun isLessonMoment(revealed: Int, count: Int): Boolean = revealed >= count - 1

    /** Once ever: at the last "Continue" but one of the first lesson read that far. */
    suspend fun askInLesson(activity: Activity, revealed: Int, count: Int) {
        if (!isLessonMoment(revealed, count) || Prefs.bool(LESSON_KEY, false)) return
        // Once the passage has settled. A second tap meanwhile must not ask again.
        delay(800)
        if (Prefs.bool(LESSON_KEY, false)) return
        Prefs.putBool(LESSON_KEY, true)
        Analytics.track("rating_prompt", mapOf("from" to "first_lesson"))
        launch(activity)
    }

    private suspend fun launch(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        val info = suspendCancellableCoroutine<com.google.android.play.core.review.ReviewInfo?> { continuation ->
            manager.requestReviewFlow().addOnCompleteListener { task ->
                continuation.resume(if (task.isSuccessful) task.result else null)
            }
        }
        if (info == null) {
            Analytics.track("rating_prompt_result", mapOf("shown" to false, "available" to false))
            return
        }
        // Play never says whether its prompt was shown: only that the flow ended.
        manager.launchReviewFlow(activity, info).addOnCompleteListener { task ->
            Analytics.track("rating_prompt_result", mapOf("available" to true, "completed" to task.isSuccessful))
        }
    }
}
