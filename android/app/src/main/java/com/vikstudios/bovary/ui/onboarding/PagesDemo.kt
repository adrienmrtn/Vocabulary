package com.vikstudios.bovary.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.lessons.LessonPictures
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

// What comes before the two short lessons to try (`DemoLessonPages.kt`).

/** The expression the onboarding tells, from `demoexpression_<code>.json`, English when there is none. */
@Serializable
internal data class DemoExpression(
    val expression: String,
    val meaning: String,
    val origin: String? = null,
    val story: String? = null,
    val example: String? = null,
    val tip: String? = null,
) {
    companion object {
        private val source = PerLanguage { code -> load(code) ?: load("en") }
        val current: DemoExpression? get() = source.current

        private fun load(code: String): DemoExpression? = assetText("demoexpression_$code.json")?.let { text ->
            runCatching { Catalog.json.decodeFromString<DemoExpression>(text) }.getOrNull()
                ?.takeIf { it.expression.isNotEmpty() && it.meaning.isNotEmpty() }
        }
    }
}

/** Bovary introduces the lesson to try, on a word the member did not know. */
@Composable
internal fun LessonIntroPage(next: () -> Unit) {
    val line = remember {
        val pick = WordTest.demoWord()
        when {
            pick == null -> tr("Let's see how one of my lessons works.")
            pick.second -> tr("Let's see how I can help you with one of my lessons, on « %@ », a word you said you didn't know.",
                pick.first.word)
            else -> tr("You knew every word! Let's see how one of my lessons works, on « %@ ».", pick.first.word)
        }
    }
    // The picture of that lesson is fetched now, so it is there when its story comes.
    LaunchedEffect(Unit) {
        val lesson = WordTest.demoWord()?.first?.word?.let(::lessonOf) ?: return@LaunchedEffect
        LessonPictures.prefetch(lesson.steps.mapNotNull { it.asset } + lesson.cover)
    }
    TalkPage(listOf(line), cta = "Show me", pose = "explore", next = next)
}
