package com.vikstudios.bovary.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.card
import com.vikstudios.bovary.ui.components.pop
import com.vikstudios.bovary.ui.components.reveal
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.hand
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// A few minutes a day

/** Two curves drawn side by side: a few minutes a day with Bovary, and no routine at all. */
@Composable
internal fun GrowthPage(next: () -> Unit) {
    val orange = Color(0xFFFF8A1F)
    var start by remember { mutableStateOf(false) }
    var listed by remember { mutableStateOf(false) }
    val drawn by animateFloatAsState(if (start) 1f else 0f, tween(1500), label = "drawn")
    LaunchedEffect(Unit) {
        delay(700)
        start = true
        delay(1400)
        Haptics.success()
        listed = true
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("A few minutes a day change everything.")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.rise(0.15).fillMaxWidth().card(24.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Time runs from left to right in every language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Canvas(Modifier.fillMaxWidth().height(150.dp).clearAndSetSemantics {}) {
                        for (line in 0 until 3) {
                            val y = size.height * line / 3f
                            drawLine(Palette.line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                        drawLine(Palette.line, Offset(0f, size.height), Offset(size.width, size.height), 1.5.dp.toPx())
                        drawPath(curve(size, 0.08f, closed = true), Brush.verticalGradient(
                            listOf(Palette.brandBlue.copy(alpha = 0.2f), Palette.brandBlue.copy(alpha = 0f))), alpha = drawn)
                        drawPath(trim(curve(size, 0.76f), drawn), orange, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx()))))
                        drawPath(trim(curve(size, 0.08f), drawn), Palette.brandBlue, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Row {
                        Text(tr("Today"), style = sans(14), color = Palette.muted)
                        Spacer(Modifier.weight(1f))
                        Text(tr("3 months"), style = sans(14, FontWeight.SemiBold), color = Palette.ink)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Legend(Palette.brandBlue, "With Bovary", dashed = false)
                    Legend(orange, "Without a routine", dashed = true)
                }
            }
            Column(Modifier.reveal(listed).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.blueTint)
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
                Text(tr("With Bovary, you sharpen"), style = slab(20), color = Palette.ink, modifier = Modifier.padding(bottom = 8.dp))
                val gains = listOf("your vocabulary", "the way you write", "your conversations")
                gains.forEachIndexed { index, gain ->
                    Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(gain), style = sans(17), color = Palette.ink, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.CallMade, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
                    }
                    if (index < gains.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.line))
                }
            }
        }
    }
}

/** A curve from the bottom left corner to the right edge at `end`, a share of the height from the top. */
private fun curve(size: Size, end: Float, closed: Boolean = false): Path {
    val start = 0.94f
    return Path().apply {
        moveTo(0f, size.height * start)
        cubicTo(size.width * 0.4f, size.height * (start - 0.04f), size.width * 0.7f,
            size.height * (end + (start - end) * 0.25f), size.width, size.height * end)
        if (closed) {
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
    }
}

/** The first `fraction` of a path's length. */
private fun trim(path: Path, fraction: Float): Path {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val out = Path()
    measure.getSegment(0f, measure.length * fraction.coerceIn(0f, 1f), out, true)
    return out
}

@Composable
private fun Legend(color: Color, text: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.width(24.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(if (dashed) 3 else 1) {
                Box(Modifier.size(if (dashed) 6.dp else 24.dp, 3.5.dp).clip(CircleShape).background(color))
            }
        }
        FitText(tr(text), sans(14), Palette.ink, smallest = 0.8f)
    }
}

// Other languages

/** "hello" in each language of the app. */
private val hello = mapOf(
    AppLanguage.ENGLISH to "hello", AppLanguage.FRENCH to "bonjour", AppLanguage.SPANISH to "hola",
    AppLanguage.ITALIAN to "ciao", AppLanguage.GERMAN to "hallo", AppLanguage.PORTUGUESE_BRAZIL to "olá",
    AppLanguage.PORTUGUESE_PORTUGAL to "olá", AppLanguage.DUTCH to "hallo", AppLanguage.SWEDISH to "hej",
    AppLanguage.DANISH to "hej", AppLanguage.NORWEGIAN to "hei", AppLanguage.FINNISH to "hei",
    AppLanguage.POLISH to "cześć", AppLanguage.CZECH to "ahoj", AppLanguage.SLOVAK to "ahoj",
    AppLanguage.SLOVENIAN to "živjo", AppLanguage.CROATIAN to "bok",
    AppLanguage.ESTONIAN to "tere", AppLanguage.LATVIAN to "sveiki", AppLanguage.LITHUANIAN to "labas",
    AppLanguage.BULGARIAN to "здравей", AppLanguage.HUNGARIAN to "szia",
    AppLanguage.ROMANIAN to "salut", AppLanguage.GREEK to "γεια", AppLanguage.RUSSIAN to "привет",
    AppLanguage.TURKISH to "merhaba", AppLanguage.ARABIC to "مرحبا", AppLanguage.HEBREW to "שלום",
    AppLanguage.JAPANESE to "こんにちは", AppLanguage.SPANISH_LATAM to "hola", AppLanguage.CHINESE to "你好",
    AppLanguage.CHINESE_TRADITIONAL to "你好", AppLanguage.KOREAN to "안녕하세요",
)

/**
 * Bovary teaches every language of the app: "hello" in six of them, in
 * handwriting, on tilted tiles. The language being learned comes first, in teal.
 */
@Composable
internal fun LanguagesPage(next: () -> Unit) {
    val current = Translations.language
    val others = listOf(AppLanguage.ENGLISH, AppLanguage.SPANISH, AppLanguage.ITALIAN, AppLanguage.GERMAN,
        AppLanguage.FRENCH, AppLanguage.PORTUGUESE_BRAZIL)
    val shown = (listOf(current) + others.filter { it != current }).take(6)
    val tilts = listOf(-3f, 2f, -2f, 3f, -1f, 2f)
    OnboardingPage(cta = "Continue", next = next, title = tr("I can teach you the languages you're learning, too."),
        subtitle = tr("English, Spanish, Italian, German… Switch anytime in your settings.")) {
        // The same order of tiles in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                shown.chunked(2).forEachIndexed { row, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        pair.forEachIndexed { column, language ->
                            val index = row * 2 + column
                            val first = index == 0
                            val ink = if (first) Color.White else Palette.deepTeal
                            Column(
                                Modifier.weight(1f).pop(0.25 + index * 0.06).graphicsLayer { rotationZ = tilts[index % tilts.size] }
                                    .height(104.dp).clip(RoundedCornerShape(20.dp))
                                    .background(if (first) Palette.brandBlue else Palette.blueTint)
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                            ) {
                                FitText(hello[language] ?: "hello", hand(36), ink)
                                FitText(language.displayName, sans(13, FontWeight.Bold), ink, smallest = 0.7f)
                            }
                        }
                    }
                }
            }
        }
    }
}
