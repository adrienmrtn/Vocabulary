package com.vikstudios.bovary.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr

/** How long the splash stays before it fades out (1.4 s on iOS, RootView in BovaryApp.swift). */
const val SPLASH_MILLIS = 1400L

/** How long the splash takes to fade out. */
const val SPLASH_FADE_MILLIS = 450

/**
 * Shown at each launch while the app gets ready: Bovary on the teal ground,
 * with handwritten words drifting behind her, and the name. The system splash
 * before it is the same teal (themes.xml), so nothing flashes. As on iOS
 * (SplashView in Rewards.swift).
 */
@Composable
fun SplashView() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow), label = "appear")
    val drift by animateFloatAsState(if (shown) 1f else 0f, tween(2400), label = "drift")
    Box(Modifier.fillMaxSize().background(Palette.teal).clearAndSetSemantics { contentDescription = "Bovary" },
        contentAlignment = Alignment.Center) {
        HandwrittenWords(Color(0xFF0045B5), modifier = Modifier.fillMaxSize().graphicsLayer {
            translationY = (10f - 20f * drift) * density
        })
        Column(Modifier.padding(top = 40.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.mascot_zen), null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(190.dp, 216.dp).graphicsLayer {
                    val scale = 0.6f + 0.4f * appear
                    scaleX = scale
                    scaleY = scale
                    alpha = appear.coerceIn(0f, 1f)
                })
            Box(Modifier.padding(top = 6.dp).width((60 + 60 * appear.coerceIn(0f, 1.2f)).dp).height(18.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.14f)))
            Text("Bovary", style = slab(52, FontWeight.Bold), color = Color.White,
                modifier = Modifier.padding(top = 26.dp).graphicsLayer {
                    alpha = appear.coerceIn(0f, 1f)
                    translationY = (1f - appear) * 12f * density
                })
            Text(tr("Learn %@ words", Translations.language.displayName.uppercase(Translations.language.locale)),
                style = sans(15).copy(letterSpacing = 0.4.sp), color = Color.White,
                modifier = Modifier.padding(top = 4.dp).graphicsLayer { alpha = appear.coerceIn(0f, 1f) })
        }
    }
}

/** Words written by hand, scattered and tilted, behind a coloured page. */
@Composable
fun HandwrittenWords(color: Color = Color.White.copy(alpha = 0.1f), size: Int = 40, modifier: Modifier = Modifier) {
    val words = listOf("serene", "candid", "vivid", "ponder", "zeal", "lucid", "witty", "bold", "subtle", "yearn",
        "quaint", "brisk", "novel", "humble", "frugal", "swift", "naive", "elusive")
    BoxWithConstraints(modifier.clearAndSetSemantics {}) {
        val columns = 3
        val rows = (maxHeight.value / 120).toInt() + 1
        for (index in 0 until columns * rows) {
            val column = index % columns
            val row = index / columns
            val jitter = ((index * 37) % 40) - 20
            val x = maxWidth * ((column + 0.5f) / columns) + jitter.dp
            val y = (row * 120 + 40 + jitter).dp
            Text(words[index % words.size], style = hand(size + (index * 7) % 14), color = color, softWrap = false,
                maxLines = 1,
                modifier = Modifier
                    // Centred on its spot, as `position` does on iOS, however wide the word.
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(Constraints())
                        layout(0, 0) { placeable.place(-placeable.width / 2, -placeable.height / 2) }
                    }
                    .offset(x, y)
                    .graphicsLayer { rotationZ = ((index * 53) % 24 - 12).toFloat() })
        }
    }
}
