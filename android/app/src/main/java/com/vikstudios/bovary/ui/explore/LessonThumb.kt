package com.vikstudios.bovary.ui.explore

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.lessons.coverArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val side = 72.dp

/**
 * The covers of the lists, read small and away from the main thread: a list
 * has two hundred of them, each a whole page wide in the app.
 */
private object LessonThumbs {
    private val memory = LruCache<String, ImageBitmap>(120)

    fun ready(name: String): ImageBitmap? = memory.get(name)

    suspend fun load(context: Context, name: String, pixels: Int): ImageBitmap? {
        memory.get(name)?.let { return it }
        val id = LessonPictures.resource(name)
        val small = if (id != null) withContext(Dispatchers.IO) { shipped(context, id, pixels) }
        else LessonPictures.load(context, name)?.let { full -> withContext(Dispatchers.Default) { reduced(full, pixels) } }
        if (small != null) memory.put(name, small)
        return small
    }

    private fun shipped(context: Context, id: Int, pixels: Int): ImageBitmap? = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, id, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= pixels) sample *= 2
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }.getOrNull()

    private fun reduced(full: ImageBitmap, pixels: Int): ImageBitmap {
        val scale = pixels.toFloat() / minOf(full.width, full.height)
        if (scale >= 1f) return full
        return android.graphics.Bitmap.createScaledBitmap(full.asAndroidBitmap(),
            (full.width * scale).toInt().coerceAtLeast(1), (full.height * scale).toInt().coerceAtLeast(1), true).asImageBitmap()
    }
}

/** The cover of a lesson in a list: its picture, a drawing of the kit, or the blue ground of a lesson without a picture. */
@Composable
internal fun LessonThumb(lesson: Lesson) {
    val name = lesson.coverArt
    Box(Modifier.size(side).clip(RoundedCornerShape(16.dp)).clearAndSetSemantics { }) {
        when {
            name.isEmpty() -> TypeThumb(lesson)
            name.startsWith("iso_") -> PictureThumb(name)
            LessonPictures.isKitArt(name) ->
                FitImage(name, Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Palette.blueTint, Palette.mint)))
                    .padding(8.dp))
            else -> PictureThumb(name)
        }
    }
}

/** A quiet ground until the picture is there, and for as long as it cannot be fetched. */
@Composable
private fun PictureThumb(name: String) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { side.roundToPx() }
    var picture by remember(name) { mutableStateOf(LessonThumbs.ready(name)) }
    LaunchedEffect(name) { if (picture == null) picture = LessonThumbs.load(context, name, pixels) }
    val shown = picture
    if (shown == null) Box(Modifier.fillMaxSize().background(Palette.lip.copy(alpha = 0.6f)))
    else Image(shown, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
}

@Composable
private fun TypeThumb(lesson: Lesson) {
    val mark = with(LocalDensity.current) { 70.dp.toSp() }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Palette.brandBlue, Palette.blueDark)))) {
        Text("\u201C", style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = mark),
            color = Color.White.copy(alpha = 0.16f), modifier = Modifier.offset(4.dp, (-14).dp))
        FitImage(lesson.kindArt, Modifier.fillMaxSize().padding(14.dp))
    }
}
