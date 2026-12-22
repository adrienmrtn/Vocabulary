package com.vikstudios.bovary.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.lessons.LessonPicture
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.SmallCaps
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

// The two short lessons to try: one on a word of the test, one on an
// expression of the language. Silent: no voice reads them.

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
    TalkPage(listOf(line), cta = "Show me", pose = "explore", next = next)
}

/** One screen of a demo: the key of the button that leaves it, and what it shows. */
private class DemoStage(val cta: String, val content: @Composable () -> Unit)

/** A short lesson, one screen per tap: segments fill at the top, the system back goes back one screen. */
@Composable
private fun DemoPager(tag: String, stages: List<DemoStage>, onDone: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val current = stage.coerceIn(stages.indices)
    fun advance() {
        if (current == stages.size - 1) return onDone()
        Haptics.page()
        stage = current + 1
    }
    BackHandler(enabled = current > 0) {
        Haptics.page()
        stage = current - 1
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 6.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            stages.indices.forEach { dot ->
                val fill by animateColorAsState(if (dot <= current) Palette.brandBlue else Palette.line, tween(300), label = "dot")
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(fill))
            }
        }
        AnimatedContent(current, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            (slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 200f)) { way * it } + fadeIn())
                .togetherWith(fadeOut(tween(150)))
        }, label = "stage") { shown ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = 18.dp, bottom = OnboardingLayout.gap),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TagPill(tr(tag))
                stages[shown].content()
            }
        }
        OnboardingFooter(stages[current].cta, onClick = ::advance)
    }
}

/** A short lesson to try: the word and what it means, where it comes from, its story, how to use it, then praise. */
@Composable
internal fun LessonDemoPage(next: () -> Unit) {
    val card = remember { WordTest.demoWord()?.first }
    val lesson = remember { card?.lesson }
    if (card == null) {
        // Nothing to try: the page steps aside.
        LaunchedEffect(Unit) { next() }
        return
    }
    val stages = remember {
        listOfNotNull(
            DemoStage("Where does it come from?") {
                TitleCard { FitText(card.word, slab(40), Palette.ink, smallest = 0.5f, textAlign = TextAlign.Center) }
                DemoNote("What it means", "obj_openbook", card.definition, Palette.blueTint, 0.25)
                card.example?.let { DemoSentence(it, 0.4) }
            },
            DemoStage("And its story?") {
                DemoTitle("Where it comes from")
                DemoNote(null, "obj_quill", card.etymology.orEmpty(), Palette.mist, 0.2)
            },
            DemoStage(if (card.hasUsage) "How do I use it?" else "Got it") {
                DemoTitle("The story behind it")
                val picture = lesson?.steps?.firstOrNull { it.type == "image" }?.asset ?: lesson?.cover
                if (picture.isNullOrEmpty()) DemoArt("obj_book") else LessonPicture(picture,
                    Modifier.rise(0.1).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp)))
                DemoText(card.story.orEmpty())
            },
            if (!card.hasUsage) null else DemoStage("Got it") {
                DemoTitle("How to use it")
                if (card.synonyms.isNotEmpty()) DemoChips("Close in meaning", card.synonyms, 0.12)
                card.antonym?.let { DemoChips("The opposite", listOf(it), 0.22) }
                card.tip?.let { DemoNote("Good to know", "obj_quill", it, Palette.mist, 0.32) }
            },
            DemoStage("Continue") {
                DemoPraise(tr("One more word in your pocket!"),
                    tr("« %@ » is now yours. Every lesson goes on with its history, examples and a quick game.", card.word))
            },
        )
    }
    DemoPager("Your first lesson", stages) {
        Analytics.track("onboarding_lesson_demo_done", mapOf("id" to card.word))
        next()
    }
}

