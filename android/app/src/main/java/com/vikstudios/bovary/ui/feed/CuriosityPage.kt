package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.CuriosityProgress
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlin.math.min
import kotlinx.coroutines.flow.first

/**
 * A question in the home feed: big, alone on its page, with the way to its
 * answer, and the share, favorite and save buttons of a word. (`CuriosityPage` on iOS.)
 */
@Composable
internal fun CuriosityPage(item: Curiosity, theme: AppTheme, open: () -> Unit) {
    val context = LocalContext.current
    val ink = theme.text
    val plain = Settings.theme.value == 0
    val read = item.id in CuriosityProgress.read
    val liked = item.id in CuriosityProgress.liked
    FitColumn(Modifier.fillMaxSize().padding(horizontal = 26.dp)) {
        FeedSpacer(feedTopRoom())
        FitImage("obj_idea", Modifier.padding(bottom = 22.dp).height(76.dp))
        FitText(item.question, serif(36), ink, Modifier.fillMaxWidth().semantics { heading() }, minScale = 0.6f, maxLines = 5)
        Text(tr("Did you know?"), style = serif(17, bold = false).readingItalic(), color = ink.copy(alpha = 0.7f), maxLines = 1,
            modifier = Modifier.padding(top = 18.dp).softShadow(if (plain) 4.dp else 0.dp, CircleShape, 0.08f)
                .background(if (plain) Color.White else ink.copy(alpha = 0.1f), CircleShape)
                .border(1.dp, if (plain) Palette.line else Color.Transparent, CircleShape)
                .padding(horizontal = 18.dp, vertical = 7.dp))
        FeedPill(if (read) "Read the answer again" else "Discover the answer", theme, Modifier.padding(top = 30.dp),
            trailing = if (read) Icons.Filled.Check else Icons.Filled.KeyboardArrowDown) {
            Analytics.track("curiosity_revealed", mapOf("id" to item.id, "lesson" to (item.story != null)))
            open()
        }
        Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            RoundAction(Icons.Outlined.Share, "Share", ink, plain) {
                Analytics.track("curiosity_shared", mapOf("id" to item.id))
                Rewards.noteShare()
                val first = item.answer.firstOrNull()?.text.orEmpty().replace("*", "")
                context.shareText("${item.question}\n\n$first\n\n$invitation")
            }
            RoundAction(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite", ink, plain, on = liked,
                tint = if (liked) Palette.accentPink else null) {
                CuriosityProgress.toggleLiked(item.id)
                Analytics.track("curiosity_liked", mapOf("id" to item.id, "liked" to !liked))
            }
            item.related?.let { word ->
                val saved = UserStore.isSaved(word.text)
                RoundAction(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, "Add to a collection", ink, plain,
                    on = saved) { Nav.present(Sheet.SaveToCollection(word.text)) }
            }
        }
        FeedSpacer(20.dp)
        MoreBelow(ink)
        Spacer(Modifier.height(feedBottomRoom()))
    }
}

/** The main button of a page of the feed, in the colours of its theme. */
@Composable
internal fun FeedPill(title: String, theme: AppTheme, modifier: Modifier = Modifier, leading: ImageVector? = null,
                      trailing: ImageVector? = null, onClick: () -> Unit) {
    val plain = Settings.theme.value == 0
    val ink = if (plain) Color.White else theme.ground
    Row(modifier.heightIn(min = 56.dp).softShadow(8.dp, CircleShape, 0.25f).clip(CircleShape)
        .background(if (plain) Palette.brandBlue else theme.text).semantics { role = Role.Button }
        .pressable { Haptics.tap(); onClick() }.padding(horizontal = 30.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (leading != null) Icon(leading, null, tint = ink, modifier = Modifier.size(20.dp))
        Text(tr(title), style = sans(18, FontWeight.SemiBold), color = ink, maxLines = 2, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false))
        if (trailing != null) Icon(trailing, null, tint = ink, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, ink: Color, plain: Boolean, on: Boolean = false, tint: Color? = null,
                        onClick: () -> Unit) {
    val spoken = tr(label)
    val bounce by animateFloatAsState(if (on) 1.12f else 1f, spring(dampingRatio = 0.35f), label = "bounce")
    Box(Modifier.size(56.dp).softShadow(if (plain) 4.dp else 0.dp, CircleShape, 0.08f).clip(CircleShape)
        .background(if (plain) Color.White else ink.copy(alpha = 0.1f))
        .border(1.dp, if (plain) Palette.line else Color.Transparent, CircleShape)
        .semantics { contentDescription = spoken; selected = on; role = Role.Button }
        .pressable { Haptics.tap(); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint ?: if (plain) Palette.brandBlue else ink,
            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = bounce; scaleY = bounce })
    }
}
