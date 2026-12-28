package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Lives
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

/** Out of lives: wait for the next one, or earn one now by reading a lesson. */
@Composable
fun OutOfLivesView(
    /** A life came back: the level can go on. */
    onRefilled: () -> Unit,
    onClose: () -> Unit,
) {
    LaunchedEffect(Unit) { Analytics.screen("out_of_lives") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            Lives.refresh(now)
            delay(1000)
        }
    }
    LaunchedEffect(Lives.isEmpty) { if (!Lives.isEmpty) onRefilled() }

    // The lesson opened from here was read to its end: a life, once.
    var readsBefore by remember { mutableIntStateOf(-1) }
    LaunchedEffect(LessonProgress.finishes) {
        if (readsBefore < 0 || LessonProgress.finishes == readsBefore) return@LaunchedEffect
        readsBefore = -1
        Lives.gain(1, "lesson")
    }

    Column(Modifier.fillMaxSize().background(Palette.cream).wideMargins()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterEnd)) { CloseCross(onClose) }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.padding(bottom = 18.dp)) { EmmaOnDisc(EmmaPose.KIND, 220.dp, Palette.coral.copy(alpha = 0.1f)) }
                Row(Modifier.softShadow(6.dp, CircleShape).background(Color.White, CircleShape).heightIn(min = 36.dp)
                    .padding(horizontal = 12.dp).clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(Lives.CAPACITY) {
                        Icon(Icons.Filled.FavoriteBorder, null, tint = Palette.coral.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                    }
                }
            }
            Column(Modifier.padding(top = 24.dp).rise(0.1), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("You're out of lives"), style = slab(30), color = Palette.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Text(tr("Take a breath. A life comes back every 30 minutes, or earn one now."), style = sans(16),
                    color = Palette.muted, textAlign = TextAlign.Center)
                Lives.nextIn(now)?.let { left ->
                    Row(Modifier.padding(top = 6.dp).background(Palette.coral.copy(alpha = 0.1f), CircleShape)
                        .heightIn(min = 34.dp).padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Schedule, null, tint = Palette.coral, modifier = Modifier.size(17.dp))
                        Text(tr("Next life in %@", clock(left)), style = sans(15, FontWeight.Bold), color = Palette.coral)
                    }
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val lesson = remember { lessonToRead() }
            if (lesson != null) {
                PrimaryButton("Read a lesson: +1 life") {
                    readsBefore = LessonProgress.finishes
                    Nav.present(Sheet.LessonReader(lesson))
                }
            }
            QuietButton("Later", onClose)
        }
    }
}

/** A lesson not read yet, a word or a quotation, else any. */
private fun lessonToRead(): Lesson? {
    val lessons = LessonCatalog.all.filter { it.kind != Lesson.SPEECH }
    return lessons.filter { it.id !in LessonProgress.read }.randomOrNull() ?: lessons.randomOrNull()
}

/** "29:59", rounded up to the second. */
internal fun clock(milliseconds: Long): String {
    val seconds = (milliseconds + 999) / 1000
    return "${seconds / 60}:${"%02d".format(java.util.Locale.ROOT, seconds % 60)}"
}
