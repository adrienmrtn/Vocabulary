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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.CaptionedPicture
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.GlossaryHint
import com.vikstudios.bovary.ui.components.GlossaryNotes
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.WordPieces
import com.vikstudios.bovary.ui.components.hasNotePicture
import com.vikstudios.bovary.ui.components.link
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.feed.EmmaPose
import com.vikstudios.bovary.ui.feed.EmmaSays
import com.vikstudios.bovary.ui.lessons.LessonPicture
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.SmallCaps
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

// The two lessons to try (`LessonDemoPage` and `ExpressionDemoPage` on iOS):
// a word of the test, then an expression. Silent: no voice reads them.

/** What a screen of a demo shows, and the key of the button that leads to it. */
private class DemoScreen(val way: String, val content: @Composable () -> Unit)

/** The word and what it means, where it comes from, its story, how to use it, then praise. */
@Composable
internal fun WordDemoLesson(word: String, next: () -> Unit) {
    val demo = remember(word) { WordDemo.of(word) }
    if (demo == null) {
        // Nothing to try: the page steps aside.
        LaunchedEffect(Unit) { next() }
        return
    }
    val screens = remember(demo) {
        listOfNotNull(
            DemoScreen("") {
                DemoTitleCard { FitText(demo.word, slab(40), Palette.ink, smallest = 0.5f, textAlign = TextAlign.Center) }
                DemoFact("What it means", "obj_openbook", demo.definition, Palette.blueTint, 0.25)
                demo.example?.let { DemoExample(it, 0.4) }
            },
            DemoScreen("Where does it come from?") {
                DemoHeading("Where it comes from")
                if (demo.parts.isNotEmpty()) WordPieces(demo.parts, demo.join)
                DemoFact(null, "obj_quill", demo.etymology.orEmpty(), Palette.mist, 0.35)
                GlossaryHint(listOf(demo.etymology) + demo.parts.map { it.note }, Modifier.rise(0.45))
            },
            DemoScreen("And its story?") {
                DemoHeading("The story behind it")
                if (hasNotePicture(demo.image)) CaptionedPicture(demo.image.orEmpty(), demo.imageCaption, Modifier.rise(0.1))
                else WordCover(demo.word)
                DemoStory(demo.story.orEmpty())
            },
            if (!demo.hasUsage) null else DemoScreen("How do I use it?") {
                DemoHeading("How to use it")
                if (demo.synonyms.isNotEmpty()) DemoWords("Close in meaning", demo.synonyms, 0.12)
                demo.antonym?.let { DemoWords("The opposite", listOf(it), 0.22) }
                demo.tip?.let { DemoFact("Good to know", "obj_quill", it, Palette.mist, 0.32) }
            },
            DemoScreen("Got it") {
                DemoReward(tr("One more word in your pocket!"),
                    tr("« %@ » is now yours. Every lesson goes on with its history, examples and a quick game.", demo.word))
            },
        )
    }
    DemoScreens("Your first lesson", screens) {
        Analytics.track("onboarding_lesson_demo_done", mapOf("id" to demo.word))
        next()
    }
}

/** An expression, told like the lesson on a word. */
@Composable
internal fun ExpressionDemoLesson(next: () -> Unit) {
    val demo = remember { IdiomDemo.current }
    if (demo == null) {
        LaunchedEffect(Unit) { next() }
        return
    }
    val quoted = remember(demo) { Quotes.wrap(demo.expression) }
    val screens = remember(demo) {
        listOfNotNull(
            DemoScreen("") {
                DemoTitleCard {
                    FitImage("obj_bubble", Modifier.size(46.dp))
                    Text(quoted, style = slab(30).copy(lineHeight = 37.sp), color = Palette.ink, textAlign = TextAlign.Center)
                }
                DemoFact("What it means", "obj_openbook", demo.meaning, Palette.blueTint, 0.25)
                // The question its story opens with, when the catalogue tells it too.
                val hook = remember { ExpressionCatalog.all.firstOrNull { it.expression.equals(demo.expression, ignoreCase = true) }?.hook }
                if (!hook.isNullOrEmpty()) Box(Modifier.rise(0.45)) { EmmaSays(EmmaPose.THINK, hook, 120.dp) }
            },
            demo.origin?.let { origin ->
                DemoScreen("Where does this expression come from?") {
                    DemoHeading("Where it comes from")
                    if (demo.parts.isNotEmpty()) WordPieces(demo.parts, demo.join)
                    DemoFact(null, "obj_quill", origin, Palette.mist, 0.4)
                    GlossaryHint(listOf(origin) + demo.parts.map { it.note }, Modifier.rise(0.5))
                }
            },
            demo.story?.let { story ->
                DemoScreen("And its story?") {
                    DemoHeading("The story behind it")
                    if (hasNotePicture(demo.image)) CaptionedPicture(demo.image.orEmpty(), demo.imageCaption, Modifier.rise(0.1))
                    else FitImage("obj_lorgnette", Modifier.rise(0.1).fillMaxWidth().height(110.dp))
                    DemoStory(story)
                }
            },
            if (demo.example == null && demo.tip == null) null else DemoScreen("How do I use it?") {
                DemoHeading("How to use it")
                demo.example?.let { DemoExample(it, 0.12) }
                demo.tip?.let { DemoFact("Good to know", "obj_idea", it, Palette.mist, 0.25) }
            },
            DemoScreen("Got it") {
                DemoReward(tr("One more expression in your pocket!"),
                    tr("%@ is now yours. Every day, Bovary tells you where the expressions you use come from.", quoted))
            },
        )
    }
    DemoScreens("Your first expression", screens) {
        Analytics.track("onboarding_expression_demo_done", mapOf("expression" to demo.expression))
        next()
    }
}

