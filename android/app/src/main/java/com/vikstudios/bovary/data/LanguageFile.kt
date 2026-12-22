package com.vikstudios.bovary.data

/** Reads a file of the assets, or gives null: a file that is missing or badly written simply shows nothing. */
internal fun <T> readAsset(name: String, parse: (String) -> T): T? = runCatching {
    parse(checkNotNull(Catalog.appContext).assets.open(name).bufferedReader().use { it.readText() })
}.getOrNull()

/** What a file "<name>_<code>.json" says in the app's language, read once per language. */
internal class LanguageFile<T>(private val read: (code: String) -> T) {
    private var kept: Pair<String, T>? = null

    val current: T
        get() {
            val code = Translations.language.code
            kept?.let { if (it.first == code) return it.second }
            // Nothing is kept before the assets can be read.
            return read(code).also { if (Catalog.appContext != null) kept = code to it }
        }

    /** For tests. */
    fun use(code: String, value: T) {
        kept = code to value
    }
}
