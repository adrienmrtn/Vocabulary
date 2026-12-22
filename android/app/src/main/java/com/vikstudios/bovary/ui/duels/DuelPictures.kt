package com.vikstudios.bovary.ui.duels

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.duels.duelScope
import com.vikstudios.bovary.ui.lessons.LessonPictures
import com.vikstudios.bovary.ui.lessons.rememberLessonPainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** The pictures of the questions: a lesson's ("asset:lesson_hugo"), or one from the web. */
object DuelPictures {
    private const val ASSET = "asset:"
    private val memory = LruCache<String, ImageBitmap>(12)

    /** "asset:lesson_hugo" gives "lesson_hugo"; null for an address of the web. */
    fun assetName(url: String): String? = url.takeIf { it.startsWith(ASSET) }?.removePrefix(ASSET)?.takeIf { it.isNotEmpty() }

    fun ready(url: String): ImageBitmap? = memory.get(url)

    suspend fun load(url: String): ImageBitmap? {
        memory.get(url)?.let { return it }
        if (!url.startsWith("https://")) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                try {
                    if (connection.responseCode != 200) return@runCatching null
                    connection.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }?.also { memory.put(url, it) }
    }

    /** Fetches a game's pictures while the opponent is introduced, so none is waited for. */
    fun prefetch(urls: List<String>) {
        LessonPictures.prefetch(urls.mapNotNull(::assetName))
        val remote = urls.distinct().filter { assetName(it) == null }
        if (remote.isNotEmpty()) duelScope.launch { remote.forEach { load(it) } }
    }
}

@Composable
private fun rememberRemotePainter(url: String): Painter? {
    var bitmap by remember(url) { mutableStateOf(DuelPictures.ready(url)) }
    LaunchedEffect(url) { if (bitmap == null) bitmap = DuelPictures.load(url) }
    return bitmap?.let { shown -> remember(shown) { BitmapPainter(shown) } }
}

/** A question's picture, whole and at its own proportions, with round corners and no ground behind it. */
@Composable
fun DuelQuestionPicture(url: String?, modifier: Modifier = Modifier) {
    Box(modifier, Alignment.Center) {
        if (url == null) return@Box
        val name = DuelPictures.assetName(url)
        val painter = (if (name != null) rememberLessonPainter(name) else rememberRemotePainter(url)) ?: return@Box
        val size = painter.intrinsicSize
        val shape = if (size != Size.Unspecified && size.width > 0 && size.height > 0) Modifier.aspectRatio(size.width / size.height) else Modifier
        Image(painter, null, shape.clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
    }
}
