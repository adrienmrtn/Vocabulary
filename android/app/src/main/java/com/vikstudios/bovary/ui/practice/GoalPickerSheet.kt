package com.vikstudios.bovary.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Progression
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab

/** The goal of the day, chosen from four. */
@Composable
fun GoalPickerSheet() {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FitImage(EmmaPose.THINK.art, Modifier.size(64.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("Your daily goal"), style = slab(24), color = Palette.ink, modifier = Modifier.semantics { heading() })
                Text(tr("A little every day beats a lot once in a while."), style = sans(14), color = Palette.muted)
            }
        }
        Progression.goals.forEach { goal ->
            val on = Progression.goal == goal.points
            ChoicePill("${tr(goal.name)} · ${goal.points} XP", Modifier.semantics { selected = on; role = Role.RadioButton }.pressable {
                Haptics.select()
                Progression.chooseGoal(goal.points)
                Nav.dismiss(Sheet.GoalPicker)
            }, hint = tr(goal.detail), fill = if (on) Palette.blueTint else Palette.mist,
                stroke = if (on) Palette.brandBlue else Color.Transparent) { ChoiceMark(on) }
        }
    }
}
