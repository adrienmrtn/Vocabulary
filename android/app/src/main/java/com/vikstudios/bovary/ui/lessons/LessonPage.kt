package com.vikstudios.bovary.ui.lessons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.arcBottom
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.feed.ScrollHint
import com.vikstudios.bovary.ui.feed.feedBottomRoom
import com.vikstudios.bovary.ui.feed.feedTopRoom
import com.vikstudios.bovary.ui.feed.shareText
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min
import kotlinx.coroutines.flow.first

/** The lessons read in the direction of the language they teach. */
@Composable
internal fun LessonDirection(content: @Composable () -> Unit) {
    val direction = if (Translations.language.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

/**
 * A lesson in the feed, as `LessonPage` on iOS: its picture from edge to
 * edge, the word or the speech's title under it, and a button to begin. A
 * word shows its short meaning at once; the story is kept for the lesson
 * itself. `lemma` is the word of the dictionary this lesson tells: its heart
 * is then the word's own favorite. `hint` says that more pages wait below.
 */
@Composable
fun LessonPage(lesson: Lesson, lemma: String? = null, hint: Boolean = false, open: () -> Unit) {
    LaunchedEffect(lesson.id) { LessonPictures.prepare(lesson) }

    fun begin(source: String) {
        Haptics.tap()
        Analytics.track("lesson_opened", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to source))
        open()
    }

    LessonDirection {
        Layout(
            contents = listOf(
                { Cover(lesson, lemma) },
                {
                    Texts(lesson, Modifier.pressable(ripple = false) { begin("card") }.padding(horizontal = 24.dp)
                        .padding(top = 2.dp, bottom = 8.dp))
                },
                {
                    Column {
                        StartButton(Modifier.padding(horizontal = 24.dp)) { begin("button") }
                        ScrollHint(hint, Modifier.padding(top = 10.dp))
                        // The tab bar sits below.
                        Spacer(Modifier.height(feedBottomRoom()))
                    }
                },
            ),
            modifier = Modifier.fillMaxSize().background(Color.White),
        ) { (cover, texts, foot), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val wide = Constraints(minWidth = width, maxWidth = width)
            val footPlaced = foot.first().measure(wide)
            // The picture takes half the page, and gives way to a long text down to a third.
            val room = height - footPlaced.height
            val textsPlaced = texts.first().measure(wide.copy(maxHeight = (room - height / 3).coerceAtLeast(0)))
            val picture = minOf(height / 2, room - textsPlaced.height).coerceAtLeast(0)
            val coverPlaced = cover.first().measure(Constraints.fixed(width, picture))
            layout(width, height) {
                coverPlaced.place(0, 0)
                textsPlaced.place(0, picture)
                footPlaced.place(0, room)
            }
        }
    }
}

/** The picture under the status bar, ending on a curve, with like and share on its lower corner. */
@Composable
private fun Cover(lesson: Lesson, lemma: String?) {
    val density = LocalDensity.current
    val arc = remember(density) {
        GenericShape { size, _ -> with(density) { addPath(arcBottom(size, 30.dp.toPx(), 10.dp.toPx())) } }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        LessonCover(lesson, Modifier.fillMaxSize().clip(arc)
            // A veil under the status bar, so its white icons read on any picture.
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.4f), 1f to Color.Transparent,
                    endY = 96.dp.toPx()))
            }
            .clearAndSetSemantics { })
        val rail = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 26.dp)
        // On a short picture the two buttons stand side by side, clear of the buttons above.
        if (maxHeight < feedTopRoom() + 150.dp) {
            Row(rail, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Rail(lesson, lemma) }
        } else {
            Column(rail, verticalArrangement = Arrangement.spacedBy(14.dp)) { Rail(lesson, lemma) }
        }
    }
}

