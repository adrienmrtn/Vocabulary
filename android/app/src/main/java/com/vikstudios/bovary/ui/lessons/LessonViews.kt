package com.vikstudios.bovary.ui.lessons

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.LessonStep
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.feed.feedBottomRoom
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The page in the feed

/** The lessons read in the direction of the language they teach. */
@Composable
private fun LessonDirection(content: @Composable () -> Unit) {
    val direction = if (Translations.language.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

/**
 * A lesson in the feed, as `LessonPage` on iOS: its picture from edge to
 * edge on the upper half, ending on a curve; then what it is, its title, a
 * few lines that make one want to open it, and a button to begin. `lemma` is
 * the word of the dictionary this lesson tells: its heart is then the word's
 * own favorite.
 */
@Composable
fun LessonPage(lesson: Lesson, lemma: String? = null, open: () -> Unit) {
    val context = LocalContext.current
    val isWord = lesson.isWord
    val liked = if (lemma != null) UserStore.isFavorite(lemma) else LessonProgress.isLiked(lesson.id)
    LaunchedEffect(lesson.id) { LessonPictures.prepare(lesson) }

    fun begin(source: String) {
        Analytics.track("lesson_opened", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to source))
        open()
    }

    val density = LocalDensity.current
    val arc = remember(density) {
        val edge = with(density) { 10.dp.toPx() }
        val rise = with(density) { 70.dp.toPx() }
        GenericShape { size, _ ->
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - edge)
            quadraticTo(size.width / 2f, size.height - rise, 0f, size.height)
            close()
        }
    }

    LessonDirection {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
            val half = maxHeight * 0.5f
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(half)) {
                    LessonPicture(lesson.cover, Modifier.fillMaxSize().clip(arc).clearAndSetSemantics { })
                    // Like and share, on the picture's lower corner.
                    Column(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val scale by animateFloatAsState(if (liked) 1.08f else 1f, spring(dampingRatio = 0.55f), label = "liked")
                        val likeLabel = tr("Like")
                        Box(Modifier.size(46.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                            .softShadow(7.dp, CircleShape, 0.2f).clip(CircleShape).background(Color.White)
                            .semantics { contentDescription = likeLabel; selected = liked; role = Role.Button }
                            .pressable {
                                val now = !liked
                                if (now) Haptics.success() else Haptics.tap()
                                if (lemma != null) {
                                    if (UserStore.isFavorite(lemma) != now) UserStore.toggleFavorite(lemma)
                                } else {
                                    LessonProgress.setLiked(lesson.id, now)
                                }
                                Analytics.track("lesson_liked", mapOf("id" to lesson.id, "liked" to now))
                            }, contentAlignment = Alignment.Center) {
                            Icon(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                                tint = if (liked) Palette.accentPink else Palette.ink, modifier = Modifier.size(22.dp))
                        }
                        val shareLabel = tr("Share")
                        Box(Modifier.size(46.dp).softShadow(7.dp, CircleShape, 0.2f).clip(CircleShape).background(Color.White)
                            .semantics { contentDescription = shareLabel; role = Role.Button }
                            .pressable {
                                Haptics.tap()
                                val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "${lesson.title} — ${LessonText.plain(lesson.hook)}")
                                context.startActivity(Intent.createChooser(intent, null))
                            }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Share, null, tint = Palette.ink, modifier = Modifier.size(21.dp))
                        }
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth()
                        .pressable(ripple = false) { Haptics.tap(); begin("card") }
                        .padding(horizontal = 24.dp).padding(top = 2.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.height(26.dp).clip(CircleShape)
                        .background(if (isWord) Palette.sunYellow else Palette.cloud).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center) {
                        Text(tr(if (isWord) "Word" else "Great speech").uppercase(Translations.language.locale),
                            style = sans(12, FontWeight.Bold).copy(letterSpacing = 0.8.sp), color = Palette.ink, maxLines = 1)
                    }
                    Column {
                        if (lesson.hand.isNotEmpty()) {
                            Text(lesson.hand, style = sans(15), color = Palette.muted, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                        }
                        FitText(lesson.title, slab(if (isWord) 46 else 36), Palette.ink,
                            Modifier.fillMaxWidth().semantics { heading() }, maxLines = if (isWord) 1 else 2,
                            textAlign = TextAlign.Start)
                        val pronunciation = lesson.pronunciation
                        if (!pronunciation.isNullOrEmpty()) {
                            Text(pronunciation, style = sans(16, FontWeight.Medium), color = Palette.muted, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    Text(LessonText.styled(lesson.hook, strong = Palette.ink), style = sans(16).copy(lineHeight = 24.sp),
                        color = Palette.ink, overflow = TextOverflow.Ellipsis)
                }
                // The pill of the app, with a play mark after its title.
                Box(
                    Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(59.dp)
                        .background(Palette.blueDark, CircleShape).padding(bottom = 3.dp)
                        .clip(CircleShape).background(Palette.brandBlue)
                        .semantics { role = Role.Button }
                        .pressable { Haptics.tap(); begin("button") },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Start"), style = sans(17, FontWeight.SemiBold), color = Color.White, maxLines = 1)
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                // The tab bar sits below.
                Spacer(Modifier.height(feedBottomRoom() + 14.dp))
            }
        }
    }
}

// The lesson, read

/**
 * A lesson read from top to bottom, as `LessonView` on iOS. Each tap on the
 * button brings the next passage under the ones already read and brings it
 * up to the upper third of the screen; nothing is ever replaced.
 */
@Composable
fun LessonView(lesson: Lesson, close: () -> Unit) {
    val count = lesson.steps.size
    var revealed by remember(lesson.id) { mutableIntStateOf(1) }
    // The answer picked in each quiz, and the subject picked in each mould, by passage.
    val picked = remember(lesson.id) { mutableStateMapOf<Int, Int>() }
    val topic = remember(lesson.id) { mutableStateMapOf<Int, Int>() }
    var cheering by remember(lesson.id) { mutableStateOf(false) }
    val finished = revealed >= count
    val last = lesson.steps.getOrNull(revealed - 1)
    // The passage just shown is a question with no right answer yet.
    val locked = last != null && last.type == "quiz" && picked[revealed - 1] != last.answer

    val scroll = rememberScrollState()
    val tops = remember(lesson.id) { HashMap<Int, Float>() }
    var viewport by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val opened = remember(lesson.id) { System.currentTimeMillis() }
    val shown = rememberUpdatedState(revealed)

    LaunchedEffect(lesson.id) { LessonPictures.prepare(lesson) }
    DisposableEffect(lesson.id) {
        onDispose {
            Analytics.track("lesson_closed", mapOf(
                "id" to lesson.id,
                "passages" to shown.value,
                "of" to count,
                "seconds" to ((System.currentTimeMillis() - opened) / 1000).toInt(),
            ))
        }
    }

    fun advance() {
        if (locked) return
        Haptics.page()
        if (finished) {
            Haptics.success()
            cheering = true
            return
        }
        val target = revealed
        revealed += 1
        if (revealed >= count) {
            LessonProgress.markRead(lesson.id)
            Analytics.track("lesson_finished", mapOf("id" to lesson.id, "kind" to lesson.kind))
        }
        // Once the passage is in the page, bring it up to 38 % of the height.
        scope.launch {
            repeat(2) { withFrameNanos { } }
            val top = tops[target] ?: return@launch
            scroll.animateScrollTo((top - viewport * 0.38f).roundToInt().coerceAtLeast(0),
                spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessLow))
        }
    }

    LessonDirection {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Column(Modifier.fillMaxSize()) {
                LessonHeader(revealed, count, close)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().onSizeChanged { viewport = it.height }) {
                    // Room under the last passage, so it can rise to the upper third.
                    val room = maxOf(160.dp, maxHeight * 0.85f)
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll)
                            .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = room),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        for (index in 0 until minOf(revealed, count)) {
                            key(index) {
                                Box(Modifier.fillMaxWidth()
                                    .onGloballyPositioned { tops[index] = it.positionInParent().y }.rise()) {
                                    Passage(lesson, index, picked, topic)
                                }
                            }
                        }
                    }
                    // The button that brings the next passage, on a white fade over the text.
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0f), 0.38f to Color.White,
                                1f to Color.White))
                            .padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 10.dp),
                    ) {
                        PrimaryButton(if (locked) "Pick the right sentence" else if (finished) "Finish" else "Continue",
                            enabled = !locked, haptic = false) { advance() }
                    }
                }
            }
            if (cheering) LessonBravo(lesson.title, close)
        }
    }
}

