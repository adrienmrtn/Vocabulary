package com.vikstudios.bovary.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.NumberFormat
import java.util.Locale

/**
 * The languages the app teaches. One choice sets the word catalogue and the
 * interface together: a member who learns French words reads the app in French.
 * Chosen in the app, whatever the phone's language.
 */
enum class AppLanguage(
    val code: String,
    /** The language's own name, never translated. */
    val displayName: String,
    val flag: String,
    /** The voice used until the member picks one. */
    val defaultVoice: String,
) {
    ENGLISH("en", "English", "🇬🇧", "en-US"),
    FRENCH("fr", "Français", "🇫🇷", "fr-FR"),
    SPANISH("es", "Español", "🇪🇸", "es-ES"),
    /** Latin America's own Spanish, shown with Mexico's flag, the largest of its countries. */
    SPANISH_LATAM("es-419", "Español (Latinoamérica)", "🇲🇽", "es-MX"),
    ITALIAN("it", "Italiano", "🇮🇹", "it-IT"),
    GERMAN("de", "Deutsch", "🇩🇪", "de-DE"),
    PORTUGUESE_BRAZIL("pt-BR", "Português (Brasil)", "🇧🇷", "pt-BR"),
    PORTUGUESE_PORTUGAL("pt-PT", "Português (Portugal)", "🇵🇹", "pt-PT"),
    DUTCH("nl", "Nederlands", "🇳🇱", "nl-NL"),
    SWEDISH("sv", "Svenska", "🇸🇪", "sv-SE"),
    DANISH("da", "Dansk", "🇩🇰", "da-DK"),
    NORWEGIAN("nb", "Norsk", "🇳🇴", "nb-NO"),
    FINNISH("fi", "Suomi", "🇫🇮", "fi-FI"),
    ESTONIAN("et", "Eesti", "🇪🇪", "et-EE"),
    LATVIAN("lv", "Latviešu", "🇱🇻", "lv-LV"),
    LITHUANIAN("lt", "Lietuvių", "🇱🇹", "lt-LT"),
    POLISH("pl", "Polski", "🇵🇱", "pl-PL"),
    CZECH("cs", "Čeština", "🇨🇿", "cs-CZ"),
    SLOVAK("sk", "Slovenčina", "🇸🇰", "sk-SK"),
    SLOVENIAN("sl", "Slovenščina", "🇸🇮", "sl-SI"),
    CROATIAN("hr", "Hrvatski", "🇭🇷", "hr-HR"),
    BULGARIAN("bg", "Български", "🇧🇬", "bg-BG"),
    HUNGARIAN("hu", "Magyar", "🇭🇺", "hu-HU"),
    ROMANIAN("ro", "Română", "🇷🇴", "ro-RO"),
    GREEK("el", "Ελληνικά", "🇬🇷", "el-GR"),
    RUSSIAN("ru", "Русский", "🇷🇺", "ru-RU"),
    TURKISH("tr", "Türkçe", "🇹🇷", "tr-TR"),
    ARABIC("ar", "العربية", "🇸🇦", "ar-SA"),
    HEBREW("he", "עברית", "🇮🇱", "he-IL"),
    JAPANESE("ja", "日本語", "🇯🇵", "ja-JP"),
    CHINESE("zh-Hans", "简体中文", "🇨🇳", "zh-CN"),
    /** Taiwan's and Hong Kong's characters: no country's flag. */
    CHINESE_TRADITIONAL("zh-Hant", "繁體中文", "🌏", "zh-TW"),
    KOREAN("ko", "한국어", "🇰🇷", "ko-KR");

    /** The round flag drawn for the language: see `Images.res`. */
    val flagImage: String get() = "flag_" + code.replace('-', '_')

    /** Arabic and Hebrew are laid out from right to left. */
    val isRightToLeft: Boolean get() = this == ARABIC || this == HEBREW

    /** Square characters, set without capitals, italics or letter spacing. */
    val isCJK: Boolean get() = isUnspaced || this == KOREAN

    /** Chinese and Japanese put no space between words. */
    val isUnspaced: Boolean get() = this == JAPANESE || this == CHINESE || this == CHINESE_TRADITIONAL

    /** Figtree only draws Latin letters. */
    val drawsOwnLetters: Boolean
        get() = when (this) {
            GREEK, RUSSIAN, BULGARIAN, HEBREW, ARABIC, JAPANESE, CHINESE, CHINESE_TRADITIONAL, KOREAN -> false
            else -> true
        }

    /** Arabic letters join: spacing them out breaks the words. */
    val allowsTracking: Boolean get() = this != ARABIC && !isCJK

    val allowsItalic: Boolean get() = !isRightToLeft && !isCJK

    /**
     * The language a variant borrows from where it has nothing of its own
     * (names of the leagues, duel texts): Spain's Spanish for Latin America's.
     */
    val base: String get() = if (this == SPANISH_LATAM) "es" else code

    /** For dates, numbers and prices in the app's language. */
    val locale: Locale get() = Locale.forLanguageTag(code)

    companion object {
        fun fromCode(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }

        /** The countries whose Spanish is Latin America's (and the United States'). */
        private val latinAmericanRegions = setOf("419", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO",
            "HN", "PY", "SV", "NI", "CR", "PA", "UY", "PR", "US")

        /** The script when it is given, the country otherwise: "zh-Hant-TW", "zh-HK"… */
        private fun isTraditionalChinese(locale: Locale): Boolean = when (locale.script) {
            "Hant" -> true
            "Hans" -> false
            else -> locale.country in setOf("TW", "HK", "MO")
        }

        /** What the device is set to, when the app teaches that language. */
        fun device(locale: Locale = Locale.getDefault()): AppLanguage {
            val language = locale.language
            val country = locale.country
            return when {
                language == "pt" -> if (country == "PT") PORTUGUESE_PORTUGAL else PORTUGUESE_BRAZIL
                language == "no" || language == "nn" || language == "nb" -> NORWEGIAN
                language == "iw" || language == "he" -> HEBREW
                language == "zh" -> if (isTraditionalChinese(locale)) CHINESE_TRADITIONAL else CHINESE
                language == "es" -> if (country in latinAmericanRegions) SPANISH_LATAM else SPANISH
                else -> fromCode(language) ?: ENGLISH
            }
        }
    }
}

