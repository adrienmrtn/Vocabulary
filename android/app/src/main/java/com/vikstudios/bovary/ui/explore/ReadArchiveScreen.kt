package com.vikstudios.bovary.ui.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.SectionTitle

/** The stories of one section of Explore already read, to read again. */
@Composable
fun ReadArchiveScreen(kind: String) {
    val section = ExploreFilter.of(kind)
    val lessons = section.kind?.let { LessonCatalog.of(it) }.orEmpty().filter { it.id in LessonProgress.read }
    val idioms = if (section.kind == null) ExpressionCatalog.all.filter { it.id in ExpressionProgress.read } else emptyList()
    ScreenFrame("Already read") {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SectionTitle(section.archiveTitle) }
            items(lessons, key = { it.id }) { lesson -> LessonRow(lesson, read = true) { openLesson(lesson, "explore_read") } }
            items(idioms, key = { it.id }) { idiom -> IdiomRow(idiom, read = true) { openIdiom(idiom, "explore_read") } }
        }
    }
}
