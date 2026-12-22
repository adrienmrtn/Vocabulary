package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Curiosity
import com.vikstudios.bovary.data.CuriosityProgress
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.GlossaryNotes
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.kit.TagPill
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

/**
 * The answer to a question, one chapter after the other, then what to
 * remember and the word it is about. (`CuriosityAnswerView` on iOS.)
 */
@Composable
fun CuriosityAnswerView(curiosity: Curiosity, onClose: () -> Unit) {
    val chapters = curiosity.answer
    var shown by rememberSaveable(curiosity.id) { mutableIntStateOf(1) }
    val latest by rememberUpdatedState(shown)
    val scroll = rememberScrollState()
    val tops = remember { HashMap<Int, Float>() }

    DisposableEffect(curiosity.id) {
        val opened = System.currentTimeMillis()
        if (chapters.size <= 1) CuriosityProgress.markRead(curiosity.id)
        onDispose {
            Analytics.track("curiosity_closed", mapOf("id" to curiosity.id, "chapters" to latest,
                "seconds" to ((System.currentTimeMillis() - opened) / 1000).toInt()))
        }
    }
    // A new chapter comes to the top of the page.
    LaunchedEffect(shown) {
        if (shown <= 1) return@LaunchedEffect
        delay(150)
        tops[shown - 1]?.let { scroll.animateScrollTo(it.toInt(), tween(500)) }
    }

    GlossaryNotes { Column(Modifier.fillMaxSize().background(Palette.cream)) {
        StoryHeader(chapters.size, shown, onClose)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp)) {
            Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TagPill(tr("Did you know?"), fill = Palette.blueTint)
                Text(curiosity.question, style = slab(32).copy(lineHeight = 39.sp), color = Palette.ink,
                    modifier = Modifier.semantics { heading() })
            }
            chapters.take(shown).forEachIndexed { index, chapter ->
                ChapterCard(index + 1, chapter, Modifier.padding(bottom = 12.dp)
                    .onGloballyPositioned { tops[index] = it.positionInParent().y })
            }
            if (shown >= chapters.size) {
                After(curiosity, Modifier.padding(top = 6.dp).rise(), onClose)
            } else {
                PrimaryButton("Continue", Modifier.padding(top = 10.dp), haptic = false) {
                    Haptics.page()
                    shown += 1
                    if (shown >= chapters.size) {
                        CuriosityProgress.markRead(curiosity.id)
                        Analytics.track("curiosity_finished", mapOf("id" to curiosity.id))
                    }
                }
            }
        }
    } }
}

/** What to remember, the word the question is about, and the way out. */
@Composable
private fun After(curiosity: Curiosity, modifier: Modifier, onClose: () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (curiosity.takeaway.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().background(Palette.blueTint, RoundedCornerShape(20.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardHeading(Icons.Filled.Lightbulb, "To remember")
                Text(LessonText.styled(curiosity.takeaway), style = slab(21).copy(lineHeight = 27.sp), color = Palette.ink)
            }
        }
        curiosity.related?.let { word ->
            Row(Modifier.fillMaxWidth().card().semantics { role = Role.Button }
                .pressable {
                    Haptics.tap()
                    Nav.present(Sheet.WordDetail(word))
                    Analytics.track("word_detail_opened", mapOf("lemma" to word.text, "source" to "curiosity"))
                }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("The word"), style = sans(12, FontWeight.Bold), color = Palette.muted)
                    Text(word.text, style = slab(22), color = Palette.ink)
                    Text(word.meaning, style = sans(15).copy(lineHeight = 20.sp), color = Palette.ink.copy(alpha = 0.75f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
            }
        }
        PrimaryButton("Done") { onClose() }
    }
}
