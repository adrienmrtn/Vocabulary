package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.data.Word
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.sans
import java.time.LocalTime

/**
 * The pictures and colours of the home feed's pages (`FeedArt.swift`): every
 * page that is not a small quiz gets a drawing, picked from what it is about,
 * the same one every time for the same page.
 */
object FeedArt {
    /** The kit drawings that suit any word. */
    private val generic = listOf("obj_openbook", "obj_quill", "obj_books", "obj_lorgnette",
        "obj_magnifier", "obj_rose", "obj_letter", "obj_idea")

    /** The topics that have a drawing of their own in the kit. */
    private val topics = setOf("character", "society", "literature", "debate", "emotions",
        "business", "persuasion", "science", "nature", "travel", "history")

    private val green = Color(0xFFDDF3EE)
    private val yellow = Color(0xFFFFF0D2)
    private val pink = Palette.cloud.copy(alpha = 0.55f)

    /** A stable number for a text, the same on every launch and on iOS. */
    fun seed(text: String): Int =
        text.codePoints().toArray().fold(0) { value, code -> ((value.toLong() * 31 + code) and 0x7FFFFFFF).toInt() }

    /** The drawing of a word: that of its first topic, else one of the kit's objects. */
    fun art(word: Word): String =
        word.topics.orEmpty().firstOrNull { it in topics }?.let { "iso_$it" } ?: generic[seed(word.text) % generic.size]

    /** A soft ground for a page, picked from the word's topic. */
    fun tint(word: Word): Color = when (word.topics.orEmpty().firstOrNull()) {
        "emotions", "character" -> pink
        "nature", "travel" -> green
        "business", "persuasion", "debate" -> yellow
        "science" -> Color(0xFFE3EEFB)
        else -> Palette.blueTint
    }

    /** The ground of an expression's drawing, by its theme. */
    fun tint(theme: String): Color = listOf(Palette.blueTint, green, yellow, pink)[seed(theme) % 4]
}

/** A drawing of the kit on a rounded, softly coloured ground. */
@Composable
fun FeedArtTile(art: String, modifier: Modifier = Modifier, tint: Color = Palette.blueTint, size: Dp = 112.dp) {
    Box(modifier.size(size).background(tint, RoundedCornerShape(size * 0.28f)).padding(size * 0.14f)) {
        FitImage(art, Modifier.fillMaxSize())
    }
}

/** Bovary says something, her drawing and a speech bubble, on a feed page. The text is already translated. */
@Composable
fun BovaryNote(text: String, modifier: Modifier = Modifier, pose: String = "wave", dark: Boolean = false) {
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        FitImage("mascot_$pose", Modifier.size(46.dp))
        Text(text, style = sans(14, FontWeight.SemiBold), color = if (dark) Color.White else Palette.ink, maxLines = 3,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                .background(if (dark) Color.White.copy(alpha = 0.14f) else Color.White, shape)
                .border(1.5.dp, if (dark) Color.Transparent else Palette.line, shape)
                .padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

/** What Bovary says on the feed: a greeting on the first page, then now and then a nudge, the same for the same word. */
object BovaryLines {
    fun greeting(name: String): String {
        val hello = if (LocalTime.now().hour < 18) tr("Good morning") else tr("Good evening")
        return if (name.isEmpty()) tr("%@! Here is your word of the day.", hello)
        else tr("%@, %@! Here is your word of the day.", hello, name)
    }

    private val nudges = listOf(
        "Try to slip this one into a sentence today.",
        "Say it out loud: a word heard is a word kept.",
        "Tap its story: that's where it sticks.",
        "Save it if you want to see it again.",
    )

    /** A nudge on about one word page in five, else nothing. */
    fun nudge(key: String): String? {
        val seed = FeedArt.seed(key)
        return if (seed % 5 == 0) tr(nudges[(seed / 5) % nudges.size]) else null
    }
}
