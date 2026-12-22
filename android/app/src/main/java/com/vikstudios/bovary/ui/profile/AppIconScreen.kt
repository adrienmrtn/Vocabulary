package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.IconTile
import com.vikstudios.bovary.ui.components.SectionLabel
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans

/**
 * The member's icon: a character on a background, shown in Settings and to
 * their opponents in the duels. A tap applies it at once. Android keeps one
 * icon on the home screen, so there is nothing to confirm.
 */
@Composable
fun AppIconScreen() {
    val character = Settings.iconCharacter.value.coerceIn(0, IconOptions.characters.size - 1)
    val background = Settings.iconBackground.value.coerceIn(0, IconOptions.backgrounds.size - 1)
    LaunchedEffect(Unit) {
        Haptics.page()
        Analytics.screen("app_icon")
    }

    fun choose(newCharacter: Int, newBackground: Int) {
        Haptics.select()
        Analytics.track("icon_style_changed", mapOf("character" to newCharacter, "background" to newBackground))
        Settings.iconCharacter.value = newCharacter
        Settings.iconBackground.value = newBackground
        UserStore.settingsChanged()
    }

    SimpleScreen("App icon") {
        IconTile(character, background, Modifier.align(Alignment.CenterHorizontally).size(132.dp))
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            SectionLabel("Character")
            // Four on a row, so each one stays wide enough to touch.
            Choices(IconOptions.characters.size) { index, modifier ->
                val on = index == character
                val name = tr(IconOptions.characters[index].name)
                IconTile(index, background, modifier.semantics { contentDescription = name; selected = on; role = Role.RadioButton }
                    .border(3.dp, if (on) Palette.brandBlue else Color.Transparent, RoundedCornerShape(20.dp))
                    .pressable { choose(index, background) }.padding(5.dp))
            }
            Text(tr(IconOptions.characters[character].name), style = sans(15, FontWeight.SemiBold), color = Palette.ink)
        }
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            SectionLabel("Background")
            Choices(IconOptions.backgrounds.size) { index, modifier ->
                val on = index == background
                val name = tr("%@ background", IconOptions.backgrounds[index].name)
                val shape = RoundedCornerShape(12.dp)
                Box(modifier.height(48.dp).clip(shape).background(Color(IconOptions.backgrounds[index].color))
                    .border(if (on) 3.dp else 1.dp, if (on) Palette.brandBlue else Palette.line, shape)
                    .semantics { contentDescription = name; selected = on; role = Role.RadioButton }
                    .pressable { choose(character, index) })
            }
        }
    }
}

/** Choices of the same width, four on a row; the last row is centred. */
@Composable
private fun Choices(total: Int, cell: @Composable (index: Int, modifier: Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = minOf((maxWidth - 24.dp) / 4, 96.dp)
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            (0 until total).chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { cell(it, Modifier.width(width)) } }
            }
        }
    }
}
