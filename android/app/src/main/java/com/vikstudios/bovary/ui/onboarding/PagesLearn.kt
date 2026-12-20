package com.vikstudios.bovary.ui.onboarding

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.OnboardingFooter
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.lessons.LessonPicture
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.onboarding.kit.ArcBottom
import com.vikstudios.bovary.ui.onboarding.kit.Slate
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// What the member will learn: words, then great speeches (LearnWordsPage and
// LearnSpeechesPage on iOS).

/** A word lesson on the wall: the word, and the picture its lesson opens with. */
private data class WallLesson(val title: String, val cover: String)

/**
 * Nine word lessons of the language being learnt, those whose picture ships
 * with the app first. Read straight from the lessons file, so the page stands
 * on its own; no lesson at all leaves the wall empty.
 */
private fun wallLessons(context: Context): List<WallLesson> = runCatching {
    val code = Translations.language.code
    val text = context.assets.open("lessons_$code.json").bufferedReader().use { it.readText() }
    val words = Json.parseToJsonElement(text).jsonArray.mapNotNull { element ->
        val lesson = element.jsonObject
        if (lesson["kind"]?.jsonPrimitive?.content != "word") return@mapNotNull null
        val title = lesson["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val cover = lesson["cover"]?.jsonPrimitive?.content ?: return@mapNotNull null
        WallLesson(title, cover)
    }
    val (ready, rest) = words.partition {
        context.resources.getIdentifier(it.cover, "drawable", context.packageName) != 0
    }
    (ready + rest).take(9)
}.getOrDefault(emptyList())

/**
 * "You'll learn words": a tilted wall of the pictures the lessons open with,
 * each with its word, fading into the page.
 */
/**
 * The pictures of the wall of words are fetched when the onboarding opens,
 * so the wall is there on arrival.
 */
internal fun prepareWall(context: Context) {
    LessonPictures.prefetch(wallLessons(context).map { it.cover })
}

@Composable
internal fun LearnWordsPage(next: () -> Unit) {
    val context = LocalContext.current
    val lessons = remember { wallLessons(context) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Wall(lessons, Modifier.fillMaxWidth().height(400.dp).clearAndSetSemantics {})
            Text(tr("You'll learn words that widen your vocabulary"), style = slab(28).copy(lineHeight = 34.sp),
                color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = OnboardingLayout.side).padding(top = 10.dp).rise(0.1)
                    .semantics { heading() })
            Text(tr("Every word has its story, told in pictures."), style = sans(16), color = Slate,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = OnboardingLayout.side)
                    .padding(top = 10.dp, bottom = OnboardingLayout.gap).rise(0.15))
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

@Composable
private fun Wall(lessons: List<WallLesson>, modifier: Modifier) {
    val heights = listOf(170.dp, 150.dp, 190.dp)
    val shifts = listOf(0.dp, (-50).dp, 20.dp)
    BoxWithConstraints(modifier.clipToBounds()) {
        // Wider than the page and tilted, so the pictures run past both edges.
        Row(
            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).width(maxWidth + 80.dp)
                .offset(x = (-40).dp, y = (-40).dp).graphicsLayer { rotationZ = -8f },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (column in 0 until 3) {
                Column(Modifier.weight(1f).offset(y = shifts[column]), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (row in 0 until 3) {
                        val index = column * 3 + row
                        if (index < lessons.size) Tile(lessons[index], heights[(index + column) % 3])
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(130.dp)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White))))
    }
}

@Composable
private fun Tile(lesson: WallLesson, height: Dp) {
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).background(Palette.mist)) {
        LessonPicture(lesson.cover, Modifier.fillMaxSize(), ContentScale.Crop)
        Text(lesson.title, style = sans(13, FontWeight.SemiBold), color = Palette.ink, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape).background(Color.White)
                .padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** The italic serif kept for quotations. */
private fun quoteStyle(size: Int) = TextStyle(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
    fontSize = size.sp, lineHeight = (size * 1.3f).sp)

/**
 * "You'll learn speeches": Martin Luther King in front of a yellow sun on
 * the blue sky, then two sentences that stayed. The sky runs up behind the
 * progress bar, to the top of the screen: `bars` is the room the bars take.
 */
@Composable
internal fun LearnSpeechesPage(bars: Dp, next: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Sky(bars)
            Column(Modifier.fillMaxWidth().padding(horizontal = OnboardingLayout.side)
                .padding(top = 12.dp, bottom = OnboardingLayout.gap),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TagPill(tr("Washington, 28 August 1963"))
                Text(tr("You'll learn speeches that changed history"), style = slab(26).copy(lineHeight = 32.sp),
                    color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.rise(0.1).semantics { heading() })
                SpeechQuote(R.drawable.cut_lincoln, tr("Government of the people, by the people, for the people."),
                    "Abraham Lincoln · 1863", Modifier.rise(0.15))
                SpeechQuote(R.drawable.cut_truth, "Ain't I a woman?", "Sojourner Truth · 1851", Modifier.rise(0.2))
            }
        }
        OnboardingFooter("Continue", onClick = next)
    }
}

@Composable
private fun Sky(bars: Dp) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(bars + 330.dp).clip(ArcBottom()).background(Palette.skyBlue)
        .clearAndSetSemantics {}) {
        val width = maxWidth
        // A small cloud, the sun, and two pink clouds at the foot of the sky.
        Box(Modifier.offset(x = 25.dp, y = bars + 31.dp).size(70.dp, 26.dp).background(Palette.skyLight, CircleShape))
        Box(Modifier.offset(x = width / 2 - 105.dp, y = bars + 85.dp).size(210.dp).background(Palette.sunYellow, CircleShape))
        Box(Modifier.offset(x = (-51).dp, y = bars + 255.dp).size(150.dp).background(Palette.cloud, CircleShape))
        Box(Modifier.offset(x = width - 91.dp, y = bars + 271.dp).size(130.dp).background(Palette.cloud, CircleShape))
        Image(painterResource(R.drawable.cut_king), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = 8.dp).height(290.dp))
        val card = RoundedCornerShape(18.dp)
        Text("« I have a dream. »", style = quoteStyle(19), color = Palette.ink,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = bars + 30.dp, end = 18.dp)
                .graphicsLayer { rotationZ = 4f }
                .softShadow(9.dp, card, 0.25f).background(Color.White, card)
                .padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

@Composable
private fun SpeechQuote(portrait: Int, text: String, caption: String, modifier: Modifier) {
    Row(modifier.fillMaxWidth().background(Palette.mist, RoundedCornerShape(20.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(painterResource(portrait), contentDescription = null, contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.size(52.dp).clip(CircleShape).background(Palette.mint))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("« $text »", style = quoteStyle(17), color = Palette.ink)
            Text(caption, style = sans(13), color = Palette.muted)
        }
    }
}
