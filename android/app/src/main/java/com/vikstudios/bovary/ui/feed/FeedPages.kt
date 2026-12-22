package com.vikstudios.bovary.ui.feed

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sailing
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.FeedQuiz
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** The world an expression was born in, as a symbol. */
val Idiom.icon: ImageVector
    get() = when (theme) {
        "sea" -> Icons.Filled.Sailing
        "war" -> Icons.Filled.Shield
        "farm" -> Icons.Filled.Eco
        "kitchen" -> Icons.Filled.Restaurant
        "stage" -> Icons.Filled.TheaterComedy
        "church" -> Icons.Filled.Notifications
        "trade" -> Icons.Filled.Payments
        else -> Icons.Filled.WorkspacePremium
    }

/** The world an expression was born in, as a colour. */
val Idiom.color: Color
    get() = when (theme) {
        "sea" -> Accents.sky
        "war" -> Accents.coral
        "farm" -> Accents.lagoon
        "kitchen" -> Accents.amber
        "stage" -> Accents.plum
        "church" -> Accents.amber
        "trade" -> Accents.lagoon
        else -> Palette.brandBlue
    }

/** Small capitals over a page of the feed: "NEW WORD", "EXPRESSION". */
private fun capitals(key: String) = tr(key).uppercase(Translations.language.locale)

/**
 * The feed's question page, dressed like a word page. Either a word seen a
 * moment ago to find from its meaning, or a new word whose meaning is to be
 * guessed. Then the answer in full. Nothing else. (`FeedQuizPage` on iOS.)
 */
