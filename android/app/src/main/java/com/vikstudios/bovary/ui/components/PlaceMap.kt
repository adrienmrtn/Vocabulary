package com.vikstudios.bovary.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.vikstudios.bovary.data.Atlas
import com.vikstudios.bovary.data.GlossaryEntry
import com.vikstudios.bovary.data.PlaceProjection
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import java.util.Locale

private val Sea = Color(0xFFD6E3F6)
private val Land = Color(0xFFFBF7F2)
private val Border = Color(0xFFB9AFA6)

/**
 * A region in its country, its extent in blue. Drawn from the outlines the
 * app carries, so it needs neither a key nor the network; a tap opens the
 * place in the member's maps app.
 */
@Composable
fun PlaceMap(place: GlossaryEntry.Place, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val atlas by produceState<Atlas?>(null) { value = Atlas.load(context) }
    val name = remember(place, atlas) { placeName(place, atlas, Translations.language.locale) }
    val open = { Haptics.tap(); openInMaps(context, place) }
    Box(modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(20.dp)).background(Sea).pressable(onClick = open)
        .clearAndSetSemantics {
            contentDescription = name
            role = Role.Button
            onClick { open(); true }
        }) {
        Canvas(Modifier.fillMaxSize()) {
            val projection = PlaceProjection(place.lat, place.lon, place.spanKm.coerceAtLeast(50.0), size.width, size.height)
            atlas?.let { drawLands(it, projection) }
            if (place.radiusKm > 0) {
                val radius = place.radiusKm.toFloat() * projection.pixelsPerKm
                drawCircle(Palette.brandBlue.copy(alpha = 0.25f), radius)
                drawCircle(Palette.brandBlue, radius, style = Stroke(2.dp.toPx()))
            }
            drawCircle(Color.White, 7.dp.toPx())
            drawCircle(Palette.brandBlue, 5.dp.toPx())
        }
        Row(Modifier.align(Alignment.BottomStart).padding(12.dp).clip(CircleShape).background(Color.White)
            .border(1.dp, Palette.line, CircleShape).padding(horizontal = 12.dp, vertical = 7.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Icon(Icons.Filled.Place, null, tint = Palette.brandBlue, modifier = Modifier.size(18.dp))
            Text(name, style = sans(14, FontWeight.SemiBold), color = Palette.ink)
        }
    }
}

private fun DrawScope.drawLands(atlas: Atlas, projection: PlaceProjection) {
    val line = Stroke(1.dp.toPx(), join = StrokeJoin.Round)
    for (land in atlas.lands) for (turn in listOf(-360, 0, 360)) {
        if (!projection.shows(land, turn)) continue
        val outline = Path()
        for (at in land.points.indices step 2) {
            val point = Offset(projection.x(land.points[at], turn), projection.y(land.points[at + 1]))
            if (at == 0) outline.moveTo(point.x, point.y) else outline.lineTo(point.x, point.y)
        }
        outline.close()
        drawPath(outline, Land)
        drawPath(outline, Border, style = line)
    }
}

/** "Berry · France", or the label alone when it is the country's own name. */
private fun placeName(place: GlossaryEntry.Place, atlas: Atlas?, locale: Locale): String {
    val country = atlas?.countryAt(place.lat, place.lon)?.let { Atlas.countryName(it, locale) }.orEmpty()
    return listOf(place.label, country).filter { it.isNotEmpty() }.distinct().joinToString(" · ")
}

private fun openInMaps(context: Context, place: GlossaryEntry.Place) {
    val point = "${place.lat},${place.lon}"
    val view = Intent(Intent.ACTION_VIEW, "geo:$point?q=$point(${Uri.encode(place.label)})".toUri())
    // Without a maps app, the tap does nothing: the map is already on the card.
    runCatching { context.startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