/** A quick lesson on an expression, told like the lesson on a word. */
@Composable
internal fun ExpressionDemoPage(next: () -> Unit) {
    val demo = remember { DemoExpression.current }
    if (demo == null) {
        LaunchedEffect(Unit) { next() }
        return
    }
    val quoted = remember { Quotes.wrap(demo.expression) }
    val stages = remember {
        val told = listOfNotNull<Pair<String, @Composable () -> Unit>>(
            "" to {
                TitleCard {
                    FitImage("obj_bubble", Modifier.size(46.dp))
                    Text(quoted, style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink, textAlign = TextAlign.Center)
                }
                DemoNote("What it means", "obj_openbook", demo.meaning, Palette.blueTint, 0.25)
            },
            demo.origin?.let { origin ->
                "Where does this expression come from?" to {
                    DemoTitle("Where it comes from")
                    DemoNote(null, "obj_quill", origin, Palette.mist, 0.2)
                }
            },
            demo.story?.let { story ->
                "And its story?" to {
                    DemoTitle("The story behind it")
                    DemoArt("obj_lorgnette")
                    DemoText(story)
                }
            },
            if (demo.example == null && demo.tip == null) null else "How do I use it?" to {
                DemoTitle("How to use it")
                demo.example?.let { DemoSentence(it, 0.12) }
                demo.tip?.let { DemoNote("Good to know", "obj_idea", it, Palette.mist, 0.25) }
            },
            "Got it" to {
                DemoPraise(tr("One more expression in your pocket!"),
                    tr("%@ is now yours. Every day, Bovary tells you where the expressions you use come from.", quoted))
            },
        )
        // The button of each screen announces the next one.
        told.mapIndexed { index, (_, content) -> DemoStage(told.getOrNull(index + 1)?.first ?: "Continue", content) }
    }
    DemoPager("Your first expression", stages) {
        Analytics.track("onboarding_expression_demo_done", mapOf("expression" to demo.expression))
        next()
    }
}

// The pieces of the two demos

@Composable
private fun TitleCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.pop(0.05).fillMaxWidth().softShadow(12.dp, shape).background(Color.White, shape)
        .border(2.dp, Palette.line, shape).padding(horizontal = 20.dp, vertical = 28.dp).semantics { heading() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun DemoTitle(key: String) {
    Text(tr(key), style = slab(26), color = Palette.ink, modifier = Modifier.rise(0.02).semantics { heading() })
}

@Composable
private fun DemoArt(name: String) {
    FitImage(name, Modifier.rise(0.1).fillMaxWidth().height(116.dp))
}

@Composable
private fun DemoText(text: String) {
    Text(LessonText.styled(text), style = sans(19).copy(lineHeight = 28.sp), color = Palette.ink, modifier = Modifier.rise(0.25))
}

/** A drawing and a few lines on a tinted ground, under small capitals when there is a title. */
@Composable
private fun DemoNote(title: String?, icon: String, text: String, tint: Color, delay: Double) {
    Row(Modifier.rise(delay).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(tint).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FitImage(icon, Modifier.size(34.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (title != null) SmallCaps(title, size = 12, color = Palette.brandBlue)
            Text(LessonText.styled(text), style = sans(18).copy(lineHeight = 26.sp), color = Palette.ink)
        }
    }
}

/** A sentence that uses the word, set like a quotation. */
@Composable
private fun DemoSentence(text: String, delay: Double) {
    Row(Modifier.rise(delay).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(Palette.brandBlue))
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallCaps("In a sentence", size = 12, color = Palette.brandBlue)
            Text(text, style = sans(18).copy(lineHeight = 26.sp).readingItalic(), color = Palette.ink)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoChips(title: String, words: List<String>, delay: Double) {
    Column(Modifier.rise(delay), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallCaps(title, size = 12, color = Palette.brandBlue)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEach { word ->
                Text(word, style = sans(16, FontWeight.SemiBold), color = Palette.brandBlue,
                    modifier = Modifier.clip(CircleShape).background(Palette.blueTint).padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun DemoPraise(title: String, text: String) {
    LaunchedEffect(Unit) { Haptics.success() }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Mascot(130.dp, "cheer")
        Text(title, style = slab(28).copy(lineHeight = 35.sp), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.1).semantics { heading() })
        Text(text, style = sans(17).copy(lineHeight = 24.sp), color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.2))
    }
}
