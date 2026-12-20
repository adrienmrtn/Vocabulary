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

/**
 * The colours of `Theme.swift`, the 1.0.2 palette: white pages, teal for what
 * can be done, a deep teal for the main buttons, mint for soft fills, pink and
 * violet as accents. The older names are kept, as on iOS, so every screen
 * takes the new colours.
 */
object Palette {
    /** The ground of the pages: white since 1.0.2 (it was a cream). */
    val cream = Color.White
    val ink = Color(0xFF212121)
    /** The brand colour: Bovary's teal. */
    val brandBlue = Color(0xFF209D90)
    /** The soft fill that goes with the teal: mint. */
    val blueTint = Color(0xFFE3FAF7)
    val line = Color(0xFFE6ECEB)
    val muted = Color(0xFF6B737A)
    val teal = Color(0xFF209D90)
    val deepTeal = Color(0xFF015559)
    val mint = Color(0xFFE3FAF7)
    val accentPink = Color(0xFFFF5BAC)
    val violet = Color(0xFF7761F4)
    /** A quiet grey ground for round buttons and capsules. */
    val mist = Color(0xFFF1F5F4)
    val gold = Color(0xFFF2B01E)
    val deepBlue = Color(0xFF015559)
    val synonymText = Color(0xFF015559)
    val good = Color(0xFF1F8A5B)
    val bad = Color(0xFFD93A30)
    val markOff = Color(0xFF8A8390)
}

/**
 * The fonts bundled from `Bovary/Fonts` since 1.0.2: Roboto Slab for titles and
 * words, Roboto for the interface, Caveat Brush for the handwritten notes.
 * Letters a font lacks (Hebrew, Arabic, Japanese) come from the system font.
 */
object Fonts {
    val slab = FontFamily(
        Font(R.font.roboto_slab_medium, FontWeight.Medium),
        Font(R.font.roboto_slab_bold, FontWeight.Bold),
        Font(R.font.roboto_slab_extrabold, FontWeight.ExtraBold),
    )
    val roboto = FontFamily(
        Font(R.font.roboto_regular, FontWeight.Normal),
        Font(R.font.roboto_medium, FontWeight.Medium),
        Font(R.font.roboto_bold, FontWeight.Bold),
    )
    val hand = FontFamily(Font(R.font.caveat_brush, FontWeight.Normal))

    /** The name of the bold title font before 1.0.2, kept so every screen follows. */
    val alegreya = slab
}

/**
 * `Font.serif(size, weight:)` on iOS: Roboto Slab for titles and words. A
 * lighter weight is text to read, set in Roboto as on the 1.0.2 designs.
 */
fun serif(size: Number, bold: Boolean = true) = TextStyle(
    fontFamily = if (bold) Fonts.slab else Fonts.roboto,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.toFloat().sp,
)

/** `Font.slab(size, weight)` on iOS: Roboto Slab at a weight of its own (Medium, Bold or ExtraBold). */
fun slab(size: Number, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = Fonts.slab,
    fontWeight = when {
        weight >= FontWeight.ExtraBold -> FontWeight.ExtraBold
        weight >= FontWeight.SemiBold -> FontWeight.Bold
        else -> FontWeight.Medium
    },
    fontSize = size.toFloat().sp,
)

/** `Font.hand(size)` on iOS: Caveat Brush, the handwritten notes in the margins. */
fun hand(size: Number) = TextStyle(fontFamily = Fonts.hand, fontSize = size.toFloat().sp)

/** The interface font, Roboto (`Font.figtree` and `.system(size:weight:)` on iOS). */
fun sans(size: Number, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Fonts.roboto,
    fontSize = size.toFloat().sp,
    fontWeight = when {
        weight >= FontWeight.SemiBold -> FontWeight.Bold
        weight >= FontWeight.Medium -> FontWeight.Medium
        else -> FontWeight.Normal
    },
)

val TextUnitZero: TextUnit = 0.sp

/** The word-feed themes of `LibraryScreens.swift`. */
data class AppTheme(val name: String, val ground: Color, val text: Color) {
    companion object {
        val all = listOf(
            AppTheme("White", Color.White, Color(0xFF212121)),
            AppTheme("Night", Color(0xFF013F42), Color(0xFFE3FAF7)),
            AppTheme("Teal", Color(0xFF209D90), Color.White),
            AppTheme("Pink", Color(0xFFFF5BAC), Color.White),
            AppTheme("Purple", Color(0xFF7761F4), Color.White),
            AppTheme("Mustard", Color(0xFFFAB128), Color(0xFF212121)),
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
        "char_austen" to R.drawable.char_austen,
        "char_bovary" to R.drawable.char_bovary,
        "char_dickinson" to R.drawable.char_dickinson,
        "char_emma" to R.drawable.char_emma,
        "char_flaubert" to R.drawable.char_flaubert,
        "char_sand" to R.drawable.char_sand,
        "char_shelley" to R.drawable.char_shelley,
        "char_woolf" to R.drawable.char_woolf,
        "google_g" to R.drawable.google_g,
        "hero" to R.drawable.hero,
        "history" to R.drawable.history,
        "iso_appicon" to R.drawable.iso_appicon,
        "iso_business" to R.drawable.iso_business,
        "iso_character" to R.drawable.iso_character,
        "iso_collections" to R.drawable.iso_collections,
        "iso_debate" to R.drawable.iso_debate,
        "iso_emotions" to R.drawable.iso_emotions,
        "iso_favorites" to R.drawable.iso_favorites,
        "iso_history" to R.drawable.iso_history,
        "iso_level" to R.drawable.iso_level,
        "iso_flame" to R.drawable.iso_flame,
        "iso_premium" to R.drawable.iso_premium,
        "iso_unlock" to R.drawable.iso_unlock,
        "iso_star" to R.drawable.iso_star,
        "iso_bell" to R.drawable.iso_bell,
        "iso_literature" to R.drawable.iso_literature,
        "iso_nature" to R.drawable.iso_nature,
        "iso_perfection" to R.drawable.iso_perfection,
        "iso_persuasion" to R.drawable.iso_persuasion,
        "iso_reminders" to R.drawable.iso_reminders,
        "iso_rush" to R.drawable.iso_rush,
        "iso_science" to R.drawable.iso_science,
        "iso_shuffle" to R.drawable.iso_shuffle,
        "iso_society" to R.drawable.iso_society,
        "iso_sprint" to R.drawable.iso_sprint,
        "iso_themes" to R.drawable.iso_themes,
        "iso_travel" to R.drawable.iso_travel,
        "iso_voices" to R.drawable.iso_voices,
        "iso_widgets" to R.drawable.iso_widgets,
        "iso_words" to R.drawable.iso_words,
        "onb_book" to R.drawable.onb_book,
        "onb_bookmark" to R.drawable.onb_bookmark,
        "onb_lamp" to R.drawable.onb_lamp,
        "onb_letter" to R.drawable.onb_letter,
        "onb_library" to R.drawable.onb_library,
        "onb_test" to R.drawable.onb_test,
        "onb_typewriter" to R.drawable.onb_typewriter,
        "premium" to R.drawable.premium,
        "result" to R.drawable.result,
        "tile_topics" to R.drawable.tile_topics,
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