/**
 * The interface texts. The code is written in English; every other language
 * has a file `strings_<code>.json` (the iOS app's own) that maps each English
 * text to its translation. A text with no translation is shown in English.
 */
object Translations {
    const val STORAGE_KEY = "appLanguage"

    private var loader: (AppLanguage) -> Map<String, String> = { emptyMap() }

    // Compose state: a screen that reads a text is redrawn when the language changes.
    var language by mutableStateOf(AppLanguage.ENGLISH)
        private set
    private var table by mutableStateOf<Map<String, String>>(emptyMap())

    fun init(context: Context) {
        val assets = context.applicationContext.assets
        loader = { language ->
            if (language == AppLanguage.ENGLISH) {
                emptyMap()
            } else {
                runCatching {
                    val text = assets.open("strings_${language.code}.json").bufferedReader().use { it.readText() }
                    parse(text)
                }.getOrDefault(emptyMap())
            }
        }
        load(AppLanguage.fromCode(Prefs.string(STORAGE_KEY)) ?: AppLanguage.device())
    }

    fun load(new: AppLanguage) {
        language = new
        table = loader(new)
    }

    /** For tests: use this table without reading the assets. */
    fun use(language: AppLanguage, table: Map<String, String>) {
        this.language = language
        this.table = table
    }

    fun text(key: String): String = table[key] ?: key

    fun parse(json: String): Map<String, String> =
        Json.parseToJsonElement(json).let { it as JsonObject }.mapValues { it.value.jsonPrimitive.content }
}

/** The text in the member's language. */
fun tr(key: String): String = Translations.text(key)

/**
 * The same, for a text with values in it: each "%@" takes the next value, and
 * "%%" is a percent sign. Some keys are written with French marks, « %@ »: a
 * translation brings its own, and where the key itself is shown (English)
 * they become the language's.
 */
fun tr(key: String, vararg values: String): String {
    var text = Translations.text(key)
    if (text == key && "\u00AB " in key) {
        val (open, close) = Quotes.marks
        text = text.replace("\u00AB ", open).replace(" \u00BB", close)
    }
    return fillTemplate(text, values.toList())
}

/** A translated text in capitals, as the language writes them (Turkish İ, Greek without accents). */
fun trCapitals(key: String): String = tr(key).capitals()

fun String.capitals(): String = uppercase(Translations.language.locale)

/** A whole number as the app's language writes it: "1 240", "1,240". */
fun Int.localized(): String = NumberFormat.getIntegerInstance(Translations.language.locale).format(this)

