package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.AcquisitionSource
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.sans
import kotlinx.coroutines.delay

// Questions

/** Bovary peeks in on these questions. */
private val peeking = setOf("How old are you?", "How would you rate your vocabulary?")

/** The question on gender: two portraits side by side, the other answers under them. */
private const val GENDER_TITLE = "Which of these describes you best?"

/** The picture of each topic offered. */
private val topicImages = mapOf(
    "Emotions" to "iso_emotions", "Literature" to "iso_literature", "Nature" to "iso_nature",
    "Science" to "iso_science", "Travel" to "iso_travel", "Business" to "iso_business",
    "Society" to "iso_society",
)

/**
 * A question and its answers. An answer is always needed, and it is always
 * confirmed with the button. Some questions take a layout of their own:
 * coloured icons for where the member heard of Bovary, two portraits for the
 * gender, and picture tiles for the topics.
 */
@Composable
internal fun ChoicePage(
    title: String,
    subtitle: String?,
    options: List<String>,
    multiple: Boolean,
    selection: Set<Int>,
    onSelection: (Set<Int>) -> Unit,
    next: () -> Unit,
) {
    // Read through states: a tap handled by a card drawn before the last
    // change must still add to what is ticked now, not to what was ticked then.
    val ticked by rememberUpdatedState(selection)
    val select by rememberUpdatedState(onSelection)
    fun toggle(index: Int) {
        Haptics.select()
        val current = ticked
        select(if (!multiple) setOf(index) else if (index in current) current - index else current + index)
    }
    val isSource = title == AcquisitionSource.QUESTION
    val isTopics = options.all { topicImages[it] != null }
    OnboardingPage(cta = "Continue", next = next, title = tr(title), subtitle = subtitle?.let { tr(it) },
        accent = if (isTopics) tr("Let's fill your shelves") else null, peek = title in peeking,
        enabled = selection.isNotEmpty()) {
        when {
            isSource -> SourceGrid(options, selection) { toggle(it) }
            title == GENDER_TITLE -> GenderLayout(options, selection) { toggle(it) }
            isTopics -> TopicGrid(options, selection) { toggle(it) }
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEachIndexed { index, option ->
                    AnswerRow(option, index in selection, multiple, 0.14 + index * 0.05) { toggle(index) }
                }
            }
        }
    }
}

@Composable
private fun AnswerRow(option: String, on: Boolean, multiple: Boolean, delay: Double, onClick: () -> Unit) {
    // The rise sits outside the pill, which clips its ripple to its shape.
    Box(Modifier.rise(delay)) {
        ChoicePill(
            tr(option),
            Modifier.semantics { selected = on }.pressable(onClick = onClick),
            hint = OnboardingStep.hints[option]?.let { tr(it) },
            fill = if (on) Palette.blueTint else Palette.mist,
            stroke = if (on) Palette.brandBlue else Color.Transparent,
        ) { ChoiceMark(on, multiple) }
    }
}

/** Two portraits side by side for the first two answers, the others as rows under them. */
@Composable
private fun GenderLayout(options: List<String>, selection: Set<Int>, toggle: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.rise(0.14), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("char_sand", "char_flaubert").forEachIndexed { index, art ->
                GenderCard(options[index], art, index in selection, Modifier.weight(1f)) { toggle(index) }
            }
        }
        for (index in 2 until options.size) {
            AnswerRow(options[index], index in selection, multiple = false, 0.22 + index * 0.05) { toggle(index) }
        }
    }
}

@Composable
private fun GenderCard(option: String, art: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val scale by animateFloatAsState(if (on) 1.02f else 1f, spring(dampingRatio = 0.7f), label = "card")
    Column(modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
        .background(if (on) Palette.blueTint else Palette.mist)
        .border(2.5.dp, if (on) Palette.brandBlue else Color.Transparent, shape)
        .semantics(mergeDescendants = true) { selected = on }.pressable(onClick = onClick)) {
        // The portraits sit on white: they take the ground of the card.
        FitImage(art, Modifier.fillMaxWidth().height(150.dp).padding(start = 14.dp, end = 14.dp, top = 16.dp),
            ground = if (on) Palette.blueTint else Palette.mist)
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .background(if (on) Palette.brandBlue.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            FitText(tr(option), sans(17, FontWeight.Bold), Palette.ink, Modifier.weight(1f, fill = false), smallest = 0.7f)
            ChoiceMark(on)
        }
    }
}

/** The look of an answer on where the member heard of Bovary: a colour and a sign, never a brand's own logo. */
private class SourceLook(val fill: Brush, val icon: ImageVector? = null, val letter: String = "", val ink: Color = Color.White)

