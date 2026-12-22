package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.VoiceOption
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.pressable

/** The voices of the language learned; each one says a sentence when chosen. */
@Composable
fun VoiceList() {
    var voice by remember { mutableStateOf(Prefs.string(Speaker.VOICE_KEY) ?: Translations.language.defaultVoice) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VoiceOption.all.forEach { option ->
            val on = voice == option.id
            ChoicePill(tr(option.name), Modifier.semantics { selected = on }.pressable {
                Haptics.select()
                Analytics.track("voice_changed", mapOf("voice" to option.id, "before" to voice))
                voice = option.id
                Prefs.putString(Speaker.VOICE_KEY, option.id)
                Speaker.say(tr("Flaubert searched for the right word."), option.id)
            }, fill = if (on) Palette.blueTint else Palette.mist, stroke = if (on) Palette.brandBlue else Color.Transparent,
                strokeWidth = if (on) 2.dp else 1.5.dp) { ChoiceMark(on) }
        }
    }
}

@Composable
fun VoiceScreen() = SimpleScreen("Voices") { VoiceList() }
