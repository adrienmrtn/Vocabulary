package com.vikstudios.bovary.ui.lessons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FeedArt
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.feed.FeedBadge
import com.vikstudios.bovary.ui.feed.FeedCard
import com.vikstudios.bovary.ui.feed.FeedMeaning
import com.vikstudios.bovary.ui.feed.feedTopRoom
import com.vikstudios.bovary.ui.feed.shareText
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans

/** The lessons read in the direction of the language they teach. */
@Composable
internal fun LessonDirection(content: @Composable () -> Unit) {
    val direction = if (Translations.language.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

/**
 * A lesson in the feed, on the card every page wears (`LessonPage` on iOS). A
 * word shows its short meaning at once; the story is kept for the lesson
 * itself. `lemma` is the word of the dictionary this lesson tells: its heart
 * is then the word's own favorite, and it can be put in a collection. `hint`
 * says that more pages wait below.
 */
@Composable
fun LessonPage(lesson: Lesson, theme: AppTheme, lemma: String? = null, hint: Boolean = false, open: () -> Unit) {
    LaunchedEffect(lesson.id) { LessonPictures.prepare(lesson) }
    val liked = if (lemma != null) UserStore.isFavorite(lemma) else LessonProgress.isLiked(lesson.id)
    val label = tr(lesson.kindLabel)
    FeedCard(
        theme = theme,
        badge = when {
            // Only one word a day is the word of the day: the one the widget shows.
            lesson.isWord && Catalog.isWordOfTheDay(lesson.id) -> FeedBadge(tr("Word of the day"), "obj_idea", Palette.sunYellow)
            lesson.kind == Lesson.SPEECH -> FeedBadge(label, lesson.kindArt, Palette.cloud)
            lesson.kind == Lesson.QUOTE -> FeedBadge(label, lesson.kindArt, Palette.mint)
            else -> FeedBadge(label, lesson.kindArt)
        },
        // A word needs no line above it: the badge says what it is.
        kicker = if (lesson.isWord) null else lesson.hand,
        // A quotation stands between the language's quotation marks.
        title = if (lesson.kind == Lesson.QUOTE) Quotes.ensure(lesson.title) else lesson.title,
        titleSize = if (lesson.isWord) 38 else 30,
        titleLines = if (lesson.isWord) 1 else 2,
        cta = tr("Start"),
        cover = lesson.coverArt,
        lesson = lesson,
        hint = hint,
        liked = liked,
        like = {
            if (liked) Haptics.tap() else Haptics.success()
            if (lemma != null) UserStore.toggleFavorite(lemma) else LessonProgress.setLiked(lesson.id, !liked)
            Analytics.track("lesson_liked", mapOf("id" to lesson.id, "liked" to !liked))
        },
        saved = lemma != null && UserStore.isSaved(lemma),
        save = lemma?.let { { Nav.present(Sheet.SaveToCollection(it)) } },
        shareText = lesson.shareText,
        onShare = {
            Analytics.track("lesson_shared", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to "feed"))
            Rewards.noteShare()
        },
        open = { source ->
            Analytics.track("lesson_opened", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to source))
            open()
        },
    ) {
        val pronunciation = lesson.pronunciation
        if (!pronunciation.isNullOrEmpty()) {
            Text("\u2066$pronunciation\u2069", style = sans(16, FontWeight.Medium), color = theme.text.copy(alpha = 0.65f))
        }
        val definition = lesson.definition
        if (definition != null) {
            // The meaning first, in a word or two: the story waits in the lesson.
            FeedMeaning(definition, theme)
        } else {
            Text(LessonText.styled(lesson.hook, strong = theme.text), style = sans(16).copy(lineHeight = 24.sp), color = theme.text)
        }
    }
}

/** The name of the picture of a lesson's cover: for a word without one, the drawing of its topic. Empty when the cover is set in type. */
val Lesson.coverArt: String
    get() = if (cover.isEmpty() && isWord) Catalog.word(id)?.let(FeedArt::art) ?: "obj_openbook" else cover

/** This cover calls for white icons over it: any but an object of the kit, which stands on a pale ground. */
internal fun standsOnDark(cover: String): Boolean = !LessonPictures.isKitArt(cover) || cover.startsWith("iso_")

/**
 * The cover of a page of the feed. A photograph or a painting covers the
 * frame, and so does the landscape of a topic; a drawing of Bovary's kit (a
 * scene, an object, Emma) is shown whole on the mist of the blue; a lesson with no picture gets a cover
 * set in type. `side` is the room the round buttons take on the trailing side.
 */
@Composable
internal fun LessonCover(name: String, lesson: Lesson?, side: Dp, modifier: Modifier = Modifier) {
    when {
        name.isEmpty() -> if (lesson != null) TypeCover(lesson, side, modifier)
        name.startsWith("iso_") -> LessonPicture(name, modifier, ground = Color.Black)
        LessonPictures.isKitArt(name) ->
            Box(modifier.background(Brush.verticalGradient(listOf(Palette.blueTint, Palette.mint)))) {
                // Under the feed's bar, above the curve and beside the buttons, so nothing covers it.
                FitImage(name, Modifier.fillMaxSize().padding(start = if (side > 84.dp) 24.dp else 80.dp,
                    end = maxOf(side, 80.dp), top = feedTopRoom() + 8.dp, bottom = 48.dp))
            }
        else -> LessonPicture(name, modifier, ground = Color.Black)
    }
}

/**
 * The cover of a lesson that has no picture, a quotation most often: the
 * words set large in white on the brand's blue, under a great quotation
 * mark, and who said them.
 */
@Composable
private fun TypeCover(lesson: Lesson, side: Dp, modifier: Modifier) {
    BoxWithConstraints(modifier.clipToBounds().background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.blueDark)))) {
        Text("\u201C", style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
            fontSize = with(LocalDensity.current) { 220.dp.toSp() }), color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.offset(x = 14.dp, y = (-40).dp))
        // As many lines as the picture has room for, clear of the feed's bar and of the buttons on its side.
        val lines = ((maxHeight - feedTopRoom() - 80.dp) / (36.dp * LocalDensity.current.fontScale)).toInt().coerceIn(2, 5)
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = side, bottom = 48.dp),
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
