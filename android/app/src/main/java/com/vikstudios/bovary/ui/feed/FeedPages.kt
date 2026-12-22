package com.vikstudios.bovary.ui.feed

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.FeedItem
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FeedArt
import com.vikstudios.bovary.ui.lessons.coverArt
import com.vikstudios.bovary.ui.sans

/** The kit drawing of the world an expression was born in (`IdiomTheme.art` on iOS). */
val Idiom.art: String
    get() = when (theme) {
        "court" -> "obj_lorgnette"
        "war" -> "obj_trophy"
        "sea" -> "obj_letter"
        "farm" -> "obj_rose"
        "kitchen" -> "obj_flame"
        "trade" -> "obj_idea"
        "stage" -> "obj_bubble"
        "church" -> "obj_book"
        else -> "obj_quill"
    }

/** The picture of a page of the feed, by its name; empty when it is set in type. */
internal val FeedItem.cover: String
    get() = when (val page = base) {
        is FeedItem.OfLesson -> page.lesson.coverArt
        is FeedItem.OfWord -> FeedArt.art(page.word)
        is FeedItem.OfIdiom -> page.idiom.art
        is FeedItem.OfCuriosity -> page.curiosity.cover
        is FeedItem.Again -> ""
    }

/**
 * An expression in the feed, on the same card as the lessons. The guess at
 * its meaning waits at the top of its story. (`ExpressionPage` on iOS.)
 */
@Composable
internal fun ExpressionPage(item: Idiom, theme: AppTheme, hint: Boolean, open: () -> Unit) {
    val read = item.id in ExpressionProgress.read
    val key = FeedItem.IDIOM_PREFIX + item.id
    val liked = LessonProgress.isLiked(key)
    FeedCard(
        theme = theme,
        badge = FeedBadge(tr("Expression"), "obj_bubble", Palette.cloud),
        kicker = item.era,
        // An expression is said, so it stands between the language's quotation marks.
        title = Quotes.ensure(item.expression),
        cta = tr(if (read) "Already read" else "Read the story"),
        ctaIcon = if (read) Icons.Filled.Check else Icons.AutoMirrored.Filled.MenuBook,
        cover = item.art,
        hint = hint,
        liked = liked,
        like = {
            if (liked) Haptics.tap() else Haptics.success()
            LessonProgress.setLiked(key, !liked)
            Analytics.track("expression_liked", mapOf("id" to item.id, "liked" to !liked))
        },
        shareText = "${Quotes.wrap(item.expression)}\n${item.meaning}\n\n$invitation",
        onShare = {
            Analytics.track("expression_shared", mapOf("id" to item.id, "source" to "feed"))
            Rewards.noteShare()
        },
        open = { open() },
    ) {
        if (item.hook.isNotEmpty()) {
            Text(item.hook, style = sans(18).copy(lineHeight = 25.sp), color = theme.text.copy(alpha = 0.8f))
        }
    }
}
