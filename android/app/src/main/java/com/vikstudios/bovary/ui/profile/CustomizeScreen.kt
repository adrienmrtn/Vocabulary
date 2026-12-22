package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** The app's look and habits: themes, notifications, voices and the icon. Reached from Profile and from Settings. */
@Composable
fun CustomizeScreen() {
    SimpleScreen("Customize the app", 12.dp) {
        // Themes first, across the page; the icon takes the last row whole.
        WideTile("Themes", "iso_themes", Screen.Themes, Modifier.rise(0.02), detail = "The theme colours the Words tab.")
        Row(Modifier.rise(0.06).height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) {
            Tile("Notifications", "iso_reminders", Screen.Reminders)
            Tile("Voices", "iso_voices", Screen.Voices)
        }
        WideTile("App icon", "iso_appicon", Screen.AppIcon, Modifier.rise(0.1))
    }
}

/** A tile across the page: a title and a line, the drawing at the end. */
@Composable
private fun WideTile(title: String, image: String, screen: Screen, modifier: Modifier = Modifier, detail: String? = null) {
    Row(modifier.fillMaxWidth().card().semantics(mergeDescendants = true) { role = Role.Button }.pressable { Nav.push(screen) }
        .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(tr(title), style = serif(22), color = Palette.ink)
            if (detail != null) Text(tr(detail), style = sans(14), color = Palette.muted)
        }
        FitImage(image, Modifier.width(132.dp).height(if (detail != null) 112.dp else 92.dp))
    }
}

/** A square tile: the drawing, whole, over its title. */
@Composable
private fun RowScope.Tile(title: String, image: String, screen: Screen) {
    Column(Modifier.weight(1f).fillMaxHeight().card().semantics(mergeDescendants = true) { role = Role.Button }.pressable { Nav.push(screen) }
        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp), Arrangement.spacedBy(4.dp)) {
        FitImage(image, Modifier.fillMaxWidth().height(92.dp))
        Text(tr(title), style = serif(17), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
