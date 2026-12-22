package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate as drawRotated
import androidx.compose.ui.graphics.drawscope.scale as drawScaled
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ReviewPrompt
import com.vikstudios.bovary.ui.components.Bubble
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.onboarding.kit.DriftingRow
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.onboarding.kit.Thumb
import com.vikstudios.bovary.ui.onboarding.kit.fadedSides
import com.vikstudios.bovary.ui.onboarding.kit.rememberSeconds
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import java.text.BreakIterator
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// The pages of the onboarding where Bovary speaks, and those that tell what
// the app is with a picture (OnboardingStory.swift).

/** When each character of a line appears, in seconds: a breath after a comma, a longer one after a full stop. */
internal fun typingSchedule(pieces: List<String>): FloatArray {
    var time = 0f
    return FloatArray(pieces.size) { index ->
        time.also {
            time += when (pieces[index]) {
                ".", ":", "!", "?", "…", "。", "！", "？" -> 0.2f
                ",", ";", "，", "、", "،" -> 0.1f
                else -> 0.03f
            }
        }
    }
}

/** The characters of a line as they are read: an accent or a joined emoji stays with its letter. */
internal fun characters(line: String): List<String> {
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(line)
    var start = iterator.first()
    return buildList {
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            add(line.substring(start, end))
            start = end
            end = iterator.next()
        }
    }
}

/**
 * Bovary says one line or more, typed letter by letter at a speaking pace. A
 * tap while she types shows the whole line; the next one moves on. The lines
 * are already translated, the button is a key.
 */
@Composable
internal fun TalkPage(lines: List<String>, cta: String, pose: String, next: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val line = lines[index.coerceIn(lines.indices)]
    val pieces = remember(line) { characters(line) }
    // How many characters can be read; the whole line once she is done.
    var shown by remember(line) { mutableIntStateOf(if (reducedMotion) pieces.size else 0) }
    val typing = shown < pieces.size
    val last = index >= lines.size - 1
    LaunchedEffect(line) {
        if (reducedMotion) return@LaunchedEffect
        val times = typingSchedule(pieces)
        delay(450)
        val start = withFrameNanos { it }
        var ticks = 0
        while (shown < pieces.size) {
            val now = withFrameNanos { (it - start) / 1e9f }
            val reached = times.count { it <= now }
            // A tap may have shown the whole line meanwhile.
            shown = maxOf(shown, reached)
            // A light tick every few letters, like a pen on paper.
            if (reached / 5 > ticks && shown < pieces.size) {
                ticks = reached / 5
                Haptics.select()
            }
        }
    }
    // Reads the state at the time of the tap, never a value kept from an earlier line.
    fun advance() {
        when {
            shown < pieces.size -> {
                shown = pieces.size
                Haptics.tap()
            }
            index < lines.size - 1 -> {
                Haptics.page()
                index++
            }
            else -> next()
        }
    }
    OnboardingPage(cta = if (last) cta else "Continue", next = { advance() }, centered = true,
        modifier = Modifier.tapAnywhere { if (typing) advance() }) {
        Column(Modifier.fillMaxWidth().padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((-12).dp)) {
            Mascot(150.dp, pose)
            Bubble(Modifier.rise(0.1), pointer = false) {
                // The whole line holds its place from the start: the bubble does not grow while it is typed.
                val cut = pieces.take(shown).sumOf { it.length }
                Text(buildAnnotatedString {
                    append(line)
                    addStyle(SpanStyle(color = Color.Transparent), cut, line.length)
                }, style = sans(23, FontWeight.SemiBold).copy(lineHeight = 31.sp), color = Palette.ink,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        .clearAndSetSemantics { contentDescription = line; liveRegion = LiveRegionMode.Polite })
            }
            if (lines.size > 1) {
                Row(Modifier.padding(top = 30.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    lines.indices.forEach { dot ->
                        val width by animateFloatAsState(if (dot == index) 18f else 6f, spring(dampingRatio = 0.8f), label = "dot")
                        Box(Modifier.size(width.dp, 6.dp).clip(CircleShape)
                            .background(if (dot <= index) Palette.brandBlue else Palette.line))
                    }
                }
            }
        }
    }
}

// The wall of words

private class WallRow(val pictures: List<String>, val speed: Float)

/** Pictures that ship with the app, never the same one in two rows; the middle one has those of the topics. */
private val wall = listOf(
    WallRow(listOf("lesson_sibylle", "lesson_w_ephemere", "lesson_hugo", "lesson_w_onirique", "lesson_venus",
        "lesson_w_limpide", "lesson_gargantua", "lesson_w_ferveur"), 15f),
    WallRow(listOf("iso_emotions", "iso_literature", "iso_history", "iso_debate", "iso_nature", "iso_science",
        "iso_travel", "iso_society", "iso_voices"), -19f),
    WallRow(listOf("lesson_s_pericles", "lesson_w_felicite", "lesson_rimbaud", "lesson_w_sagace", "lesson_spartans",
        "lesson_w_truculent", "lesson_helene", "lesson_w_allegresse", "lesson_lincoln"), 12f),
)

/** Three rows of the lessons' pictures that drift slowly, each its own way, every picture swaying a little. */
@Composable
private fun WordWall(modifier: Modifier) {
    val seconds = rememberSeconds()
    val shape = RoundedCornerShape(18.dp)
    Column(modifier.fadedSides(0.14f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        wall.forEachIndexed { index, row ->
            DriftingRow(row.pictures.size, 78.dp, 10.dp, 92.dp, row.speed, seconds) { item ->
                val wave = item * 0.9f + index * 1.7f
                Thumb(row.pictures[item], 78.dp, Modifier.graphicsLayer {
                    rotationZ = sin(seconds.floatValue * 0.55f + wave) * 2.4f
                    translationY = sin(seconds.floatValue * 0.8f + wave) * 5f * density
                }.softShadow(6.dp, shape).clip(shape).background(Palette.mist).border(3.dp, Color.White, shape))
            }
        }
    }
}

/** "Discover the secrets of your language every day": the wall of words, the promise, and the rating. */
@Composable
internal fun SecretsPage(next: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = OnboardingLayout.gap),
            horizontalAlignment = Alignment.CenterHorizontally) {
            WordWall(Modifier.padding(top = 14.dp).rise(0.05))
            Text(tr("Discover the secrets of your language every day"), style = slab(28).copy(lineHeight = 35.sp),
                color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 18.dp).rise(0.25)
                    .semantics { heading() })
            Text(tr("Get cultured without even noticing."), style = sans(17), color = Palette.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 12.dp).rise(0.35))
            RatingBadge(Modifier.padding(top = 22.dp).rise(0.5))
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