/** The way out, and how far into the lesson the member is. */
@Composable
private fun LessonHeader(revealed: Int, count: Int, close: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val label = tr("Close")
        Box(Modifier.size(40.dp).semantics { contentDescription = label; role = Role.Button }.clip(CircleShape)
            .background(Palette.mist).pressable { Haptics.tap(); close() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, null, tint = Palette.ink, modifier = Modifier.size(19.dp))
        }
        val fraction by animateFloatAsState(minOf(revealed, count).toFloat() / maxOf(count, 1),
            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "progress")
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Palette.line).clearAndSetSemantics { }) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Palette.teal))
        }
    }
}

// Passages

@Composable
private fun Passage(lesson: Lesson, index: Int, picked: MutableMap<Int, Int>, topic: MutableMap<Int, Int>) {
    val step = lesson.steps[index]
    when (step.type) {
        "image" -> PictureBlock(step)
        "question" -> Headline(step.text ?: "", 24)
        "title" -> TitleBlock(step)
        "word" -> WordBlock(step)
        "split" -> SplitBlock(step)
        "quote" -> QuoteBlock(step)
        "quiz" -> QuizBlock(lesson, step, index, picked)
        "mould" -> MouldBlock(step, index, topic)
        else -> Paragraph(step)
    }
}

@Composable
private fun Prose(source: String, modifier: Modifier = Modifier) {
    Text(LessonText.styled(source), style = sans(18).copy(lineHeight = 28.sp), color = Palette.ink, modifier = modifier)
}

