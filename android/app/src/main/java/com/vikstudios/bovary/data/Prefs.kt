package com.vikstudios.bovary.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/**
 * The app's settings, kept on the device like `UserDefaults` on iOS. The keys
 * are the iOS ones, so the two apps read the same way. Each setting is also a
 * Compose state: a screen that reads it is redrawn when it changes.
 */
object Prefs {
    private var preferences: SharedPreferences? = null

    fun init(context: Context) {
        if (preferences == null) {
            preferences = context.applicationContext.getSharedPreferences("bovary", Context.MODE_PRIVATE)
        }
    }

    /** Null only in unit tests, where nothing is saved. */
    val store: SharedPreferences? get() = preferences

    fun string(key: String): String? = preferences?.getString(key, null)
    fun putString(key: String, value: String?) {
        preferences?.edit()?.apply { if (value == null) remove(key) else putString(key, value) }?.apply()
    }

    fun int(key: String, default: Int): Int = preferences?.getInt(key, default) ?: default
    fun putInt(key: String, value: Int) { preferences?.edit()?.putInt(key, value)?.apply() }

    fun long(key: String, default: Long): Long = preferences?.getLong(key, default) ?: default
    fun putLong(key: String, value: Long) { preferences?.edit()?.putLong(key, value)?.apply() }

    fun bool(key: String, default: Boolean): Boolean = preferences?.getBoolean(key, default) ?: default
    fun putBool(key: String, value: Boolean) { preferences?.edit()?.putBoolean(key, value)?.apply() }

    fun has(key: String): Boolean = preferences?.contains(key) == true

    fun remove(key: String) { preferences?.edit()?.remove(key)?.apply() }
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
