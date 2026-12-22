package com.vikstudios.bovary.ui.lessons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonStep
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.SpeechAnalysis
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.link
import com.vikstudios.bovary.ui.readingItalic
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

/** A passage that `SpeechAnalysis.enrich` added to a speech; false for a step of another kind, left to the lesson. */
@Composable
fun SpeechAnalysisPassage(lesson: Lesson, step: LessonStep): Boolean {
    when (step.type) {
        SpeechAnalysis.BEFORE -> SpeechHistory("How it came to this", Icons.Filled.History, step.text.orEmpty())
        SpeechAnalysis.AFTER -> SpeechHistory("What happened next", Icons.AutoMirrored.Filled.ArrowForward, step.text.orEmpty())
        SpeechAnalysis.DEVICES -> SpeechDevices(SpeechAnalysis.of(lesson)?.devices.orEmpty())
        SpeechAnalysis.EXPLORE -> step.asset?.let { asset ->
            SpeechAnalysis.picture(asset)?.let { (picture, spots) -> PictureExplorer(asset, picture, spots) }
        }
        else -> return false
    }
    return true
}

/** The figures of a speech: its name, the line where it is heard, what it is and what it does. */
@Composable
fun SpeechDevices(devices: List<SpeechAnalysis.Device>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Text(tr("Stylistic devices"), style = slab(26), color = Palette.ink, modifier = Modifier.semantics { heading() })
        devices.forEachIndexed { index, device ->
            Column(Modifier.fillMaxWidth().background(Palette.mist, RoundedCornerShape(22.dp)).padding(18.dp),
                Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).background(Palette.brandBlue, CircleShape).clearAndSetSemantics {}, Alignment.Center) {
                        Text((index + 1).localized(), style = sans(14, FontWeight.Bold), color = Color.White)
                    }
                    Text(device.name, style = sans(19, FontWeight.Bold), color = Palette.ink)
                }
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(Palette.sunYellow, CircleShape))
                    Text(remember(device) { LessonText.styled(Quotes.ensure(device.line)) },
                        style = sans(18).copy(lineHeight = 26.sp).readingItalic(), color = Palette.ink)
                }
                Text(remember(device) { Glossary.link(device.what) }, style = sans(15).copy(lineHeight = 22.sp), color = Palette.muted)
                Text(remember(device) { Glossary.link(LessonText.styled(device.effect)) },
                    style = sans(17).copy(lineHeight = 25.sp), color = Palette.ink)
            }
        }
    }
}

/** "How it came to this" and "What happened next": a title (a key) and a few lines. */
@Composable
fun SpeechHistory(title: String, icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Palette.blueTint, RoundedCornerShape(22.dp)).padding(18.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(20.dp))
            Text(tr(title), style = sans(15, FontWeight.Bold), color = Palette.brandBlue)
        }
        Text(remember(text) { Glossary.link(LessonText.styled(text)) }, style = sans(18).copy(lineHeight = 27.sp), color = Palette.ink)
    }
}