@Composable
private fun Small(source: String) {
    Text(LessonText.styled(source), style = sans(13).copy(lineHeight = 18.sp), color = Palette.muted)
}

@Composable
private fun Headline(text: String, size: Int) {
    Text(text, style = slab(size).copy(lineHeight = (size * 1.2f).sp), color = Palette.ink,
        modifier = Modifier.semantics { heading() })
}

@Composable
private fun Kicker(text: String, color: Color) {
    Text(text, style = sans(12, FontWeight.Bold).copy(letterSpacing = 0.8.sp), color = color)
}

@Composable
private fun Paragraph(step: LessonStep) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Prose(step.text ?: "")
        step.note?.let { Small(it) }
    }
}

@Composable
private fun PictureBlock(step: LessonStep) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LessonFigure(step.asset ?: "", step.alt ?: "")
        step.caption?.let { Small(it) }
    }
}

@Composable
private fun TitleBlock(step: LessonStep) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        step.kicker?.let { Kicker(it, Color(0xFF8A1552)) }
        Headline(step.title ?: "", 34)
    }
}

@Composable
private fun WordBlock(step: LessonStep) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        step.kicker?.let { Kicker(it, Palette.deepTeal) }
        step.text?.let { Prose(it) }
        // The word on a card of its own, in the mist of the blue.
        Column(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Palette.blueTint)
            .padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FitText(step.word ?: "", slab(42), Palette.blueDark, Modifier.fillMaxWidth().semantics { heading() },
                textAlign = TextAlign.Start)
            step.meta?.let { Text(it, style = sans(14), color = Palette.muted) }
        }
    }
}

/**
 * A word that comes apart: its pieces start joined, then step away from one
 * another, each on its own colour.
 */
@Composable
private fun SplitBlock(step: LessonStep) {
    val parts = step.parts ?: emptyList()
    var apart by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(450)
        apart = true
    }
    val gap by animateDpAsState(if (apart) 10.dp else 0.dp, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "gap")
    val inset by animateDpAsState(if (apart) 16.dp else 2.dp, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "inset")
    val ground by animateFloatAsState(if (apart) 1f else 0f, tween(400), label = "ground")
    val grounds = listOf(Palette.sunYellow, Palette.cloud)
    val inks = listOf(Palette.deepTeal, Color(0xFF8A1552))
    val spoken = parts.joinToString(" + ")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).clearAndSetSemantics { contentDescription = spoken },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap.coerceAtLeast(0.dp))) {
            parts.forEachIndexed { index, part ->
                Box(Modifier.height(58.dp).clip(RoundedCornerShape(14.dp))
                    .background(grounds[index % grounds.size].copy(alpha = ground.coerceIn(0f, 1f)))
                    .padding(horizontal = inset.coerceAtLeast(0.dp)), contentAlignment = Alignment.Center) {
                    Text(part, style = slab(32), color = inks[index % inks.size], maxLines = 1)
                }
                if (apart && index < parts.size - 1) {
                    Text("+", style = sans(20, FontWeight.Bold), color = Palette.muted)
                }
            }
        }
        step.text?.let { Prose(it) }
    }
}

/** A quotation in a serif italic; what the lesson is about stands out in blue. */
@Composable
private fun QuoteBlock(step: LessonStep) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(LessonText.styled(step.quote ?: "", strong = Palette.blueDark, strongGround = Palette.mint),
            style = TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 22.sp,
                lineHeight = 31.sp),
            color = Palette.ink,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Palette.mist)
                .padding(horizontal = 20.dp, vertical = 18.dp))
        step.text?.let { Prose(it) }
    }
}

