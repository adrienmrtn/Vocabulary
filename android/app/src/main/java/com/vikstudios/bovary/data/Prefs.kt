package com.vikstudios.bovary.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/**
 * The app's settings, kept on the device like `UserDefaults` on iOS. The keys
 * are the iOS ones, so the two apps read the same way. Each setting is also a
 * Compose state: a screen that reads it is redrawn when it changes.
 */
object Prefs {
    private var preferences: SharedPreferences? = null

    /** What unit tests write, where there are no preferences. */
    private val memory = ConcurrentHashMap<String, Any>()

    fun init(context: Context) {
        if (preferences == null) {
            preferences = context.applicationContext.getSharedPreferences("bovary", Context.MODE_PRIVATE)
        }
    }

    /** Null only in unit tests, where nothing is saved. */
    val store: SharedPreferences? get() = preferences

    /** For tests: start again from nothing. */
    fun clearMemory() = memory.clear()

    private inline fun <reified T : Any> read(key: String, stored: SharedPreferences.() -> T): T? =
        preferences?.let { if (it.contains(key)) it.stored() else null } ?: memory[key] as? T

    private fun write(key: String, value: Any?, edit: SharedPreferences.Editor.() -> Unit) {
        val store = preferences
        if (store != null) store.edit().apply(edit).apply()
        else if (value == null) memory.remove(key) else memory[key] = value
    }

    fun string(key: String): String? = read(key) { getString(key, "").orEmpty() }
    fun putString(key: String, value: String?) =
        write(key, value) { if (value == null) remove(key) else putString(key, value) }

    fun int(key: String, default: Int): Int = read(key) { getInt(key, default) } ?: default
    fun putInt(key: String, value: Int) = write(key, value) { putInt(key, value) }

    fun long(key: String, default: Long): Long = read(key) { getLong(key, default) } ?: default
    fun putLong(key: String, value: Long) = write(key, value) { putLong(key, value) }

    fun bool(key: String, default: Boolean): Boolean = read(key) { getBoolean(key, default) } ?: default
    fun putBool(key: String, value: Boolean) = write(key, value) { putBoolean(key, value) }

    // Lists of ids or days, one a line, and tables, as JSON.

    fun list(key: String): List<String> = string(key)?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList()
    fun putList(key: String, value: Collection<String>) = putString(key, value.joinToString("\n"))

    private val counts = MapSerializer(String.serializer(), Int.serializer())

    fun intMap(key: String): Map<String, Int> =
        string(key)?.let { runCatching { Json.decodeFromString(counts, it) }.getOrNull() } ?: emptyMap()
    fun putIntMap(key: String, value: Map<String, Int>) = putString(key, Json.encodeToString(counts, value))

    fun has(key: String): Boolean = preferences?.contains(key) ?: memory.containsKey(key)

    fun remove(key: String) = write(key, null) { remove(key) }
}

/** An Int setting that Compose can watch. */
class IntSetting(private val key: String, private val default: Int) {
    private val state: MutableState<Int> by lazy { mutableStateOf(Prefs.int(key, default)) }

    var value: Int
        get() = state.value
        set(new) {
            state.value = new
            Prefs.putInt(key, new)
        }

    /** Read the stored value again, after something else wrote it. */
    fun reload() { state.value = Prefs.int(key, default) }
}

class BoolSetting(private val key: String, private val default: Boolean) {
    private val state: MutableState<Boolean> by lazy { mutableStateOf(Prefs.bool(key, default)) }

    var value: Boolean
        get() = state.value
        set(new) {
            state.value = new
            Prefs.putBool(key, new)
        }
}

class StringSetting(private val key: String, private val default: String) {
    private val state: MutableState<String> by lazy { mutableStateOf(Prefs.string(key) ?: default) }

    var value: String
        get() = state.value
        set(new) {
            state.value = new
            Prefs.putString(key, new)
        }
}

class LongSetting(private val key: String, private val default: Long) {
    private val state: MutableState<Long> by lazy { mutableStateOf(Prefs.long(key, default)) }

    var value: Long
        get() = state.value
        set(new) {
            state.value = new
            Prefs.putLong(key, new)
        }
}

/** Every setting kept outside the member's synced data. Keys as on iOS. */
object Settings {
    val hasOnboarded = BoolSetting("hasOnboarded", false)
    val theme = IntSetting("theme", 0)
    val iconCharacter = IntSetting("iconCharacter", 0)
    val iconBackground = IntSetting("iconBackground", 0)
    val remindersPerDay = IntSetting("remindersPerDay", 10)
    val reminderStart = IntSetting("reminderStart", 9 * 60)
    val reminderEnd = IntSetting("reminderEnd", 22 * 60)
    val feedFilter = StringSetting("feedFilter", "all")
    /** How hard the feed's words are: 0 follows the level found by the test; 1 to 3 is the member's own choice. */
    val wordDifficulty = IntSetting("wordDifficulty", 0)
    val widgetColor = IntSetting("widgetColor", 0)
    val selectedTab = IntSetting("selectedTab", 0)
    /** 0: never asked for a rating. 1: asked on arriving. 2: asked again after a few days. */
    val reviewStage = IntSetting("reviewStage", 0)
    /** When the first rating request was made, in milliseconds since 1970. */
    val reviewFirstAsk = LongSetting("reviewFirstAsk", 0L)
}
