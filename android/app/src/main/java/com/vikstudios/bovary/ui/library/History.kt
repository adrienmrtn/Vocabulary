package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.ListBody
import com.vikstudios.bovary.ui.components.WordRow
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.relative
import com.vikstudios.bovary.ui.sans

/**
 * The words seen, as a list or as "Test me": each word alone, its meaning
 * shown on a tap. From Profile's "Test me", the screen opens on the cards.
 */
@Composable
fun HistoryScreen(startInTest: Boolean = false) {
    var testing by rememberSaveable { mutableStateOf(startInTest) }
    val entries = UserStore.state.history.filter { Catalog.word(it.lemma) != null }
    ScreenFrame("History") {
        Column(Modifier.fillMaxSize()) {
            if (entries.isNotEmpty()) {
                ModeChips(testing) {
                    testing = it
                    Analytics.track("history_mode_changed", mapOf("mode" to if (it) "test" else "list"))
                }
            }
            Box(Modifier.weight(1f)) {
                if (testing && entries.isNotEmpty()) {
                    HistoryFlashcards(entries.map { it.lemma })
                } else {
                    ListBody("History", entries.isEmpty(), "The words you see will be listed here.") {
                        items(entries.size, key = { entries[it].lemma }) { index ->
                            val entry = entries[index]
                            Catalog.word(entry.lemma)?.let { WordRow(it, caption = relative(entry.seenAt)) }
                        }
                    }
                }
            }
        }
    }
}

/** "All words" or "Test me", as two pills with a drawing. */
@Composable
private fun ModeChips(testing: Boolean, onSelect: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Triple(false, "All words", "obj_books"), Triple(true, "Test me", "obj_lorgnette")).forEach { (test, title, art) ->
            val on = test == testing
            Row(
                Modifier.minimumInteractiveComponentSize().heightIn(min = 42.dp).clip(CircleShape)
                    .background(if (on) Palette.brandBlue else Palette.mist)
                    .semantics { role = Role.Tab; selected = on }
                    .pressable { if (!on) { Haptics.select(); onSelect(test) } }
                    .padding(start = 10.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FitImage(art, Modifier.size(22.dp))
                Text(tr(title), style = sans(15, FontWeight.SemiBold), color = if (on) Color.White else Palette.ink, maxLines = 1)
            }
        }
    }
}
