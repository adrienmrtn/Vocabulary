package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.lessons.LessonPicture
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.onboarding.kit.rememberSeconds
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

// The quotations of the onboarding: why Bovary exists, the great speeches and
// the famous quotes (OnboardingStory.swift).

/** Reads a file of the assets once per language, and again when the member picks another one. */
internal class PerLanguage<T>(private val load: (String) -> T) {
    private var kept: Pair<String, T>? = null

    val current: T
        get() {
            val code = Translations.language.code
            kept?.let { if (it.first == code) return it.second }
            val value = load(code)
            // Nothing is kept before the assets can be read.
            if (Catalog.appContext != null) kept = code to value
            return value
        }
}

/** The text of a file of the assets, or null when there is none. */
internal fun assetText(name: String): String? = Catalog.appContext?.let { context ->
    runCatching { context.assets.open(name).bufferedReader().use { it.readText() } }.getOrNull()
}

/**
 * The onboarding's quotations in the member's language, from
 * `obquotes_<code>.json`: the manifesto on black, and the famous quotes.
 * Every text in it is already in that language, never a key to translate.
 */
@Serializable
internal data class OnboardingQuotes(
    val manifesto: List<Manifesto> = emptyList(),
    val quotations: List<Famous> = emptyList(),
) {
    @Serializable
    data class Manifesto(
        val id: String,
        val author: String,
        val text: String,
        val source: String,
        /** A photograph in the assets; without one, the author's initials stand in a medallion. */
        val portrait: String? = null,
    ) {
        /** "Victor Hugo" gives "VH". */
        val initials: String
            get() {
                val words = author.split(" ").filter { it.firstOrNull()?.isLetter() == true }
                val picked = if (words.size > 1) listOf(words.first(), words.last()) else words
                return picked.joinToString("") { it.take(1) }.capitals()
            }
    }

    @Serializable
    data class Famous(
        val text: String,
        /** Who, and when: "René Descartes · 1637". */
        val author: String,
        /** What it really meant, told under the first card. */
        val explain: String? = null,
    )

    companion object {
        private val source = PerLanguage { code ->
            assetText("obquotes_$code.json")?.let { text ->
                runCatching { Catalog.json.decodeFromString<OnboardingQuotes>(text) }.getOrNull()
            } ?: OnboardingQuotes()
        }

        val current: OnboardingQuotes get() = source.current
    }
}

/** A quotation as it is read: in a book's letters, slanted where the script allows it. */
private fun bookish(size: Int): TextStyle =
    TextStyle(fontFamily = FontFamily.Serif, fontSize = size.sp, lineHeight = (size * 1.35f).sp).readingItalic()

/**
 * "Here's why we created Bovary": on black, the quotations come one per tap,
 * each with its photograph in black and white. The last tap moves on.
 */
@Composable
internal fun WhyBovaryPage(next: () -> Unit) {
    val quotes = remember { OnboardingQuotes.current.manifesto }
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    fun reveal() {
        shown++
        Haptics.page()
    }
    LaunchedEffect(Unit) {
        // The first one comes by itself, so the page never looks empty.
        delay(900)
        if (shown == 0) reveal()
    }
    val hint = tr("Tap to continue")
    fun advance() = if (shown < quotes.size) reveal() else next()
    Column(Modifier.fillMaxSize().tapAnywhere { advance() }
        .semantics { onClick(hint) { advance(); true } }) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
            .padding(start = OnboardingLayout.side, end = OnboardingLayout.side, top = OnboardingLayout.top, bottom = 20.dp)) {
            Column(Modifier.rise(0.05), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Here's why we created Bovary"), style = slab(30).copy(lineHeight = 37.sp), color = Color.White,
                    modifier = Modifier.semantics { heading() })
                Text(tr("Great minds said it long before us."), style = sans(17), color = Color.White.copy(alpha = 0.7f))
            }
            Column(Modifier.padding(top = 30.dp), verticalArrangement = Arrangement.spacedBy(26.dp)) {
                quotes.forEachIndexed { index, quote ->
                    val visible = index < shown
                    val view = remember { BringIntoViewRequester() }
                    LaunchedEffect(visible) { if (visible) view.bringIntoView() }
                    ManifestoRow(quote, Modifier.bringIntoViewRequester(view).reveal(visible)
                        .then(if (visible) Modifier else Modifier.clearAndSetSemantics {}))
                }
            }
        }
        val seconds = rememberSeconds()
        Text(hint, style = sans(15, FontWeight.SemiBold), color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                .graphicsLayer { alpha = 0.7f - 0.35f * (1 - cos(seconds.floatValue * PI.toFloat() / 1.1f)) / 2 }
                .clearAndSetSemantics {})
    }
}

