package com.vikstudios.bovary.ui.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.data.trCapitals
import com.vikstudios.bovary.ui.AppTheme
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.components.softShadow
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.tracked

// Themes

@Composable
fun ThemesScreen() {
    LaunchedEffect(Unit) {
        Haptics.page()
        Analytics.screen("themes")
    }
    ScreenFrame("Themes") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tr("The theme colours the Words tab."), style = sans(15), color = Palette.muted)
            ThemeGrid()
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
    // The one the feed opens on.
    val word = remember(Translations.language) { Catalog.wordOfTheDay() }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp)
                .clearAndSetSemantics { }
                .softShadow(16.dp, shape)
                .clip(shape)
                .background(theme.ground)
                .border(1.5.dp, Palette.line, shape)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Text(trCapitals("Word of the day"), style = sans(11, FontWeight.Bold).tracked(1.6), color = theme.text.copy(alpha = 0.7f))
            FitText(word.text, serif(42), theme.text, minScale = 0.6f)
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
            .semantics { contentDescription = tr("%@ theme", tr(item.name)); selected = on; role = Role.Button }
            .pressable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
            Box(Modifier
                .border(if (on) 2.5.dp else 0.dp, if (on) Palette.brandBlue else Color.Transparent, RoundedCornerShape(22.dp))
                .padding(4.dp)) {
                val shape = RoundedCornerShape(18.dp)
                Box(Modifier.fillMaxWidth().height(84.dp).clearAndSetSemantics { }.clip(shape).background(item.ground)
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
        FitText(tr(item.name), sans(13, if (on) FontWeight.Bold else FontWeight.Medium),
            if (on) Palette.ink else Palette.muted, Modifier.clearAndSetSemantics { }, minScale = 0.8f)
    }
}
