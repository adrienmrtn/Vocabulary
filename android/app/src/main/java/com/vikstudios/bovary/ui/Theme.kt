package com.vikstudios.bovary.ui

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import java.lang.ref.WeakReference
import java.util.Locale

/** The colours of `Theme.swift`. */
object Palette {
    val cream = Color(0xFFFFF8F4)
    val ink = Color(0xFF1B1A2E)
    val brandBlue = Color(0xFF0A5CFF)
    val blueTint = Color(0xFFE3ECFF)
    val line = Color(0xFFEADFD8)
    val muted = Color(0xFF5F5868)
    val gold = Color(0xFFF2B01E)
    val deepBlue = Color(0xFF0738B8)
    val synonymText = Color(0xFF0A3FB3)
    val good = Color(0xFF1F8A5B)
    val bad = Color(0xFFD93A30)
    val markOff = Color(0xFF8A8390)
}

/** Alegreya, bundled from `Bovary/Fonts`: bold for titles and words, medium for anything lighter. */
object Fonts {
    val alegreya = FontFamily(
        Font(R.font.alegreya_bold, FontWeight.Bold),
        Font(R.font.alegreya_medium, FontWeight.Medium),
    )
}

/** `Font.serif(size, weight:)` on iOS. */
fun serif(size: Int, bold: Boolean = true) = TextStyle(
    fontFamily = Fonts.alegreya,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
    fontSize = size.sp,
)

/** The system font, as `.system(size:weight:)` on iOS. */
fun sans(size: Number, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size.toFloat().sp,
    fontWeight = weight,
)

val TextUnitZero: TextUnit = 0.sp

/** The word-feed themes of `LibraryScreens.swift`. */
data class AppTheme(val name: String, val ground: Color, val text: Color) {
    companion object {
        val all = listOf(
            AppTheme("Cream", Color(0xFFFFF8F4), Color(0xFF1B1A2E)),
            AppTheme("Night", Color(0xFF1B1A2E), Color(0xFFFFF8F4)),
            AppTheme("Blue", Color(0xFF0A5CFF), Color.White),
            AppTheme("Coral", Color(0xFFF54B40), Color.White),
            AppTheme("Teal", Color(0xFF145E61), Color(0xFFE4F06A)),
            AppTheme("Purple", Color(0xFF762C89), Color(0xFFFFD84A)),
        )

        fun at(index: Int) = all[index.coerceIn(0, all.size - 1)]
    }
}

/**
 * One place for every haptic, so each page change and choice feels the same.
 * The view is the activity's: set once it is created.
 */
object Haptics {
    private var view: WeakReference<View>? = null

    fun attach(view: View) {
        this.view = WeakReference(view)
    }

    private fun perform(constant: Int) {
        view?.get()?.performHapticFeedback(constant)
    }

    fun tap() = perform(HapticFeedbackConstants.KEYBOARD_TAP)

    fun page() = perform(HapticFeedbackConstants.CONTEXT_CLICK)

    fun select() = perform(HapticFeedbackConstants.CLOCK_TICK)

    fun success() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY
    )

    fun error() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
        else HapticFeedbackConstants.LONG_PRESS
    )
}

/** Speaks a word with the voice chosen in onboarding or Profile. */
object Speaker {
    const val VOICE_KEY = "voiceLanguage"

    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: Pair<String, String>? = null

    fun init(context: Context) {
        if (engine != null) return
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            waiting?.let { (text, voice) -> speak(text, voice) }
            waiting = null
        }
    }

    /** The voice to use: the one saved for the language learned, or its default. */
    fun currentVoice(): String {
        val current = Translations.language
        val saved = Prefs.string(VOICE_KEY)
        return if (saved?.startsWith(current.code) == true) saved else current.defaultVoice
    }

    fun say(text: String, voice: String? = null) {
        val chosen = voice ?: currentVoice()
        if (!ready) {
            waiting = text to chosen
            return
        }
        speak(text, chosen)
    }

    private fun speak(text: String, voice: String) {
        val tts = engine ?: return
        tts.language = Locale.forLanguageTag(voice)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
    }
}

/** The pictures of the iOS asset catalogue, by their iOS name. */
object Images {
    private val byName = mapOf(
        "ch_perfection" to R.drawable.ch_perfection,
        "ch_rush" to R.drawable.ch_rush,
        "ch_sprint" to R.drawable.ch_sprint,
        "char_austen" to R.drawable.char_austen,
        "char_dickinson" to R.drawable.char_dickinson,
        "char_emma" to R.drawable.char_emma,
        "char_flaubert" to R.drawable.char_flaubert,
        "char_sand" to R.drawable.char_sand,
        "char_shelley" to R.drawable.char_shelley,
        "char_woolf" to R.drawable.char_woolf,
        "google_g" to R.drawable.google_g,
        "hero" to R.drawable.hero,
        "history" to R.drawable.history,
        "level" to R.drawable.level,
        "onb_book" to R.drawable.onb_book,
        "onb_bookmark" to R.drawable.onb_bookmark,
        "onb_lamp" to R.drawable.onb_lamp,
        "onb_letter" to R.drawable.onb_letter,
        "onb_library" to R.drawable.onb_library,
        "onb_test" to R.drawable.onb_test,
        "onb_typewriter" to R.drawable.onb_typewriter,
        "premium" to R.drawable.premium,
        "result" to R.drawable.result,
        "tile_reminders" to R.drawable.tile_reminders,
        "tile_themes" to R.drawable.tile_themes,
        "tile_topics" to R.drawable.tile_topics,
        "tile_voices" to R.drawable.tile_voices,
        "topic_business" to R.drawable.topic_business,
        "topic_debate" to R.drawable.topic_debate,
        "topic_emotions" to R.drawable.topic_emotions,
        "topic_literature" to R.drawable.topic_literature,
        "topic_nature" to R.drawable.topic_nature,
        "topic_persuasion" to R.drawable.topic_persuasion,
        "topic_science" to R.drawable.topic_science,
        "topic_travel" to R.drawable.topic_travel,
    )

    fun res(name: String): Int = byName[name] ?: R.drawable.tile_topics
}
