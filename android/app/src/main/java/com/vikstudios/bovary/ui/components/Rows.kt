package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif

/** A row that opens another screen: an icon, a title, a chevron. */
@Composable
fun LinkRow(icon: ImageVector, title: String, trailing: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Palette.brandBlue, modifier = Modifier.width(24.dp).size(20.dp))
        Text(tr(title), style = sans(16, FontWeight.Medium), color = Palette.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = sans(15), color = Palette.muted, maxLines = 1)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted, modifier = Modifier.size(24.dp))
    }
}

/** The small lock drawn on a topic kept for subscribers. */
@Composable
fun LockBadge(modifier: Modifier = Modifier) {
    val label = tr("Premium")
    Box(modifier.size(28.dp).clip(CircleShape).background(Palette.ink.copy(alpha = 0.78f))
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun ImageRow(title: String, image: String, modifier: Modifier = Modifier, locked: Boolean = false, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().height(78.dp).card().pressable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(title), style = serif(20), color = Palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 10.dp))
        Box(Modifier.width(110.dp).fillMaxSize()) {
            FitImage(image, Modifier.fillMaxSize().padding(vertical = 4.dp).padding(end = 10.dp))
            if (locked) LockBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}
