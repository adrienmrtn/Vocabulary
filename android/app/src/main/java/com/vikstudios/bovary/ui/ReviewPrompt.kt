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
 * Google Play's own rating prompt, twice at most, as on iOS: once on arriving
 * in the app for the first time, once after a few days of use. Play decides
 * whether it is shown at all.
 */
object ReviewPrompt {
    /** 0: never asked. 1: asked on arriving in the app. 2: asked again after a few days. */
    private const val STAGE_KEY = "reviewStage"
    /** When the first request was made, in milliseconds since 1970. */
    private const val FIRST_KEY = "reviewFirstAsk"

    /** Whether to ask now. Pure, for the tests. */
    fun shouldAsk(stage: Int, activeDays: Int, now: Long, firstAsk: Long): Boolean =
        stage == 0 || (stage == 1 && activeDays >= 4 && now - firstAsk >= 3 * 86_400_000L)

    suspend fun maybeAsk(activity: Activity) {
        val stage = Prefs.int(STAGE_KEY, 0)
        val now = System.currentTimeMillis()
        if (!shouldAsk(stage, UserStore.state.activityDays.size, now, Prefs.long(FIRST_KEY, 0))) return
        delay(2_500)
        if (stage == 0) Prefs.putLong(FIRST_KEY, now)
        Prefs.putInt(STAGE_KEY, stage + 1)
        Analytics.track("rating_prompt_requested", mapOf("screen" to Analytics.currentScreen, "stage" to stage + 1))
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
