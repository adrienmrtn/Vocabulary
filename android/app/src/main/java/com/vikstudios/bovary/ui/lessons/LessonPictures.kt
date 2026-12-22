package com.vikstudios.bovary.ui.lessons

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.ui.Images
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.FitImage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.put

/**
 * Where the pictures of the lessons come from, as on iOS
 * (`LessonPictures.swift`). A picture shipped with the app is read from the
 * app; any other is fetched once from the storage, kept on the device, and
 * read from there afterwards.
 */
object LessonPictures {
    private const val BASE = "https://ybufanypeamzxnsqsvzf.supabase.co/storage/v1/object/public/lessons/"

    /** The pictures in memory, up to an eighth of what the app may use. */
    private val memory = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4 / 1024
    }
    private val fetching = ConcurrentHashMap<String, Mutex>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** A name is a file name of ours: letters, digits, "_" and "-", nothing that walks a path. */
    private fun safe(name: String): Boolean =
        name.isNotEmpty() && name.all { (it in 'a'..'z') || (it in 'A'..'Z') || (it in '0'..'9') || it == '_' || it == '-' }

    private fun folder(context: Context): File = File(context.cacheDir, "LessonPictures").apply { mkdirs() }

    private fun file(context: Context, name: String): File = File(folder(context), "$name.jpg")

    /** The drawable shipped with the app under this name, if any. */
    fun resource(name: String): Int? = if (safe(name)) Images.find(name) else null

    /** A drawing of Bovary's kit (a scene, an object, Emma), shown whole on a soft ground. */
    fun isKitArt(name: String): Boolean = name.startsWith("scene_") || name.startsWith("obj_") || name.startsWith("mascot_")

    /** The picture is on the device: shipped, in memory, or already fetched. */
    fun has(context: Context, name: String): Boolean =
        safe(name) && (resource(name) != null || memory.get(name) != null || file(context, name).exists())

    /** A fetched picture that is already in memory, without waiting. */
    fun ready(name: String): ImageBitmap? = if (safe(name)) memory.get(name) else null

    private fun decode(file: File): ImageBitmap? = runCatching {
        // Never more than the screen needs: a picture twice as large is read at half its size.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()

    /** The picture, fetched and kept if the device does not have it yet. Null for a shipped one: see `resource`. */
    suspend fun load(context: Context, name: String): ImageBitmap? {
        if (!safe(name)) return null
        memory.get(name)?.let { return it }
        val app = context.applicationContext
        return withContext(Dispatchers.IO) {
            // One fetch per picture, however many places ask for it.
            fetching.getOrPut(name) { Mutex() }.withLock {
                memory.get(name)?.let { return@withLock it }
                val kept = file(app, name)
                if (!kept.exists()) {
                    runCatching {
                        val connection = URL("$BASE$name.jpg").openConnection() as HttpURLConnection
                        connection.connectTimeout = 15_000
                        connection.readTimeout = 30_000
                        try {
                            if (connection.responseCode == 200) {
                                val bytes = connection.inputStream.use { it.readBytes() }
                                // Written beside, then moved: a picture cut short is never read.
                                val part = File(folder(app), "$name.part")
                                part.writeBytes(bytes)
                                if (!part.renameTo(kept)) part.delete()
                            }
                        } finally {
                            connection.disconnect()
                        }
                    }
                }
                val image = if (kept.exists()) decode(kept) else null
                if (image != null) memory.put(name, image) else kept.delete()
                image
            }
        }
    }

    /** Fetches pictures ahead of the moment they are shown, so none is waited for. */
    fun prefetch(names: List<String>) {
        val context = Catalog.appContext ?: return
        val missing = names.distinct().filter { safe(it) && resource(it) == null && memory.get(it) == null }
        for (name in missing) scope.launch { load(context, name) }
    }

    /** Fetches the pictures of a lesson ahead, so they are there when it is read. */
    fun prepare(lesson: Lesson) {
        val context = Catalog.appContext ?: return
        // On the device is enough: they are read into memory when the lesson shows them.
        val names = lesson.steps.mapNotNull { it.asset }.distinct().filter { !has(context, it) }
        if (names.isEmpty()) return
        scope.launch { for (name in names) load(context, name) }
    }
}

/** The painter of a lesson's picture, or null while it is on its way. */
@Composable
fun rememberLessonPainter(name: String): Painter? {
    val context = LocalContext.current
    val id = remember(name) { LessonPictures.resource(name) }
    if (id != null) return painterResource(id)
    var bitmap by remember(name) { mutableStateOf(LessonPictures.ready(name)) }
    LaunchedEffect(name) {
        if (bitmap == null) bitmap = LessonPictures.load(context, name)
    }
    val shown = bitmap ?: return null
    return remember(shown) { BitmapPainter(shown) }
}

/**
 * A picture of a lesson: there at once when the device has it, otherwise a
 * quiet ground until it arrives. It fills the frame it is given.
 */
@Composable
fun LessonPicture(name: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop,
                  ground: Color = Palette.mist) {
    val painter = rememberLessonPainter(name)
    if (painter != null) {
        Image(painter, contentDescription = null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(ground))
    }
}

/**
 * A picture shown whole, with round corners, as wide as the page allows and
 * never taller than `maxHeight`: the pictures inside a lesson. A drawing of
 * the kit stands on the mist of the blue.
 */
@Composable
fun LessonFigure(name: String, description: String, modifier: Modifier = Modifier, maxHeight: Dp = 440.dp) {
    val shape = RoundedCornerShape(20.dp)
    val label = if (description.isEmpty()) Modifier else Modifier.semantics {
        contentDescription = description
        role = Role.Image
    }
    if (LessonPictures.isKitArt(name)) {
        FitImage(name, modifier.fillMaxWidth().heightIn(max = 288.dp).background(Palette.blueTint, shape).then(label).padding(24.dp))
        return
    }
    val painter = rememberLessonPainter(name)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = painter?.intrinsicSize?.takeIf { it != Size.Unspecified }
        if (painter == null || size == null || !(size.width > 0f) || !(size.height > 0f)) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(shape).background(Palette.mist))
        } else {
            val ratio = size.width / size.height
            val width = minOf(maxWidth, maxHeight * ratio)
            Image(painter, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(width, width / ratio).clip(shape).then(label))
        }
    }
}
