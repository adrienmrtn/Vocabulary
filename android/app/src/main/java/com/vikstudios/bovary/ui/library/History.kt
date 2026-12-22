package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.ui.components.ListScreen
import com.vikstudios.bovary.ui.components.WordRow
import com.vikstudios.bovary.ui.components.relative

@Composable
fun HistoryScreen() {
    val entries = UserStore.state.history.filter { Catalog.word(it.lemma) != null }
    ListScreen("History", entries.isEmpty(), "The words you see will be listed here.") {
        items(entries.size, key = { entries[it].lemma }) { index ->
            val entry = entries[index]
            Catalog.word(entry.lemma)?.let { WordRow(it, caption = relative(entry.seenAt)) }
        }
    }
}