@Composable
fun FeedQuizPage(quiz: FeedQuiz, theme: AppTheme) {
    var picked by rememberSaveable(quiz.slot, quiz.word.text) { mutableStateOf<String?>(null) }
    val guessing = quiz.kind == FeedQuiz.Kind.GUESS
    val right = picked == quiz.answer
    val ink = theme.text

    fun choose(option: String) {
        if (picked != null) return
        picked = option
        val correct = option == quiz.answer
        if (correct) Haptics.success() else Haptics.error()
        ReviewStore.record(quiz.word.text, correct)
        // A guessed word is a word met: it joins the history.
        if (guessing) UserStore.markSeen(quiz.word.text)
        Analytics.track("feed_quiz_answered", mapOf("lemma" to quiz.word.text, "correct" to correct,
            "slot" to quiz.slot, "kind" to quiz.kind.id))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FeedSpacer(feedTopRoom())
        Text(capitals(if (guessing) "New word" else "Quick question"),
            style = sans(12, FontWeight.Bold).copy(letterSpacing = 2.sp), color = ink.copy(alpha = 0.6f))
        Text(tr(if (guessing) "Guess what it means:" else "You saw it a moment ago. Which word means:"),
            style = sans(16, FontWeight.SemiBold), color = ink.copy(alpha = 0.7f), textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp))
        if (guessing) {
            val listen = tr("Listen to %@", quiz.word.text)
            Row(
                Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = listen }
                    .pressable { Haptics.tap(); Speaker.say(quiz.word.text) }.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FitText(quiz.word.text, serif(50), ink, Modifier.weight(1f, fill = false))
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = ink.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
            }
        } else {
            Text("“${quiz.word.meaning}”", style = serif(28).copy(lineHeight = 34.sp), color = ink,
                textAlign = TextAlign.Center, maxLines = 5, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp))
        }

        Column(Modifier.padding(top = if (guessing) 24.dp else 30.dp),
            verticalArrangement = Arrangement.spacedBy(if (guessing) 9.dp else 10.dp)) {
            quiz.options.forEach { option ->
                AnswerRow(
                    option, revealed = picked != null, isAnswer = option == quiz.answer, isPicked = option == picked,
                    ink = ink, idleFill = ink.copy(alpha = 0.06f), idleStroke = ink.copy(alpha = 0.25f),
                    style = if (guessing) sans(16, FontWeight.Medium) else serif(21),
                    radius = if (guessing) 18.dp else 28.dp, minHeight = if (guessing) 54.dp else 56.dp,
                    horizontal = if (guessing) 18.dp else 22.dp, vertical = if (guessing) 12.dp else 0.dp,
                    maxLines = if (guessing) 3 else 1, modifier = Modifier.testTag("feed_answer"),
                ) { choose(option) }
            }
        }

        // The answer, once chosen.
        Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(if (guessing) 100.dp else 90.dp),
            contentAlignment = Alignment.TopCenter) {
            androidx.compose.animation.AnimatedVisibility(picked != null, enter = slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(300))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(if (right) "Exactly!" else "Almost. Now you know it."), style = sans(15, FontWeight.SemiBold),
                        color = ink.copy(alpha = 0.7f))
                    if (guessing) {
                        Text(quiz.word.example, style = serif(18, bold = false).copy(fontStyle = FontStyle.Italic),
                            color = ink, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    } else {
                        val listen = tr("Listen to %@", quiz.word.text)
                        Row(
                            Modifier.clip(RoundedCornerShape(12.dp)).semantics { contentDescription = listen }
                                .pressable { Haptics.tap(); Speaker.say(quiz.word.text) }.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(quiz.word.text, style = serif(30), color = ink, maxLines = 1)
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = ink.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        FeedSpacer(20.dp)
        MoreBelow(ink)
        Spacer(Modifier.height(feedBottomRoom()))
    }
}

/**
 * An expression in the home feed: the question it raises, a guess at what it
 * means, then the way into its story. (`ExpressionPage` on iOS.)
 */
@Composable
fun ExpressionPage(item: Idiom, theme: AppTheme, open: () -> Unit) {
    val choices = remember(item.id) { ExpressionCatalog.choices(item) }
    var picked by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val ink = theme.text
    val read = item.id in ExpressionProgress.read

    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FeedSpacer(feedTopRoom())
        Row(Modifier.graphicsLayer { alpha = 0.6f }, verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(item.icon, null, tint = ink, modifier = Modifier.size(15.dp))
            Text(capitals("Expression"), style = sans(12, FontWeight.Bold).copy(letterSpacing = 2.sp), color = ink)
            if (item.era.isNotEmpty()) {
                Text("·", style = sans(12, FontWeight.Bold), color = ink)
                Text(item.era.uppercase(Translations.language.locale), style = sans(12, FontWeight.Bold).copy(letterSpacing = 1.sp),
                    color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        FitText(item.expression, serif(38), ink, Modifier.padding(top = 14.dp).fillMaxWidth(), minScale = 0.6f, maxLines = 3)
        if (item.hook.isNotEmpty()) {
            Text(item.hook, style = serif(19, bold = false).copy(fontStyle = FontStyle.Italic), color = ink.copy(alpha = 0.75f),
                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp))
        }

        Text(tr("What do you think it means?"), style = sans(15, FontWeight.SemiBold), color = ink.copy(alpha = 0.7f),
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            choices.first.forEachIndexed { index, option ->
                AnswerRow(
                    option, revealed = picked != null, isAnswer = index == choices.second, isPicked = index == picked,
                    ink = ink, idleFill = ink.copy(alpha = 0.06f), idleStroke = ink.copy(alpha = 0.22f),
                    style = sans(16, FontWeight.Medium), modifier = Modifier.testTag("expression_answer"),
                ) {
                    if (picked == null) {
                        val right = index == choices.second
                        if (right) Haptics.success() else Haptics.error()
                        picked = index
                        Analytics.track("expression_guessed", mapOf("id" to item.id, "right" to right))
                    }
                }
            }
        }

        // Once the guess is made, the story button calls softly.
        val calling = rememberInfiniteTransition(label = "story")
        val bob by calling.animateFloat(1f, 1.05f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "bob")
        Row(
            Modifier.padding(top = 20.dp).height(52.dp)
                .graphicsLayer { val scale = if (picked != null) bob else 1f; scaleX = scale; scaleY = scale }
                .clip(CircleShape).background(ink)
                .pressable { Haptics.tap(); open() }
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(if (read) Icons.Filled.Check else Icons.AutoMirrored.Filled.MenuBook, null, tint = theme.ground,
                modifier = Modifier.size(18.dp))
            Text(tr(if (read) "Already read" else "Read the story"), style = sans(17, FontWeight.SemiBold),
                color = theme.ground, maxLines = 1)
        }

        FeedSpacer(16.dp)
        MoreBelow(ink)
        Spacer(Modifier.height(feedBottomRoom()))
    }
}