private fun sourceLook(option: String): SourceLook = when (option) {
    "Instagram" -> SourceLook(Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFD62976), Color(0xFF4F5BD5)),
        start = Offset(0f, Float.POSITIVE_INFINITY), end = Offset(Float.POSITIVE_INFINITY, 0f)), Icons.Filled.PhotoCamera)
    "Facebook" -> SourceLook(SolidColor(Color(0xFF1877F2)), letter = "f")
    "TikTok" -> SourceLook(SolidColor(Color(0xFF111111)), Icons.Filled.MusicNote)
    "YouTube" -> SourceLook(SolidColor(Color(0xFFFF0033)), Icons.Filled.PlayArrow)
    "App Store", "Google Play" ->
        SourceLook(Brush.verticalGradient(listOf(Color(0xFF1AC8FB), Color(0xFF1F6FEF))), Icons.Filled.Layers)
    "Google search" -> SourceLook(SolidColor(Color.White), letter = "G", ink = Color(0xFF4285F4))
    "A friend or family member" -> SourceLook(SolidColor(Color(0xFF2FB36B)), Icons.Filled.Group)
    "An article or a blog" -> SourceLook(SolidColor(Color(0xFFF29A2E)), Icons.Filled.Newspaper)
    else -> SourceLook(SolidColor(Palette.brandBlue), Icons.Filled.AutoAwesome)
}

/** Where the member heard of Bovary: three by three, each answer a coloured icon over its name. */
@Composable
private fun SourceGrid(options: List<String>, selection: Set<Int>, toggle: (Int) -> Unit) {
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.indices.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { index ->
                    SourceTile(options[index], index in selection, Modifier.weight(1f).rise(0.12 + index * 0.03)) {
                        toggle(index)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SourceTile(option: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = remember(option) { sourceLook(option) }
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.clip(shape).background(if (on) Palette.blueTint else Palette.mist)
        .border(2.dp, if (on) Palette.brandBlue else Color.Transparent, shape)
        .semantics(mergeDescendants = true) { selected = on }.pressable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val tile = RoundedCornerShape(14.dp)
            Box(Modifier.size(50.dp).softShadow(4.dp, tile, 0.08f).background(look.fill, tile).clearAndSetSemantics {},
                contentAlignment = Alignment.Center) {
                if (look.icon != null) {
                    Icon(look.icon, null, tint = look.ink, modifier = Modifier.size(26.dp))
                } else {
                    Text(look.letter, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = look.ink)
                }
            }
            Box(Modifier.heightIn(min = 38.dp), contentAlignment = Alignment.TopCenter) {
                // Two lines only where there is a space to break at.
                val name = tr(option)
                FitText(name, sans(13, FontWeight.SemiBold), if (on) Palette.deepTeal else Palette.ink, smallest = 0.6f,
                    maxLines = if (' ' in name) 2 else 1, textAlign = TextAlign.Center)
            }
        }
        Tick(on, 20.dp, Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}

/** The tick that pops in the corner of a tile once chosen. */
@Composable
private fun Tick(on: Boolean, side: Dp, modifier: Modifier) {
    val shown by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f), label = "tick")
    Box(modifier.size(side).graphicsLayer { scaleX = shown; scaleY = shown; alpha = shown.coerceIn(0f, 1f) }
        .clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape)
        .background(Palette.brandBlue), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(side * 0.55f))
    }
}

/** The topics: a picture and a name, two by two, with a tick in the corner once chosen. */
@Composable
private fun TopicGrid(options: List<String>, selection: Set<Int>, toggle: (Int) -> Unit) {
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        options.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { index ->
                    val on = index in selection
                    Box(Modifier.weight(1f).rise(0.14 + index * 0.04)) {
                        val shape = RoundedCornerShape(16.dp)
                        Row(
                            Modifier.fillMaxWidth().height(72.dp).clip(shape)
                                .background(if (on) Palette.blueTint else Palette.mist)
                                .border(2.dp, if (on) Palette.brandBlue else Color.Transparent, shape)
                                .semantics { selected = on }.pressable { toggle(index) }
                                .padding(start = 8.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // The drawings sit on white: on the tint of a chosen tile they take its colour.
                            Image(painterResource(Images.res(topicImages[options[index]] ?: "iso_emotions")), null,
                                contentScale = ContentScale.Fit, modifier = Modifier.size(54.dp),
                                colorFilter = ColorFilter.tint(if (on) Palette.blueTint else Palette.mist, BlendMode.Multiply))
                            FitText(tr(options[index]), sans(15, FontWeight.Bold), Palette.ink, smallest = 0.8f, maxLines = 2)
                        }
                        Tick(on, 22.dp, Modifier.align(Alignment.TopEnd).offset(7.dp, (-7).dp))
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