/** The rating, alone and centred between two laurels: 4.8 and five stars. */
@Composable
private fun RatingBadge(modifier: Modifier) {
    val rating = remember { NumberFormat.getNumberInstance(Translations.language.locale).format(4.8) }
    val label = tr("Rated %@ out of 5", rating)
    Row(modifier.clip(RoundedCornerShape(24.dp)).background(Palette.mist).padding(horizontal = 22.dp, vertical = 16.dp)
        .clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Laurel(mirrored = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rating, style = slab(46), color = Palette.ink)
            Stars(17.dp, 3.dp, 0.6)
            Text(tr("average rating"), style = sans(14, FontWeight.SemiBold), color = Palette.muted,
                modifier = Modifier.padding(top = 6.dp))
        }
        Laurel(mirrored = true)
    }
}

/** Five stars that pop in one after the other. */
@Composable
private fun Stars(side: Dp, gap: Dp, delay: Double) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(5) { star ->
            Icon(Icons.Filled.Star, null, tint = Palette.sunYellow, modifier = Modifier.pop(delay + star * 0.08).size(side))
        }
    }
}

/** A branch of laurel that curves around what stands beside it. */
@Composable
private fun Laurel(mirrored: Boolean) {
    val flip = mirrored != (LocalLayoutDirection.current == LayoutDirection.Rtl)
    Canvas(Modifier.size(32.dp, 62.dp)) {
        drawScaled(if (flip) -1f else 1f, 1f) {
            val radius = 28.dp.toPx()
            val center = Offset(size.width + 2.dp.toPx(), size.height * 0.47f)
            val leaf = Size(11.dp.toPx(), 5.5.dp.toPx())
            for (step in 0..5) {
                // From the foot of the branch, near the middle, up to its tip.
                val angle = 108f + step * 24f
                val radians = Math.toRadians(angle.toDouble()).toFloat()
                for (side in listOf(-1, 1)) {
                    val reach = radius + side * 4.dp.toPx()
                    val spot = Offset(center.x + cos(radians) * reach, center.y + sin(radians) * reach)
                    drawRotated(angle + 90f - side * 32f, spot) {
                        drawOval(Palette.sunYellow, Offset(spot.x - leaf.width / 2, spot.y - leaf.height / 2), leaf)
                    }
                }
            }
        }
    }
}

// Pages told with a picture

/** The title of a page told with a picture, and a quieter line under it. Both already translated. */
@Composable
private fun StoryText(title: String, subtitle: String, size: Int = 28, delay: Double = 0.2) {
    Text(title, style = slab(size).copy(lineHeight = (size * 1.25f).sp), color = Palette.ink, textAlign = TextAlign.Center,
        modifier = Modifier.rise(delay).semantics { heading() })
    Text(subtitle, style = sans(17).copy(lineHeight = 24.sp), color = Palette.muted, textAlign = TextAlign.Center,
        modifier = Modifier.rise(delay + 0.1))
}

