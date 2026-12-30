package com.vikstudios.bovary.ui

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The colours of `Theme.swift`: white pages, the blue of the app's icon for
 * what can be done, warm greys for cards, a soft blue for fills, yellow and
 * pink as accents. The older names are kept, as on iOS, so every screen follows.
 */
object Palette {
    /** The ground of the pages. */
    val cream = Color.White
    val ink = Color(0xFF2D2C2B)
    /** The brand colour, the blue of the icon. */
    val brandBlue = Color(0xFF3259AE)
    /** The darker blue under a button, and for words set on a soft blue. */
    val blueDark = Color(0xFF22408A)
    /** The lightest fill that goes with the blue. */
    val blueTint = Color(0xFFEAEFFA)
    val line = Color(0xFFEFE8E3)
    /** The edge under a grey button. */
    val lip = Color(0xFFE4DAD4)
    val muted = Color(0xFF5C5753)
    val teal = brandBlue
    val deepTeal = brandBlue
    val mint = Color(0xFFDCE4F6)
    val accentPink = Color(0xFFFF5BAC)
    val violet = blueDark
    /** The warm grey of cards, rows and round buttons. */
    val mist = Color(0xFFF9F4F2)
    val gold = Color(0xFFFFB000)
    val deepBlue = blueDark
    val synonymText = blueDark
    val good = Color(0xFF1F8A5B)
    val bad = Color(0xFFD93A30)
    val markOff = Color(0xFF8A8390)
    /** The sky of the tab headers, its lighter clouds, the pink ones and the sun. */
    val skyBlue = Color(0xFF3A62B8)
    val skyLight = Color(0xFF6F8FD6)
    val cloud = Color(0xFFFFD3E4)
    val sunYellow = Color(0xFFFFB000)
    // The accents shared by counters, tiers and medals.
    val coral = Color(0xFFFF6800)
    val lagoon = Color(0xFF2BB3A3)
    val sky = Color(0xFF4FA3D9)
    val amber = Color(0xFFFFB000)
    val plum = Color(0xFF7B3F98)
}

/**
 * Figtree, bundled from `Bovary/Fonts`, for the languages in Latin letters.
 * The other scripts use the system font whole, so weights and sizes stay even
 * instead of each letter falling back on its own.
 */
object Fonts {
    private val figtree = FontFamily(
        Font(R.font.figtree_regular, FontWeight.Normal),
        Font(R.font.figtree_medium, FontWeight.Medium),
        Font(R.font.figtree_semibold, FontWeight.SemiBold),
        Font(R.font.figtree_bold, FontWeight.Bold),
    )

    val family: FontFamily get() = if (Translations.language.drawsOwnLetters) figtree else FontFamily.Default

    /** The shape of a character shared by Chinese and Japanese: the app's language, not the phone's. */
    val locales: LocaleList? get() = Translations.language.takeIf { it.isCJK }?.let { LocaleList(it.code) }
}

/** Letter spacing, except in a script whose letters join or are set square (`scriptTracking` on iOS). */
fun TextStyle.tracked(points: Number): TextStyle =
    if (Translations.language.allowsTracking) copy(letterSpacing = points.toFloat().sp) else this

/** Italics, except in a script that has none (`readingItalic` on iOS). */
fun TextStyle.readingItalic(): TextStyle =
    if (Translations.language.allowsItalic) copy(fontStyle = FontStyle.Italic) else this

/** `Font.serif(size, weight:)` on iOS: titles and words in semibold; a lighter weight is text to read. */
fun serif(size: Number, bold: Boolean = true) = TextStyle(
    fontFamily = Fonts.family,
    localeList = Fonts.locales,
    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    fontSize = size.toFloat().sp,
)

/** `Font.slab(size, weight)` on iOS: a title, one step lighter than asked, as Figtree reads heavier. */
fun slab(size: Number, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = Fonts.family,
    localeList = Fonts.locales,
    fontWeight = when {
        weight >= FontWeight.ExtraBold -> FontWeight.Bold
        weight >= FontWeight.SemiBold -> FontWeight.SemiBold
        else -> FontWeight.Medium
    },
    fontSize = size.toFloat().sp,
)

/** `Font.hand(size)` on iOS: once handwritten, now a quiet line, a little smaller. */
fun hand(size: Number) = TextStyle(
    fontFamily = Fonts.family,
    localeList = Fonts.locales,
    fontWeight = if (size.toFloat() >= 34f) FontWeight.SemiBold else FontWeight.Medium,
    fontSize = (size.toFloat() * 0.78f).sp,
)

/** The interface font. */
fun sans(size: Number, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Fonts.family,
    localeList = Fonts.locales,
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
    /** The white theme, the default: the brand's blues stand on it. */
    val isPlain: Boolean get() = name == "White"

    companion object {
        val all = listOf(
            AppTheme("White", Color.White, Color(0xFF2D2C2B)),
            AppTheme("Night", Color(0xFF22408A), Color(0xFFEAF2FF)),
            AppTheme("Teal", Color(0xFF209D90), Color.White),
            AppTheme("Pink", Color(0xFFFF5BAC), Color.White),
            AppTheme("Purple", Color(0xFF7761F4), Color.White),
            AppTheme("Mustard", Color(0xFFFAB128), Color(0xFF2D2C2B)),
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

    /** The end of something good: a stronger beat than `success`. */
    fun heavy() = perform(HapticFeedbackConstants.LONG_PRESS)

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

/** The pictures of the iOS asset catalogue, by their iOS name ("flag_pt_BR", "iso_flame"). */
object Images {
    private val ids = ConcurrentHashMap<String, Int>()

    /** The drawable of this name, or null when the app ships none. */
    fun find(name: String): Int? {
        val context = Catalog.appContext ?: return null
        return ids.getOrPut(name) {
            // Kept in release builds by the generated res/raw/keep.xml.
            @Suppress("DiscouragedApi")
            context.resources.getIdentifier(name.lowercase(Locale.ROOT).replace('-', '_'), "drawable", context.packageName)
        }.takeIf { it != 0 }
    }

    fun res(name: String): Int = find(name) ?: R.drawable.iso_themes
}
