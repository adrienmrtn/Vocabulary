package com.vikstudios.bovary.ui.lessons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ConfettiOnce
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.feed.FeedSpacer
import com.vikstudios.bovary.ui.feed.FitColumn
import com.vikstudios.bovary.ui.feed.shareText
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked
import kotlin.math.min

/** The lesson the member has just read to its end and left by its last button: the feed then moves on by itself. */
object LessonEnd {
    var finished: String? = null
}

/**
 * The end of a lesson: confetti, Emma cheering, the word and its meaning once
 * more, and the way to keep it or share it before going back to the feed.
 */
@Composable
internal fun LessonBravo(lesson: Lesson, done: () -> Unit) {
    val context = LocalContext.current
    // The word of the dictionary the lesson tells, when there is one: its
    // favorite is then the word's own, the one listed in Favorites.
    val lemma = lesson.id.takeIf { lesson.isWord && Catalog.word(it) != null }
    val favorite = if (lemma != null) UserStore.isFavorite(lemma) else LessonProgress.isLiked(lesson.id)
    val thumbsUp = LessonProgress.isThumbsUp(lesson.id)
    val still = reducedMotion
    val shown = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 158f)) }

    Box(Modifier.fillMaxSize().semantics { paneTitle = tr("Lesson complete") }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(bottom = 10.dp)
            .graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) }) {
            FitColumn(Modifier.weight(1f)) {
                FeedSpacer(12.dp)
                FitImage("mascot_cheer", Modifier.height(170.dp).graphicsLayer {
                    val scale = 0.6f + 0.4f * shown.value
                    scaleX = scale
                    scaleY = scale
                })
                Text(tr("Bravo!"), style = hand(54), color = Palette.brandBlue, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp).semantics { heading() })
                Text(trCapitals("Lesson complete"), style = sans(13, FontWeight.Bold).tracked(1), color = Palette.muted,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                Column(Modifier.padding(top = 18.dp).fillMaxWidth().background(Palette.blueTint, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(lesson.title, style = slab(26).copy(lineHeight = 32.sp), color = Palette.ink, textAlign = TextAlign.Center)
                    Text(lesson.definition ?: lesson.hand, style = sans(16).copy(lineHeight = 22.sp), color = Palette.muted,
                        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                FeedSpacer(12.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KeepButton("Add to favorites", if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        favorite, Palette.accentPink, Modifier.weight(1f)) {
                        if (lemma != null) UserStore.toggleFavorite(lemma) else LessonProgress.setLiked(lesson.id, !favorite)
                        Analytics.track("lesson_favorite", mapOf("id" to lesson.id, "kind" to lesson.kind, "on" to !favorite,
                            "source" to "bravo"))
                    }
                    KeepButton("I like it", if (thumbsUp) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        thumbsUp, Palette.brandBlue, Modifier.weight(1f)) {
                        LessonProgress.setThumbsUp(lesson.id, !thumbsUp)
                        Analytics.track("lesson_thumbs_up", mapOf("id" to lesson.id, "kind" to lesson.kind, "on" to !thumbsUp))
                    }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape).background(Palette.blueTint)
                    .semantics { role = Role.Button }
                    .pressable {
                        Haptics.tap()
                        Analytics.track("lesson_shared", mapOf("id" to lesson.id, "kind" to lesson.kind, "source" to "bravo"))
                        Rewards.noteShare()
                        context.shareText(lesson.shareText)
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    Icon(Icons.Outlined.Share, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                    Text(tr(if (lesson.isWord) "Share this word" else "Share this lesson"), style = sans(17, FontWeight.SemiBold),
                        color = Palette.brandBlue, textAlign = TextAlign.Center)
                }
                PrimaryButton("Continue") {
                    LessonEnd.finished = lesson.id
                    done()
                }
            }
        }
        ConfettiOnce()
    }
}

/** A round action with its icon and its name, filled once chosen. */
@Composable
private fun KeepButton(title: String, icon: ImageVector, on: Boolean, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    val bounce by animateFloatAsState(if (on) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "bounce")
    Row(modifier.heightIn(min = 50.dp).clip(CircleShape).background(if (on) tint else Color.White)
        .border(2.dp, if (on) tint else Palette.line, CircleShape)
        .semantics { selected = on; role = Role.Button }
        .pressable { if (on) Haptics.tap() else Haptics.success(); onClick() }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        Icon(icon, null, tint = if (on) Color.White else tint,
            modifier = Modifier.size(20.dp).graphicsLayer { scaleX = bounce; scaleY = bounce })
        FitText(tr(title), sans(15, FontWeight.SemiBold), if (on) Color.White else Palette.ink,
            Modifier.weight(1f, fill = false), minScale = 0.7f, maxLines = 2)
    }
}