/** Like and share, as on a video feed. */
@Composable
private fun Rail(lesson: Lesson, lemma: String?) {
    val context = LocalContext.current
    val liked = if (lemma != null) UserStore.isFavorite(lemma) else LessonProgress.isLiked(lesson.id)
    val scale by animateFloatAsState(if (liked) 1.08f else 1f, spring(dampingRatio = 0.55f), label = "liked")
    RailButton(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Like",
        if (liked) Palette.accentPink else Palette.ink,
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.semantics { selected = liked }) {
        val now = !liked
        if (now) Haptics.success() else Haptics.tap()
        if (lemma != null) UserStore.toggleFavorite(lemma) else LessonProgress.setLiked(lesson.id, now)
        Analytics.track("lesson_liked", mapOf("id" to lesson.id, "liked" to now))
    }
    RailButton(Icons.Outlined.Share, "Share", Palette.ink) {
        Haptics.tap()
        context.shareText(lesson.shareText)
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val spoken = tr(label)
    Box(modifier.size(48.dp).softShadow(7.dp, CircleShape, 0.2f).clip(CircleShape).background(Color.White)
        .semantics { contentDescription = spoken; role = Role.Button }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Texts(lesson: Lesson, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KindBadge(lesson)
        Column {
            // A word needs no line above it: the badge says what it is.
            if (!lesson.isWord && lesson.hand.isNotEmpty()) {
                Text(lesson.hand, style = sans(15), color = Palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // A quotation stands between the language's quotation marks.
            FitText(if (lesson.kind == Lesson.QUOTE) Quotes.ensure(lesson.title) else lesson.title,
                slab(if (lesson.isWord) 38 else 30), Palette.ink, Modifier.fillMaxWidth().semantics { heading() },
                maxLines = if (lesson.isWord) 1 else 2, textAlign = TextAlign.Start)
            val pronunciation = lesson.pronunciation
            if (!pronunciation.isNullOrEmpty()) {
                Text("\u2066$pronunciation\u2069", style = sans(16, FontWeight.Medium), color = Palette.muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
        }
        val definition = lesson.definition
        if (definition != null) {
            // The meaning first, in a word or two: the story waits in the lesson.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Palette.blueTint, RoundedCornerShape(16.dp))) {
                Box(Modifier.padding(vertical = 10.dp).width(4.dp).fillMaxHeight().background(Palette.brandBlue, CircleShape))
                Text(definition, style = sans(19, FontWeight.Medium).copy(lineHeight = 26.sp), color = Palette.ink,
                    maxLines = 4, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp))
            }
            Text(tr("Tap Start to discover its story"), style = sans(14), color = Palette.muted, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
        } else {
            Text(LessonText.styled(lesson.hook, strong = Palette.ink), style = sans(16).copy(lineHeight = 24.sp),
                color = Palette.ink, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The badge over the title: the kind of lesson, with its kit drawing. Only one word a day is the word of the day. */
@Composable
private fun KindBadge(lesson: Lesson) {
    val ofTheDay = lesson.isWord && Catalog.isWordOfTheDay(lesson.id)
    val ground = when {
        ofTheDay -> Palette.sunYellow
        lesson.kind == Lesson.SPEECH -> Palette.cloud
        lesson.kind == Lesson.QUOTE -> Palette.mint
        else -> Palette.blueTint
    }
    Row(Modifier.heightIn(min = 28.dp).background(ground, CircleShape).padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FitImage(if (ofTheDay) "obj_idea" else lesson.kindArt, Modifier.size(20.dp))
        Text(trCapitals(if (ofTheDay) "Word of the day" else lesson.kindLabel),
            style = sans(12, FontWeight.Bold).tracked(0.8), color = Palette.ink, maxLines = 1)
    }
}

/** The pill of the app, with a play mark after its title. */
@Composable
private fun StartButton(modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 59.dp).background(Palette.blueDark, CircleShape).padding(bottom = 3.dp)
        .clip(CircleShape).background(Palette.brandBlue).semantics { role = Role.Button }.pressable(onClick = onClick)
        .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        Text(tr("Start"), style = sans(17, FontWeight.SemiBold), color = Color.White, maxLines = 1)
        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/**
 * The picture of a lesson in the feed and in the lists. A photograph or a
 * painting covers the frame; a drawing of Bovary's kit (a scene, an object,
 * Emma) is shown whole on the mist of the blue; a lesson with no picture gets
 * a cover set in type. `compact` is for a thumbnail in a list.
 */
@Composable
fun LessonCover(lesson: Lesson, modifier: Modifier = Modifier, compact: Boolean = false) {
    when {
        !lesson.hasPicture -> TypeCover(lesson, modifier, compact)
        LessonPictures.isKitArt(lesson.cover) ->
            Box(modifier.background(Brush.verticalGradient(listOf(Palette.blueTint, Palette.mint)))) {
                FitImage(lesson.cover, Modifier.fillMaxSize().padding(
                    if (compact) PaddingValues(8.dp) else PaddingValues(start = 36.dp, end = 36.dp, top = 54.dp, bottom = 30.dp)))
            }
        else -> LessonPicture(lesson.cover, modifier, ground = if (compact) Palette.mist else Color.Black)
    }
}

/**
 * The cover of a lesson that has no picture, a quotation most often: the
 * words set large in white on the brand's blue, under a great quotation
 * mark, and who said them.
 */
@Composable
private fun TypeCover(lesson: Lesson, modifier: Modifier, compact: Boolean) {
    BoxWithConstraints(modifier.clipToBounds().background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.blueDark)))) {
        Text("\u201C", style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
            fontSize = with(LocalDensity.current) { (if (compact) 70.dp else 220.dp).toSp() }),
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.offset(x = if (compact) 4.dp else 14.dp, y = if (compact) (-14).dp else (-40).dp)
                .clearAndSetSemantics { })
        if (compact) {
            FitImage(lesson.kindArt, Modifier.fillMaxSize().padding(14.dp))
        } else {
            // As many lines as the picture has room for, clear of the two buttons on its side.
            val lines = ((maxHeight - 150.dp) / (36.dp * LocalDensity.current.fontScale)).toInt().coerceIn(2, 5)
            Column(Modifier.align(Alignment.BottomStart).padding(start = 28.dp, end = 84.dp, bottom = 44.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FitText(if (lesson.kind == Lesson.QUOTE) lesson.quotation else lesson.title,
                    TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 30.sp).readingItalic(),
                    Color.White, minScale = 0.6f, maxLines = lines, textAlign = TextAlign.Start)
                if (lesson.hand.isNotEmpty()) {
                    Text("— ${lesson.hand}", style = sans(15, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.75f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
