package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.localized
import com.vikstudios.bovary.data.tr
import kotlinx.serialization.json.Json

/** Reads and writes the types of the duels; unknown fields are ignored and nulls left out, as on iOS. */
val DuelJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = false
    coerceInputValues = true
}

/** The duel screens' texts, in every language (`duel_strings.json`: key, language, text). */
object DuelTexts {
    private val table: Map<String, Map<String, String>> by lazy {
        runCatching {
            val assets = checkNotNull(Catalog.appContext).assets
            val text = assets.open("duel_strings.json").bufferedReader().use { it.readText() }
            Json.decodeFromString<Map<String, Map<String, String>>>(text)
        }.getOrDefault(emptyMap())
    }

    fun text(key: String): String {
        val language = Translations.language
        val entry = table[key] ?: return tr(key)
        return entry[language.code] ?: entry[language.base] ?: entry["en"] ?: tr(key)
    }

    private val mark = Regex("%(?:(\\d)\\$)?[@d]")

    /** The values take the place of "%@", "%d" and "%2$@", in order or by number. */
    fun fill(text: String, values: List<Any>): String {
        var next = 0
        return mark.replace(text) { match ->
            val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: next++
            values.getOrNull(index)?.toString() ?: match.value
        }
    }
}

/** A text of the duel screens in the member's language: `duelText("duel.league.name", name)`. */
fun duelText(key: String, vararg values: Any): String =
    DuelTexts.text(key).let { if (values.isEmpty()) it else DuelTexts.fill(it, values.toList()) }

object DuelFormat {
    fun leagueName(league: DuelLeague?): String =
        if (league == null) "" else duelText("duel.league.name", DuelLeagueNames.name(league.slug, league.name, Translations.language))

    /** The value of a slider with its unit: "1492", "71 %", "206 bones". */
    fun sliderValue(value: Double, unit: String?): String {
        val whole = value == Math.rint(value)
        val number = if (whole) value.toLong().toString() else String.format(java.util.Locale.ROOT, "%.1f", value)
        return when {
            unit.isNullOrEmpty() || unit == "year" -> number
            unit == "%" -> "$number %"
            // A Japanese counter sticks to its number.
            unit.first().code in 0x3040..0x30FF || unit.first().code in 0x4E00..0x9FFF -> number + unit
            else -> "$number $unit"
        }
    }

    fun trophies(value: Int): String = value.localized()
}
