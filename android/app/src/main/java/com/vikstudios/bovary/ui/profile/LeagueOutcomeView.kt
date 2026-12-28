package com.vikstudios.bovary.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.reducedMotion
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import kotlinx.coroutines.delay

/** Shown once after a week ends: where the member finished and what changed. */
@Composable
fun LeagueOutcomeView(outcome: League.Outcome, onClose: () -> Unit) {
    val promoted = outcome.toTier > outcome.fromTier
    val demoted = outcome.toTier < outcome.fromTier
    val shown = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (promoted) Haptics.success()
        delay(150)
        shown.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 110f))
    }
    Column(Modifier.fillMaxSize().wideMargins().padding(24.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(18.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            FitImage(if (promoted) "obj_trophy" else if (demoted) "obj_openbook" else "obj_trophy", Modifier.size(210.dp).graphicsLayer {
                scaleX = 0.7f + 0.3f * shown.value
                scaleY = scaleX
                alpha = shown.value.coerceIn(0f, 1f)
            })
            Text(tr(if (promoted) "You climbed!" else if (demoted) "A quieter week" else "You held your place"), style = serif(34),
                color = Palette.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Text(tr("You finished #%@ last week.", "${outcome.rank}"), style = sans(17), color = Palette.muted, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                TierEmblem(outcome.fromTier, 64.dp, Modifier.graphicsLayer { alpha = if (promoted || demoted) 0.5f else 1f })
                if (promoted || demoted) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = if (promoted) climbs else falls, modifier = Modifier.size(24.dp))
                    TierEmblem(outcome.toTier, 84.dp, Modifier.graphicsLayer {
                        scaleX = 0.3f + 0.7f * shown.value
                        scaleY = scaleX
                    })
                }
            }
            Text(tr("This week: %@", tr(League.tiers[outcome.toTier].name)), style = serif(20), color = Palette.ink, textAlign = TextAlign.Center)
        }
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().clip(CircleShape).background(Palette.ink).semantics { role = Role.Button }
            .pressable(haptic = true, onClick = onClose).heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
            Text(tr("Continue"), style = sans(17, FontWeight.SemiBold), color = Color.White)
        }
    }
}