@Composable
private fun ManifestoRow(quote: OnboardingQuotes.Manifesto, modifier: Modifier) {
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (quote.portrait != null) {
            Image(painterResource(Images.res(quote.portrait)), null, contentScale = ContentScale.Crop,
                colorFilter = grey, modifier = Modifier.size(56.dp).clip(CircleShape))
        } else {
            Box(Modifier.size(56.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Palette.blueDark, Palette.brandBlue)))
                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape).clearAndSetSemantics {},
                contentAlignment = Alignment.Center) {
                Text(quote.initials, style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp), color = Color.White, maxLines = 1)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(Quotes.wrap(quote.text), style = bookish(19), color = Color.White)
            Text("${quote.author} · ${quote.source}", style = sans(13), color = Color.White.copy(alpha = 0.6f))
        }
    }
}

/** A photograph in black and white. */
private val grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

// Speeches

/**
 * "Speeches that changed history": three speech lessons fan out like cards
 * laid on a table, then one sentence that stayed rises over them.
 */
@Composable
internal fun SpeechesPage(next: () -> Unit) {
    val context = LocalContext.current
    // Three great speeches of the language being learned, those with a picture at hand first.
    val speeches = remember {
        LessonCatalog.of(Lesson.SPEECH).sortedByDescending { LessonPictures.has(context, it.cover) }.take(3)
    }
    var fanned by remember { mutableStateOf(false) }
    var quoted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        fanned = true
        Haptics.page()
        delay(700)
        quoted = true
        Haptics.tap()
    }
    val fan by animateFloatAsState(if (fanned) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 80f), label = "fan")
    val pop by animateFloatAsState(if (quoted) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 200f), label = "quote")
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth().height(330.dp).padding(top = 34.dp).clearAndSetSemantics {},
                contentAlignment = Alignment.Center) {
                speeches.forEachIndexed { index, lesson ->
                    val spread = index - (speeches.size - 1) / 2f
                    SpeechCard(lesson, Modifier.zIndex(if (spread == 0f) 2f else 1f).graphicsLayer {
                        rotationZ = spread * 9f * fan
                        translationX = spread * 86f * fan * density
                        translationY = abs(spread) * 18f * fan * density
                    })
                }
                val shape = RoundedCornerShape(18.dp)
                Text(Quotes.wrap("I have a dream."), style = bookish(19), color = Palette.ink,
                    modifier = Modifier.zIndex(3f).offset(y = (-138).dp).graphicsLayer {
                        alpha = pop.coerceIn(0f, 1f)
                        scaleX = 0.4f + 0.6f * pop
                        scaleY = 0.4f + 0.6f * pop
                        rotationZ = -4f
                    }.softShadow(10.dp, shape, 0.22f).background(Color.White, shape).padding(horizontal = 16.dp, vertical = 11.dp))
            }
            TagPill(tr("Great speeches"), Modifier.rise(0.3))
            Text(tr("Relive the speeches that changed history"), style = slab(29).copy(lineHeight = 36.sp),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.rise(0.35).semantics { heading() })
            Text(tr("Who spoke, what was at stake, and the words that carried the crowd."), style = sans(17),
                color = Palette.muted, textAlign = TextAlign.Center, modifier = Modifier.rise(0.45))
        }
    }
}

