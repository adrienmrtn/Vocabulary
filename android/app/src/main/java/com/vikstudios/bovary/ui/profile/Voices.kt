package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    var voice = Prefs.string(Speaker.VOICE_KEY) ?: Translations.language.defaultVoice
    val current = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(voice) }
    voice = current.value
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VoiceOption.all.forEach { option ->
            val on = voice == option.id
            ChoicePill(tr(option.name), Modifier.pressable {
                Haptics.select()
                Analytics.track("voice_changed", mapOf("voice" to option.id, "before" to voice))
                current.value = option.id
                Prefs.putString(Speaker.VOICE_KEY, option.id)
                Speaker.say(tr("Flaubert searched for the right word."), option.id)
            }, fill = if (on) Palette.blueTint else Color.White, stroke = if (on) Palette.brandBlue else Palette.line,
                strokeWidth = if (on) 2.dp else 1.5.dp) { ChoiceMark(on) }
        }
    }
}

@Composable
fun VoiceScreen() = SimpleScreen("Voices") { VoiceList() }
