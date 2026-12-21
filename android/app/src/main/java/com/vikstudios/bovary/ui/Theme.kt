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
 * The colours of `Theme.swift`: white pages, a bright blue for what can be
 * done, warm greys for cards, a soft blue for fills, yellow and pink as
 * accents. The older names are kept, as on iOS, so every screen follows.
 */
object Palette {
    /** The ground of the pages. */
    val cream = Color.White
    val ink = Color(0xFF2D2C2B)
    /** The brand colour. */
    val brandBlue = Color(0xFF0061EF)
    /** The darker blue under a button, and for words set on a soft blue. */
    val blueDark = Color(0xFF0045B5)
    /** The lightest fill that goes with the blue. */
    val blueTint = Color(0xFFEAF2FF)
    val line = Color(0xFFEFE8E3)
    /** The edge under a grey button. */
    val lip = Color(0xFFE4DAD4)
    val muted = Color(0xFF5C5753)
    val teal = Color(0xFF0061EF)
    val deepTeal = Color(0xFF0061EF)
    val mint = Color(0xFFDCEBFF)
    val accentPink = Color(0xFFFF5BAC)
    val violet = Color(0xFF0045B5)
    /** The warm grey of cards, rows and round buttons. */
    val mist = Color(0xFFF9F4F2)
    val gold = Color(0xFFFFB000)
    val deepBlue = Color(0xFF0045B5)
    val synonymText = Color(0xFF0045B5)
    val good = Color(0xFF1F8A5B)
    val bad = Color(0xFFD93A30)
    val markOff = Color(0xFF8A8390)
    /** The sky of the tab headers, its lighter clouds, the pink ones and the sun. */
    val skyBlue = Color(0xFF0B74E5)
    val skyLight = Color(0xFF4D9DF2)
    val cloud = Color(0xFFFFD3E4)
    val sunYellow = Color(0xFFFFB000)
}

/**
 * Figtree, bundled from `Bovary/Fonts`, for everything. Letters it lacks
 * (Greek, Cyrillic, Hebrew, Arabic, Japanese) come from the system font. The
 * older names are kept so every screen follows.
 */
object Fonts {
    val figtree = FontFamily(
        Font(R.font.figtree_regular, FontWeight.Normal),
        Font(R.font.figtree_medium, FontWeight.Medium),
        Font(R.font.figtree_semibold, FontWeight.SemiBold),
        Font(R.font.figtree_bold, FontWeight.Bold),
    )
    val slab = figtree
    val roboto = figtree
    val hand = figtree
    val alegreya = figtree
}

/** `Font.serif(size, weight:)` on iOS: titles and words in semibold; a lighter weight is text to read. */
fun serif(size: Number, bold: Boolean = true) = TextStyle(
    fontFamily = Fonts.figtree,
    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    fontSize = size.toFloat().sp,
)

/** `Font.slab(size, weight)` on iOS: a title, one step lighter than asked, as Figtree reads heavier. */
fun slab(size: Number, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = Fonts.figtree,
    fontWeight = when {
        weight >= FontWeight.ExtraBold -> FontWeight.Bold
        weight >= FontWeight.SemiBold -> FontWeight.SemiBold
        else -> FontWeight.Medium
    },
    fontSize = size.toFloat().sp,
)

/** `Font.hand(size)` on iOS: once handwritten, now a smaller semibold line. */
fun hand(size: Number) = TextStyle(fontFamily = Fonts.figtree, fontWeight = FontWeight.SemiBold,
    fontSize = (size.toFloat() * 0.78f).sp)

/** The interface font. */
fun sans(size: Number, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Fonts.figtree,
    fontSize = size.toFloat().sp,
    fontWeight = when {
        weight >= FontWeight.Bold -> FontWeight.Bold
        weight >= FontWeight.SemiBold -> FontWeight.SemiBold
        weight >= FontWeight.Medium -> FontWeight.Medium
        else -> FontWeight.Normal
    },
)

val TextUnitZero: TextUnit = 0.sp

/** The word-feed themes of `LibraryScreens.swift`. */
data class AppTheme(val name: String, val ground: Color, val text: Color) {
    companion object {
        val all = listOf(
            AppTheme("White", Color.White, Color(0xFF2D2C2B)),
            AppTheme("Night", Color(0xFF1B2350), Color(0xFFEAF2FF)),
            AppTheme("Teal", Color(0xFF0061EF), Color.White),
            AppTheme("Pink", Color(0xFFFF5BAC), Color.White),
            AppTheme("Purple", Color(0xFF0045B5), Color.White),
            AppTheme("Mustard", Color(0xFFFFB000), Color(0xFF2D2C2B)),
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
        "art_exam" to R.drawable.art_exam,
        "art_gift" to R.drawable.art_gift,
        "art_hero" to R.drawable.art_hero,
        "art_lectern" to R.drawable.art_lectern,
        "art_premium" to R.drawable.art_premium,
        "cut_king" to R.drawable.cut_king,
        "cut_lincoln" to R.drawable.cut_lincoln,
        "cut_truth" to R.drawable.cut_truth,
        "char_austen" to R.drawable.char_austen,
        "char_bovary" to R.drawable.char_bovary,
        "char_dickinson" to R.drawable.char_dickinson,
        "char_emma" to R.drawable.char_emma,
        "char_flaubert" to R.drawable.char_flaubert,
        "char_sand" to R.drawable.char_sand,
        "char_shelley" to R.drawable.char_shelley,
        "char_woolf" to R.drawable.char_woolf,
        "google_g" to R.drawable.google_g,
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
    )

    fun res(name: String): Int = byName[name] ?: R.drawable.iso_themes
}
