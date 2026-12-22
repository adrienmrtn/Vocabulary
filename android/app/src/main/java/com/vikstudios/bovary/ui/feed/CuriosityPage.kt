package com.vikstudios.bovary.ui.feed

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.CuriosityProgress
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet

/** The picture of the lesson that answers, else of the word's own lesson. */
internal val Curiosity.cover: String
    get() = (story ?: LessonCatalog.word(word))?.cover?.takeIf { it.isNotEmpty() } ?: "obj_idea"

/** A question of the feed, on the same card as the lessons, with the way to its answer. (`CuriosityPage` on iOS.) */
@Composable
internal fun CuriosityPage(item: Curiosity, theme: AppTheme, hint: Boolean, open: () -> Unit) {
    val read = item.id in CuriosityProgress.read
    val liked = item.id in CuriosityProgress.liked
    val word = item.related
    FeedCard(
        theme = theme,
        badge = FeedBadge(tr("Did you know?"), "obj_idea", Palette.sunYellow),
        title = item.question,
        titleLines = 5,
        cta = tr(if (read) "Read the answer again" else "Discover the answer"),
        ctaIcon = if (read) Icons.Filled.Check else Icons.Filled.PlayArrow,
        cover = item.cover,
        hint = hint,
        liked = liked,
        like = {
            Haptics.tap()
            CuriosityProgress.toggleLiked(item.id)
            Analytics.track("curiosity_liked", mapOf("id" to item.id, "liked" to !liked))
        },
        saved = word != null && UserStore.isSaved(word.text),
        save = word?.let { { Nav.present(Sheet.SaveToCollection(it.text)) } },
        shareText = "${item.question}\n\n${item.answer.firstOrNull()?.text.orEmpty().replace("*", "")}\n\n$invitation",
        onShare = {
            Analytics.track("curiosity_shared", mapOf("id" to item.id))
            Rewards.noteShare()
        },
        open = {
            Analytics.track("curiosity_revealed", mapOf("id" to item.id, "lesson" to (item.story != null)))
            open()
        },
    )
}
