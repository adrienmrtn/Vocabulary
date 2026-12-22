package com.vikstudios.bovary.ui.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Shared helpers of the onboarding pages.

/** The whole page answers a tap (pages that play themselves), under whatever answers one of its own. */
internal fun Modifier.tapAnywhere(onTap: () -> Unit): Modifier = composed {
    val tap by rememberUpdatedState(onTap)
    pointerInput(Unit) { detectTapGestures { tap() } }
}

/** The weekly goal: any number of words from 10 to 50, chosen on a slider. */
object WeeklyGoal {
    const val QUESTION = "How many words do you want to learn per week?"
    val range = 10..50
    const val STANDARD = 30

    /** What the member chose, or the standard goal before they have. */
    val current: Int
        get() {
            val answer = UserStore.state.onboarding[QUESTION]?.firstOrNull() ?: ""
            val number = answer.takeWhile { it.isDigit() }.toIntOrNull() ?: return STANDARD
            return number.coerceIn(range)
        }
}

/** The activity behind a Compose context, for sign-in and permission requests. */
internal fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** A time of day, kept as minutes since midnight, in the app's language. */
internal fun clock(minutes: Int): String =
    LocalTime.of(minutes / 60 % 24, minutes % 60)
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Translations.language.locale))

/** Whether the app's language writes times on 24 hours. */
internal fun uses24Hours(): Boolean =
    !LocalTime.of(15, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(Translations.language.locale)).contains("3")
