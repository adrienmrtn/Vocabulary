package com.vikstudios.bovary.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** What earns points in the league, and what happens on Monday. */
@Composable
fun LeagueRulesSheet() {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(16.dp)) {
        FitImage("obj_trophy", Modifier.size(96.dp))
        Text(tr("How to climb"), style = serif(28), color = Palette.ink, modifier = Modifier.semantics { heading() })
        Rule(Icons.AutoMirrored.Filled.MenuBook, "Each word you read: 10 points")
        Rule(Icons.Filled.CalendarMonth, "Each day you open Bovary: 20 points")
        Rule(Icons.Filled.SportsEsports, "Levels, games and the challenge of the day: the XP they earn")
        Rule(Icons.Filled.ArrowCircleUp, "On Monday, the top five go up a tier and the last five go down one.")
        Rule(Icons.Filled.Group, "Your rivals are simulated readers, paced like real learners.")
    }
}

@Composable
private fun Rule(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.size(24.dp))
        Text(tr(text), style = sans(16), color = Palette.ink)
    }
}
