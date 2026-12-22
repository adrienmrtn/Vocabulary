package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.pressable

/** The languages, as the picker of Settings lists them. Choosing one switches the app at once. */
@Composable
fun LanguageScreen() {
    val current = Translations.language
    val list = rememberLazyListState(maxOf(AppLanguage.entries.indexOf(current) - 3, 0))
    ScreenFrame("Language") {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(AppLanguage.entries) { _, language ->
                val on = language == current
                ChoicePill(language.displayName, Modifier.semantics { selected = on }.pressable {
                    Haptics.select()
                    if (!on) LanguageStore.choose(language)
                }, emoji = language.flag, fill = if (on) Palette.blueTint else Color.White,
                    stroke = if (on) Palette.brandBlue else Palette.line, strokeWidth = if (on) 2.dp else 1.5.dp) {
                    ChoiceMark(on)
                }
            }
        }
    }
}
