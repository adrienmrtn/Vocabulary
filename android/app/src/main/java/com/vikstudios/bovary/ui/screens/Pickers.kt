package com.vikstudios.bovary.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.IconOptions
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.VoiceOption
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Speaker
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.IconTile
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.SectionLabel
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.widget.WidgetSettings
import com.vikstudios.bovary.widget.WidgetSync
import com.vikstudios.bovary.widget.WordWidgetReceiver

/** Character and background pickers, shared by onboarding and Profile. */
@Composable
fun IconPicker() {
    val character = Settings.iconCharacter.value.coerceIn(0, IconOptions.characters.size - 1)
    val background = Settings.iconBackground.value.coerceIn(0, IconOptions.backgrounds.size - 1)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        IconTile(character, background, Modifier.size(132.dp).softShadow(12.dp, RoundedCornerShape(30.dp), 0.14f))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Character")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOptions.characters.forEachIndexed { index, option ->
                    val shape = RoundedCornerShape(14.dp)
                    IconTile(index, background, Modifier
                        .weight(1f)
                        .border(if (index == character) 3.dp else 0.dp,
                            if (index == character) Palette.brandBlue else Color.Transparent, shape)
                        .semantics { contentDescription = tr(option.name) }
                        .pressable {
                            Haptics.select()
                            Analytics.track("icon_style_changed", mapOf("character" to index, "background" to background))
                            Settings.iconCharacter.value = index
                            UserStore.settingsChanged()
                        })
                }
            }
            Text(tr(IconOptions.characters[character].name), style = sans(15, FontWeight.SemiBold), color = Palette.ink)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Background")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconOptions.backgrounds.forEachIndexed { index, option ->
                    val shape = RoundedCornerShape(12.dp)
                    Box(Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(shape)
                        .background(Color(option.color))
                        .border(if (index == background) 3.dp else 1.5.dp,
                            if (index == background) Palette.brandBlue else Palette.line, shape)
                        .semantics { contentDescription = tr("%@ background", tr(option.name)) }
                        .pressable {
                            Haptics.select()
                            Analytics.track("icon_style_changed", mapOf("character" to character, "background" to index))
                            Settings.iconBackground.value = index
                            UserStore.settingsChanged()
                        })
                }
            }
        }
    }
}

/**
 * The word-feed themes. On top, today's word dressed in the chosen theme: it
 * changes colour as a swatch is tapped. Used in onboarding, on the home page
 * and in Profile.
 */
@Composable
fun ThemeGrid() {
    val chosen = Settings.theme.value
    val theme = AppTheme.at(chosen)
    val word = Catalog.featured
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .softShadow(16.dp, shape)
                .clip(shape)
                .background(theme.ground)
                .border(1.5.dp, Palette.line, shape)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Text(tr("Word of the day").uppercase(Translations.language.locale),
                style = sans(11, FontWeight.Bold).copy(letterSpacing = 1.6.sp), color = theme.text.copy(alpha = 0.7f))
            Text(word.text, style = serif(42), color = theme.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(word.definition, style = serif(17, bold = false), color = theme.text.copy(alpha = 0.9f),
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        AppTheme.all.chunked(3).forEachIndexed { row, items ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { column, item ->
                    val index = row * 3 + column
                    Swatch(item, index == chosen, Modifier.weight(1f).rise(0.06 + index * 0.04)) {
                        Haptics.select()
                        Analytics.track("theme_changed", mapOf("theme" to index, "before" to chosen))
                        Settings.theme.value = index
                        UserStore.settingsChanged()
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(item: AppTheme, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (on) 1f else 0.93f, spring(dampingRatio = 0.7f), label = "swatch")
    Column(
        modifier
            .semantics { contentDescription = tr("%@ theme", tr(item.name)) }
            .pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
            Box(Modifier
                .border(if (on) 2.5.dp else 0.dp, if (on) Palette.brandBlue else Color.Transparent, RoundedCornerShape(22.dp))
                .padding(4.dp)) {
                val shape = RoundedCornerShape(18.dp)
                Box(Modifier.fillMaxWidth().height(84.dp).clip(shape).background(item.ground)
                    .border(1.5.dp, Palette.line, shape), contentAlignment = Alignment.Center) {
                    Text("Aa", style = serif(26), color = item.text)
                }
            }
            if (on) {
                Icon(Icons.Filled.CheckCircle, null, tint = Palette.brandBlue,
                    modifier = Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(22.dp)
                        .background(Color.White, CircleShape))
            }
        }
        Text(tr(item.name), style = sans(13, if (on) FontWeight.Bold else FontWeight.Medium),
            color = if (on) Palette.ink else Palette.muted, maxLines = 1)
    }
}

/** The small widget as it will look on the Home Screen. */
@Composable
fun WidgetPreview(color: Int) {
    val style = WidgetSettings.style(color)
    val word = Catalog.featured
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .size(158.dp)
            .softShadow(12.dp, shape, 0.14f)
            .clip(shape)
            .background(style.background)
            .border(1.5.dp, Palette.line, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(tr("WORD OF THE DAY"), style = sans(10, FontWeight.Bold).copy(letterSpacing = 1.sp),
            color = style.text.copy(alpha = 0.8f))
        Text(word.text, style = serif(24), color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(word.definition, style = sans(13), color = style.text, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

/** The preview and the row of colours, shared by onboarding and Profile. */
@Composable
fun WidgetColorPicker() {
    val context = LocalContext.current
    val chosen = Settings.widgetColor.value
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        WidgetPreview(chosen)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Widget color")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WidgetSettings.colors.forEachIndexed { index, style ->
                    val shape = RoundedCornerShape(12.dp)
                    Box(Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(shape)
                        .background(style.background)
                        .border(if (index == chosen) 3.dp else 1.5.dp,
                            if (index == chosen) Palette.brandBlue else Palette.line, shape)
                        .semantics { contentDescription = tr(style.name) }
                        .pressable {
                            Haptics.select()
                            Analytics.track("widget_color_changed", mapOf("color" to style.name))
                            Settings.widgetColor.value = index
                            WidgetSync.refresh(context)
                        })
                }
            }
        }
    }
}

/**
 * How to put the widget on the Home Screen. Where the launcher allows it, a
 * button asks it to place the widget directly.
 */
@Composable
fun WidgetSteps() {
    val context = LocalContext.current
    val manager = AppWidgetManager.getInstance(context)
    val canPin = manager?.isRequestPinAppWidgetSupported == true
    val steps = listOf(
        "Touch and hold an empty area of your Home Screen",
        "Tap Widgets",
        "Find Bovary, then touch and hold the widget to place it",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Add it to your Home Screen")
        steps.forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Palette.brandBlue), contentAlignment = Alignment.Center) {
                    Text("${index + 1}", style = sans(14, FontWeight.Bold), color = Color.White)
                }
                Text(tr(step), style = sans(16), color = Palette.ink, modifier = Modifier.weight(1f).padding(top = 2.dp))
            }
        }
        if (canPin) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton("Add to Home Screen") {
                manager.requestPinAppWidget(ComponentName(context, WordWidgetReceiver::class.java), null, null)
            }
        }
    }
}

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
