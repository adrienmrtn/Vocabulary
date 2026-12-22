package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.ui.components.ListScreen
import com.vikstudios.bovary.ui.components.WordRow

@Composable
fun FavoritesScreen() {
    val words = UserStore.state.favorites.mapNotNull { Catalog.word(it) }
    ListScreen("Favorites", words.isEmpty(), "Tap the heart on a word to keep it here.") {
        items(words.size, key = { words[it].text }) { WordRow(words[it]) }
    }
}