@Composable
private fun QuizBlock(lesson: Lesson, step: LessonStep, index: Int, picked: MutableMap<Int, Int>) {
    val options = step.options ?: emptyList()
    val choice = picked[index]
    val isRight = choice != null && choice == step.answer
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Headline(step.heading ?: "", 21)
        options.forEachIndexed { option, text ->
            val on = choice == option
            val good = option == step.answer
            val shape = RoundedCornerShape(16.dp)
            Text(text, style = sans(17, FontWeight.Medium), color = Palette.ink,
                modifier = Modifier.fillMaxWidth().semantics { selected = on; role = Role.Button }.clip(shape)
                    .background(if (on) (if (good) Palette.mint else Color(0xFFFFF1E0)) else Color.White)
                    .border(if (on) 2.dp else 1.dp,
                        if (on) (if (good) Palette.deepTeal else Color(0xFFB4530A)) else Palette.line, shape)
                    .pressable {
                        if (isRight) return@pressable
                        if (good) Haptics.success() else Haptics.error()
                        picked[index] = option
                        Analytics.track("lesson_quiz_answered", mapOf("id" to lesson.id, "right" to good))
                    }
                    .padding(horizontal = 16.dp, vertical = 15.dp))
        }
        val feedback = if (choice == null) null else if (isRight) step.right else step.wrong
        if (feedback != null) Prose(feedback, Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun MouldBlock(step: LessonStep, index: Int, topic: MutableMap<Int, Int>) {
    val topics = step.topics ?: emptyList()
    val chosen = minOf(topic[index] ?: 0, maxOf(topics.size - 1, 0))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Headline(step.heading ?: "", 21)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.forEachIndexed { option, entry ->
                val on = option == chosen
                Box(Modifier.height(40.dp).semantics { selected = on; role = Role.Button }.clip(CircleShape)
                    .background(if (on) Palette.deepTeal else Color.White).border(1.5.dp, Palette.deepTeal, CircleShape)
                    .pressable { Haptics.select(); topic[index] = option }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center) {
                    Text(entry.name, style = sans(15, FontWeight.Bold), color = if (on) Color.White else Palette.deepTeal,
                        maxLines = 1)
                }
            }
        }
        topics.getOrNull(chosen)?.let { entry ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Palette.mint).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                entry.lines.forEach { line ->
                    Text(LessonText.styled(line, strong = Palette.deepTeal), style = sans(19).copy(lineHeight = 28.sp),
                        color = Palette.ink)
                }
            }
        }
    }
}

// The end of a lesson

private class ConfettiPiece(val x: Float, val y: Float, val w: Float, val h: Float, val angle: Float, val color: Color)

/**
 * The end of a lesson: confetti, a word of praise, then back to the feed. It
 * closes by itself after a moment, or at a tap.
 */
@Composable
private fun LessonBravo(title: String, done: () -> Unit) {
    val pieces = remember {
        val colors = listOf(Palette.teal, Palette.blueDark, Color(0xFFFFE08A), Color(0xFFF27BB1), Color(0xFF4D9DF2))
        val widths = listOf(8f, 10f, 14f)
        val heights = listOf(14f, 18f, 8f)
        List(54) {
            ConfettiPiece(Random.nextFloat(), 0.05f + Random.nextFloat() * 0.95f, widths.random(), heights.random(),
                Random.nextFloat() * 90f, colors.random())
        }
    }
    val fall = remember { Animatable(0f) }
    val shown = remember { Animatable(0f) }
    val latest = rememberUpdatedState(done)
    LaunchedEffect(Unit) {
        launch { fall.animateTo(1f, tween(2200, easing = LinearEasing)) }
        launch { shown.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
        delay(2400)
        latest.value()
    }
    val density = LocalDensity.current.density
    Box(Modifier.fillMaxSize().background(Color.White).semantics(mergeDescendants = true) { role = Role.Button }
        .pressable(ripple = false) { done() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            pieces.forEachIndexed { index, piece ->
                val t = ((fall.value * 2.2f - (index % 14) * 0.05f) / 1.5f).coerceIn(0f, 1f)
                val eased = 1f - (1f - t) * (1f - t)
                val w = piece.w * density
                val h = piece.h * density
                val x = piece.x * size.width
                val y = -30f * density + (piece.y * size.height + 30f * density) * eased
                rotate(piece.angle + 160f * eased, Offset(x, y)) {
                    drawRoundRect(piece.color.copy(alpha = 0.9f), topLeft = Offset(x - w / 2f, y - h / 2f),
                        size = Size(w, h), cornerRadius = CornerRadius(3f * density, 3f * density))
                }
            }
        }
        Column(Modifier.padding(horizontal = 32.dp).graphicsLayer {
            alpha = shown.value.coerceIn(0f, 1f)
            translationY = (1f - shown.value) * 16f * density
        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(84.dp).graphicsLayer {
                val scale = 0.4f + 0.6f * shown.value
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape).background(Palette.teal), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(42.dp))
            }
            Text(tr("Bravo!"), style = hand(54), color = Palette.deepTeal, textAlign = TextAlign.Center)
            Text(tr("Lesson complete").uppercase(Translations.language.locale),
                style = sans(13, FontWeight.Bold).copy(letterSpacing = 1.sp), color = Palette.muted,
                textAlign = TextAlign.Center)
            Text(title, style = slab(24), color = Palette.ink, textAlign = TextAlign.Center)
        }
    }
}