/**
 * A pronunciation between slashes, kept left to right inside Arabic or Hebrew
 * text so the slashes stay around it.
 */
fun ipaText(pronunciation: String): String =
    // Taiwan's own signs (zhuyin) take no slashes.
    if (Translations.language == AppLanguage.CHINESE_TRADITIONAL) pronunciation else "\u2066/$pronunciation/\u2069"

/** Quotation marks as each language writes them. */
object Quotes {
    val marks: Pair<String, String>
        get() = when (Translations.language) {
            AppLanguage.FRENCH -> "\u00AB\u00A0" to "\u00A0\u00BB"
            AppLanguage.ENGLISH, AppLanguage.PORTUGUESE_BRAZIL, AppLanguage.TURKISH, AppLanguage.CHINESE,
            AppLanguage.KOREAN, AppLanguage.SPANISH_LATAM -> "\u201C" to "\u201D"
            AppLanguage.GERMAN, AppLanguage.CZECH, AppLanguage.SLOVAK, AppLanguage.SLOVENIAN,
            AppLanguage.CROATIAN, AppLanguage.LITHUANIAN, AppLanguage.BULGARIAN -> "\u201E" to "\u201C"
            AppLanguage.DANISH -> "\u00BB" to "\u00AB"
            AppLanguage.ESTONIAN, AppLanguage.LATVIAN, AppLanguage.POLISH, AppLanguage.ROMANIAN, AppLanguage.HUNGARIAN, AppLanguage.DUTCH -> "\u201E" to "\u201D"
            AppLanguage.SWEDISH, AppLanguage.FINNISH -> "\u201D" to "\u201D"
            AppLanguage.SPANISH, AppLanguage.ITALIAN, AppLanguage.PORTUGUESE_PORTUGAL, AppLanguage.NORWEGIAN,
            AppLanguage.RUSSIAN, AppLanguage.GREEK, AppLanguage.ARABIC -> "\u00AB" to "\u00BB"
            AppLanguage.HEBREW -> "\"" to "\""
            AppLanguage.JAPANESE, AppLanguage.CHINESE_TRADITIONAL -> "\u300C" to "\u300D"
        }

    /** The text between the marks of the member's language. */
    fun wrap(text: String): String = marks.first + "\u2060" + text + "\u2060" + marks.second

    /** The same, unless the text already carries marks of its own. */
    fun ensure(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return text
        return if (trimmed.first() in "\"\u00AB\u00BB\u201C\u201D\u201E\u300C\u2018") trimmed else wrap(trimmed)
    }
}

/**
 * Swift's `String(format:)` for the only forms the texts use: "%@" in order,
 * "%1$@" by position, and "%%".
 */
fun fillTemplate(template: String, values: List<String>): String {
    val out = StringBuilder()
    var next = 0
    var index = 0
    while (index < template.length) {
        val char = template[index]
        if (char != '%' || index + 1 >= template.length) {
            out.append(char)
            index++
            continue
        }
        val following = template[index + 1]
        when {
            following == '%' -> {
                out.append('%')
                index += 2
            }
            following == '@' -> {
                out.append(values.getOrElse(next) { "" })
                next++
                index += 2
            }
            following.isDigit() -> {
                val dollar = template.indexOf("$@", index + 1)
                val number = if (dollar > 0) template.substring(index + 1, dollar).toIntOrNull() else null
                if (number != null) {
                    out.append(values.getOrElse(number - 1) { "" })
                    index = dollar + 2
                } else {
                    out.append(char)
                    index++
                }
            }
            else -> {
                out.append(char)
                index++
            }
        }
    }
    return out.toString()
}

/** The member's choice of language, and what follows it. */
object LanguageStore {
    /** Called after a new language is chosen: the catalogue download. */
    val listeners = mutableListOf<(AppLanguage) -> Unit>()

    fun choose(new: AppLanguage) {
        Prefs.putString(Translations.STORAGE_KEY, new.code)
        // A voice of another language would mispronounce every word.
        val voice = Prefs.string("voiceLanguage")
        if (voice?.startsWith(new.code) != true) Prefs.putString("voiceLanguage", new.defaultVoice)
        if (new == Translations.language) return
        Analytics.track("language_changed", mapOf("to" to new.code, "from" to Translations.language.code,
            "device_language" to AppLanguage.device().code))
        Translations.load(new)
        Catalog.reload()
        listeners.forEach { it(new) }
    }
}
