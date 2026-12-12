package com.vikstudios.bovary.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.R

/** How long the splash stays before it fades out. The same as SplashView.duration on iOS. */
const val SPLASH_MILLIS = 1500L

/**
 * Shown at each launch while the app gets ready: Emma, the name, a blue rule.
 * The one splash of the app, as on iOS (SplashView in Rewards.swift): the system
 * splash before it is the same cream, so nothing flashes.
 */
@Composable
fun SplashView() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val motion = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)
    val appear by animateFloatAsState(if (shown) 1f else 0f, motion, label = "appear")
    val rule by animateDpAsState(if (shown) 44.dp else 0.dp,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), label = "rule")
    Box(Modifier.fillMaxSize().background(Palette.cream).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Image(painterResource(R.drawable.char_emma), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(150.dp).graphicsLayer {
                    val scale = 0.85f + 0.15f * appear
                    scaleX = scale
                    scaleY = scale
                    alpha = appear.coerceIn(0f, 1f)
                }.clip(CircleShape))
            Text("Bovary", style = serif(46), color = Palette.ink,
                modifier = Modifier.graphicsLayer {
                    alpha = appear.coerceIn(0f, 1f)
                    translationY = (1f - appear) * 10f * density
                })
            Box(Modifier.width(rule).height(4.dp).clip(CircleShape).background(Palette.brandBlue))
        }
    }
}
