package com.vikstudios.bovary.ui.lessons

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonContext
import com.vikstudios.bovary.data.SpeechText
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.capitals
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.Divider
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.link
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import com.vikstudios.bovary.ui.tracked

/**
 * The setting of a speech or a quotation: when and where the words were said,
 * in what work or on what occasion and before whom, then the scene in two
 * sentences.
 */
@Composable
internal fun LessonContextCard(context: LessonContext, kind: String) {
    val speech = kind == Lesson.SPEECH
    val facts = listOfNotNull(
        context.date?.let { Triple(Icons.Filled.CalendarMonth, "Date", it) },
        context.place?.let { Triple(Icons.Filled.Place, "Place", it) },
        context.work?.let {
            if (speech) Triple(Icons.Filled.AccountBalance, "Occasion", it)
            else Triple(Icons.AutoMirrored.Filled.MenuBook, "Source", it)
        },
        context.audience?.let { Triple(Icons.Filled.Group, "Audience", it) },
    )
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().background(Color.White, shape).border(1.5.dp, Palette.line, shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(trCapitals("Context"), style = sans(12, FontWeight.Bold).tracked(0.8), color = Palette.brandBlue,
            modifier = Modifier.semantics { heading() })
        facts.forEach { (icon, label, value) ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).background(Palette.blueTint, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(tr(label), style = sans(12, FontWeight.SemiBold), color = Palette.muted)
                    Text(value, style = sans(16, FontWeight.SemiBold).copy(lineHeight = 21.sp), color = Palette.ink)
                }
            }
        }
        context.scene?.let {
            if (facts.isNotEmpty()) Divider()
            Text(remember(it) { Glossary.link(it) }, style = sans(16).copy(lineHeight = 24.sp), color = Palette.ink)
        }
    }
}

/** The last passage of a speech: the speech itself, original first, then its translation in the member's language. */
@Composable
internal fun SpeechReading(lesson: Lesson) {
    val speech = remember(lesson.id) { SpeechText.of(lesson) }
    val member = Translations.language.code
    // The lines the lesson quotes, in the member's language: what is left when the passage has no translation in it.
    val quoted = lesson.steps.filter { it.type == "quote" }.mapNotNull { it.quote?.replace("**", "") }.filter { it.isNotEmpty() }
    Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FitImage("obj_letter", Modifier.size(56.dp))
            Text(trCapitals("Read the speech"), style = sans(13, FontWeight.Bold).tracked(1.6), color = Palette.brandBlue,
                textAlign = TextAlign.Center)
            Text(lesson.title, style = slab(26).copy(lineHeight = 32.sp), color = Palette.ink, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() })
            // "Abraham Lincoln, 1863".
            if (lesson.hand.isNotEmpty()) {
                Text(lesson.hand, style = sans(15, FontWeight.SemiBold), color = Palette.muted, textAlign = TextAlign.Center)
            }
            lesson.context?.line?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = sans(14), color = Palette.muted, textAlign = TextAlign.Center)
            }
        }
        if (speech == null) {
            Text(tr("The full original text is not available for this speech yet."), style = sans(14), color = Palette.muted,
                textAlign = TextAlign.Center)
            KeyLines(quoted)
        } else {
            SpeechCard(tr(if (speech.full == true) "The original · %@" else "The original · %@ · excerpt", speech.languageName),
                speech.original(member), speech.isRightToLeft, original = true)
            val translation = speech.translation(member)
            if (translation != null) {
                SpeechCard(tr("Translation"), translation, Translations.language.isRightToLeft, original = false)
            } else if (!speech.isReadIn(member) && quoted.isNotEmpty()) {
                KeyLines(quoted)
            }
        }
    }
}

/** The lines the lesson quoted, in the member's language. */
@Composable
private fun KeyLines(lines: List<String>) =
    SpeechCard(tr("Its key lines"), lines.joinToString("\n\n"), Translations.language.isRightToLeft, original = false)

/**
 * A text on its card: the original on cream with a serif, the translation on
 * mist. An original keeps its own writing direction.
 */
@Composable
private fun SpeechCard(label: String, text: String, rightToLeft: Boolean, original: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().background(if (original) Color(0xFFFBF6EC) else Palette.mist, shape)
        .border(1.5.dp, if (original) Palette.line else Color.Transparent, shape).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(4.dp, 16.dp).background(Palette.brandBlue, CircleShape))
            Text(label.capitals(), style = sans(12, FontWeight.Bold).tracked(1.2),
                color = if (original) Palette.brandBlue else Palette.blueDark)
        }
        CompositionLocalProvider(LocalLayoutDirection provides if (rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            SelectionContainer(Modifier.fillMaxWidth()) {
                Text(text, color = Palette.ink, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth(),
                    style = if (original) TextStyle(fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 31.sp)
                    else sans(17).copy(lineHeight = 26.sp))
            }
        }
    }
}
