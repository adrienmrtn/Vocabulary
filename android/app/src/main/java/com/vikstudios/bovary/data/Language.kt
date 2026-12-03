package com.vikstudios.bovary.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vikstudios.bovary.analytics.Analytics
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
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
    ITALIAN("it", "Italiano", "🇮🇹", "it-IT"),
    GERMAN("de", "Deutsch", "🇩🇪", "de-DE"),
    PORTUGUESE_BRAZIL("pt-BR", "Português (Brasil)", "🇧🇷", "pt-BR"),
    PORTUGUESE_PORTUGAL("pt-PT", "Português (Portugal)", "🇵🇹", "pt-PT"),
    DUTCH("nl", "Nederlands", "🇳🇱", "nl-NL"),
    SWEDISH("sv", "Svenska", "🇸🇪", "sv-SE"),
    DANISH("da", "Dansk", "🇩🇰", "da-DK"),
    NORWEGIAN("nb", "Norsk", "🇳🇴", "nb-NO"),
    FINNISH("fi", "Suomi", "🇫🇮", "fi-FI"),
    POLISH("pl", "Polski", "🇵🇱", "pl-PL"),
    CZECH("cs", "Čeština", "🇨🇿", "cs-CZ"),
    SLOVAK("sk", "Slovenčina", "🇸🇰", "sk-SK"),
    SLOVENIAN("sl", "Slovenščina", "🇸🇮", "sl-SI"),
    CROATIAN("hr", "Hrvatski", "🇭🇷", "hr-HR"),
    HUNGARIAN("hu", "Magyar", "🇭🇺", "hu-HU"),
    ROMANIAN("ro", "Română", "🇷🇴", "ro-RO"),
    GREEK("el", "Ελληνικά", "🇬🇷", "el-GR"),
    RUSSIAN("ru", "Русский", "🇷🇺", "ru-RU"),
    TURKISH("tr", "Türkçe", "🇹🇷", "tr-TR"),
    ARABIC("ar", "العربية", "🇸🇦", "ar-SA"),
    HEBREW("he", "עברית", "🇮🇱", "he-IL"),
    JAPANESE("ja", "日本語", "🇯🇵", "ja-JP");

    /** Arabic and Hebrew are laid out from right to left. */
    val isRightToLeft: Boolean get() = this == ARABIC || this == HEBREW

    /** For dates, numbers and prices in the app's language. */
    val locale: Locale get() = Locale.forLanguageTag(code)

    companion object {
        fun fromCode(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }

        /** What the device is set to, when the app teaches that language. */
        fun device(locale: Locale = Locale.getDefault()): AppLanguage {
            val language = locale.language
            val country = locale.country
            return when {
                language == "pt" -> if (country == "PT") PORTUGUESE_PORTUGAL else PORTUGUESE_BRAZIL
                language == "no" || language == "nn" || language == "nb" -> NORWEGIAN
                language == "iw" || language == "he" -> HEBREW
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

/** The same, for a text with values in it: each "%@" takes the next value, and "%%" is a percent sign. */
fun tr(key: String, vararg values: String): String = fillTemplate(Translations.text(key), values.toList())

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
    /** Called after a new language is chosen: widget, catalogue download, notifications. */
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