/** One of the drawings of the kit on a soft blue ground, slowly breathing, with a title and a quieter line. */
@Composable
internal fun ScenePage(scene: String, tag: String, title: String, subtitle: String, next: () -> Unit) {
    val seconds = rememberSeconds()
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.rise(0.05).padding(bottom = 10.dp).fillMaxWidth().height(320.dp).clip(RoundedCornerShape(28.dp))
                .background(Palette.blueTint).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                FitImage(scene, Modifier.fillMaxSize().padding(26.dp).graphicsLayer {
                    val scale = 0.98f + 0.07f * (1 - cos(seconds.floatValue * PI.toFloat() / 6)) / 2
                    scaleX = scale
                    scaleY = scale
                })
            }
            TagPill(tag, Modifier.rise(0.15))
            StoryText(title, subtitle, size = 30, delay = 0.22)
        }
    }
}

/** Reading books without the dictionary: an open book, Bovary, and three rare words. */
@Composable
internal fun DictionaryPage(next: () -> Unit) {
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(260.dp, 200.dp).clearAndSetSemantics {}) {
                FitImage("obj_openbook", Modifier.pop(0.05).fillMaxHeight().width(230.dp))
                Mascot(92.dp, "zen", Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 12.dp))
            }
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Ineffable", "Laconic", "Petrichor").forEachIndexed { index, word ->
                    Box(Modifier.pop(0.3 + index * 0.15).weight(1f, fill = false).heightIn(min = 32.dp).clip(CircleShape)
                        .background(Palette.blueTint).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        FitText(tr(word), sans(14, FontWeight.SemiBold), Palette.brandBlue, smallest = 0.7f)
                    }
                }
            }
            StoryText(tr("With Bovary, you can also read books without ever reaching for the dictionary."),
                tr("The rare words of the great books become yours, one a day."))
        }
    }
}

/** Duels in the onboarding: a podium, a medal and a flame, and Bovary as referee. */
@Composable
internal fun FriendsDuelPage(next: () -> Unit) {
    OnboardingPage(cta = "Continue", next = next) {
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.widthIn(max = 300.dp).fillMaxWidth().height(220.dp).clearAndSetSemantics {},
                contentAlignment = Alignment.Center) {
                FitImage("iso_podium", Modifier.pop(0.05).size(220.dp))
                FitImage("iso_medal_promotion", Modifier.align(Alignment.CenterStart).offset(y = (-40).dp).rotate(-10f)
                    .pop(0.35).size(70.dp))
                FitImage("iso_flame", Modifier.align(Alignment.CenterEnd).offset(y = (-40).dp).rotate(8f).pop(0.5).size(64.dp))
            }
            Row(Modifier.rise(0.15).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Mascot(64.dp, "cheer")
                Text(tr("Duels"), style = sans(13, FontWeight.Bold), color = Color.White,
                    modifier = Modifier.clip(CircleShape).background(Palette.brandBlue)
                        .padding(horizontal = 12.dp, vertical = 6.dp))
            }
            StoryText(tr("You can also challenge your friends to see who masters the language best."),
                tr("Quick duels on words, expressions and quotes. The best one wins the trophies."))
        }
    }
}

// Made by language lovers

private val writers = listOf(
    listOf("char_flaubert", "portrait_twain", "char_sand", "portrait_camus", "char_austen", "portrait_kipling") to 18f,
    listOf("char_woolf", "portrait_wittgenstein", "char_dickinson", "portrait_flaubert", "char_shelley", "char_emma") to -14f,
)

/**
 * "Bovary was made by language lovers, for language lovers": two rows of the
 * great writers who loved their language drift by, and Google Play asks for a
 * rating, once.
 */
@Composable
internal fun MadeByPage(next: () -> Unit) {
    val activity = LocalContext.current.findActivity()
    LaunchedEffect(Unit) {
        delay(1400)
        Analytics.track("rating_prompt", mapOf("from" to "onboarding"))
        activity?.let { ReviewPrompt.askInOnboarding(it) }
    }
    val seconds = rememberSeconds()
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(top = OnboardingLayout.top, bottom = OnboardingLayout.gap),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.rise(0.05).fadedSides(0.12f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                writers.forEach { (row, speed) ->
                    DriftingRow(row.size, 76.dp, 14.dp, 86.dp, speed, seconds) { item ->
                        Thumb(row[item], 76.dp, Modifier.softShadow(5.dp, CircleShape).clip(CircleShape)
                            .background(Palette.blueTint).border(3.dp, Color.White, CircleShape))
                    }
                }
            }
            Column(Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StoryText(tr("Bovary was made by language lovers, for language lovers."),
                    tr("If you like it too, a few stars help other curious minds find us."), size = 29)
                Box(Modifier.clearAndSetSemantics {}) { Stars(24.dp, 4.dp, 0.5) }
            }
        }
        OnboardingFooter("Continue", onClick = next)
    }
}