@Composable
private fun SpeechCard(lesson: Lesson, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.size(168.dp, 236.dp).softShadow(12.dp, shape, 0.18f).background(Color.White, shape).padding(4.dp)
        .clip(RoundedCornerShape(16.dp))) {
        LessonPicture(lesson.cover, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(lesson.title, style = sans(14, FontWeight.Bold), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(lesson.hand, style = sans(11), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// Quotations

/** "Famous quotes, finally explained": three cards land one after the other; the first opens to tell what it meant. */
@Composable
internal fun QuotationsPage(next: () -> Unit) {
    val quotes = remember { OnboardingQuotes.current.quotations.take(3) }
    var shown by remember { mutableIntStateOf(0) }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        for (index in quotes.indices) {
            delay(if (index == 0) 450 else 380)
            shown = index + 1
            Haptics.select()
        }
        delay(500)
        opened = true
    }
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FitImage("obj_bubble", Modifier.pop(0.05).height(70.dp))
            Text(tr("Famous quotes, finally explained"), style = slab(29).copy(lineHeight = 36.sp), color = Palette.ink,
                textAlign = TextAlign.Center, modifier = Modifier.rise(0.1).semantics { heading() })
            Text(tr("Who said it, when, and what it really meant."), style = sans(17), color = Palette.muted,
                textAlign = TextAlign.Center, modifier = Modifier.rise(0.15))
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quotes.forEachIndexed { index, quote ->
                    val side = if (index % 2 == 0) -1 else 1
                    val landed by animateFloatAsState(if (index < shown) 1f else 0f,
                        spring(dampingRatio = 0.78f, stiffness = 160f), label = "card")
                    Column(Modifier.graphicsLayer {
                        alpha = landed.coerceIn(0f, 1f)
                        translationX = side * 30f * (1 - landed) * density
                        rotationZ = side * 4f * (1 - landed)
                    }.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (index == 0) Palette.blueTint else Palette.mist)
                        .padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(Quotes.wrap(quote.text), style = bookish(18), color = Palette.ink)
                        Text(quote.author, style = sans(13), color = Palette.muted)
                        if (index == 0 && !quote.explain.isNullOrEmpty()) {
                            AnimatedVisibility(opened, enter = fadeIn() + expandVertically()) {
                                Text(quote.explain, style = sans(14).copy(lineHeight = 20.sp), color = Palette.blueDark,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// Books a year

private const val BOOKS_QUESTION = "How many books do you read a year?"

/** How many books a year, from none to fifty and more. The pile of books grows with the answer. */
@Composable
internal fun BooksPage(next: () -> Unit) {
    var count by rememberSaveable { mutableIntStateOf(6) }
    val verdict = when (count) {
        0 -> "No problem, I'll bring the stories to you."
        in 1..4 -> "A few good books, that's a fine start."
        in 5..14 -> "A real reader!"
        in 15..39 -> "A great reader. You'll love the rare words."
        else -> "A devourer of books. Respect."
    }
    val pile by animateDpAsState(90.dp + 1.6.dp * count, spring(dampingRatio = 0.7f), label = "pile")
    OnboardingPage(cta = "Continue", title = tr(BOOKS_QUESTION), subtitle = tr("Roughly, there's no wrong answer."),
        next = {
            UserStore.setOnboarding(BOOKS_QUESTION, listOf("$count"))
            Analytics.track("onboarding_answer", mapOf("question" to BOOKS_QUESTION, "answer" to "$count"))
            next()
        }) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.rise(0.1).height(180.dp), contentAlignment = Alignment.BottomCenter) {
                FitImage("obj_books", Modifier.height(pile))
            }
            Text(if (count >= 50) "50+" else "$count", style = sans(64, FontWeight.Bold), color = Palette.brandBlue,
                modifier = Modifier.padding(top = 10.dp))
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                Text(tr(verdict), style = sans(16, FontWeight.SemiBold), color = Palette.ink, textAlign = TextAlign.Center)
            }
            GoalSlider(count, 0..50, tr(BOOKS_QUESTION), { count = it },
                Modifier.padding(horizontal = 14.dp).padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clearAndSetSemantics {}) {
                Text("0", style = sans(13, FontWeight.SemiBold), color = Palette.muted, modifier = Modifier.weight(1f))
                Text("50+", style = sans(13, FontWeight.SemiBold), color = Palette.muted)
            }
        }
    }
}