/** One screen per tap: segments fill at the top, the system back goes back one screen. */
@Composable
private fun DemoScreens(tag: String, screens: List<DemoScreen>, onDone: () -> Unit) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val current = stage.coerceIn(screens.indices)
    fun turn(to: Int) {
        Haptics.page()
        stage = to
    }
    BackHandler(enabled = current > 0) { turn(current - 1) }
    GlossaryNotes {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 6.dp).clearAndSetSemantics {},
                Arrangement.spacedBy(6.dp)) {
                screens.indices.forEach { index ->
                    val fill by animateColorAsState(if (index <= current) Palette.brandBlue else Palette.line, tween(300), label = "segment")
                    Box(Modifier.weight(1f).height(5.dp).background(fill, CircleShape))
                }
            }
            AnimatedContent(current, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
                val way = if (targetState > initialState) 1 else -1
                val arrival = if (reducedMotion) fadeIn()
                else slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 200f)) { way * it } + fadeIn()
                arrival togetherWith fadeOut(tween(150))
            }, label = "demo") { shown ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = 18.dp, bottom = OnboardingLayout.gap),
                    Arrangement.spacedBy(16.dp)) {
                    TagPill(tr(tag))
                    screens[shown].content()
                }
            }
            OnboardingFooter(screens.getOrNull(current + 1)?.way ?: "Continue") {
                if (current == screens.lastIndex) onDone() else turn(current + 1)
            }
        }
    }
}

@Composable
private fun DemoTitleCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.pop(0.05).fillMaxWidth().softShadow(12.dp, shape).background(Color.White, shape)
        .border(2.dp, Palette.line, shape).padding(horizontal = 20.dp, vertical = 28.dp).semantics { heading() },
        Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) { content() }
}

@Composable
private fun DemoHeading(key: String) {
    Text(tr(key), style = slab(26), color = Palette.ink, modifier = Modifier.rise(0.02).semantics { heading() })
}

/** The story, and the line that says its underlined words answer a tap. */
@Composable
private fun DemoStory(text: String) {
    Text(remember(text) { Glossary.link(LessonText.styled(text)) }, style = sans(19).copy(lineHeight = 28.sp), color = Palette.ink,
        modifier = Modifier.rise(0.25))
    GlossaryHint(listOf(text), Modifier.rise(0.35))
}

/** The picture of the catalogue's lesson on the word, when there is one. */
@Composable
private fun WordCover(word: String) {
    val lesson = remember(word) {
        LessonCatalog.word(word.lowercase()) ?: LessonCatalog.all.firstOrNull { it.isWord && it.title.equals(word, ignoreCase = true) }
    }
    val step = lesson?.steps?.firstOrNull { it.type == "image" }
    val picture = step?.asset ?: lesson?.cover
    if (picture.isNullOrEmpty()) return FitImage("obj_book", Modifier.rise(0.1).fillMaxWidth().height(120.dp))
    LessonPicture(picture, Modifier.rise(0.1).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp))
        .semantics { step?.alt?.let { contentDescription = it } })
}

/** A drawing and a few lines on a tinted ground, under small capitals when there is a title. */
@Composable
private fun DemoFact(title: String?, icon: String, text: String, tint: Color, delay: Double) {
    Row(Modifier.rise(delay).fillMaxWidth().background(tint, RoundedCornerShape(20.dp)).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        FitImage(icon, Modifier.size(34.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            if (title != null) SmallCaps(title, size = 12, color = Palette.brandBlue)
            Text(remember(text) { Glossary.link(LessonText.styled(text)) }, style = sans(18).copy(lineHeight = 26.sp), color = Palette.ink)
        }
    }
}

/** A sentence that uses the word, set like a quotation. */
@Composable
private fun DemoExample(text: String, delay: Double) {
    Row(Modifier.rise(delay).height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(Palette.brandBlue, CircleShape))
        Column(Modifier.weight(1f).padding(vertical = 6.dp), Arrangement.spacedBy(6.dp)) {
            SmallCaps("In a sentence", size = 12, color = Palette.brandBlue)
            Text(text, style = sans(18).copy(lineHeight = 26.sp).readingItalic(), color = Palette.ink)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoWords(title: String, words: List<String>, delay: Double) {
    Column(Modifier.rise(delay), Arrangement.spacedBy(8.dp)) {
        SmallCaps(title, size = 12, color = Palette.brandBlue)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEach { word ->
                Text(word, style = sans(16, FontWeight.SemiBold), color = Palette.brandBlue,
                    modifier = Modifier.background(Palette.blueTint, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun DemoReward(title: String, text: String) {
    LaunchedEffect(Unit) { Haptics.success() }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Mascot(130.dp, "cheer")
        Text(title, style = slab(28).copy(lineHeight = 35.sp), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.1).semantics { heading() })
        Text(text, style = sans(17).copy(lineHeight = 24.sp), color = Palette.muted, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.2))
    }
}
