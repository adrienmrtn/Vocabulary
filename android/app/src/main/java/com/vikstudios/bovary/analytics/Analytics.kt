package com.vikstudios.bovary.analytics

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.os.PowerManager
import android.view.accessibility.AccessibilityManager
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.vikstudios.bovary.BuildConfig
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.notify.Notifications
import com.vikstudios.bovary.ui.onboarding.WeeklyGoal
import com.vikstudios.bovary.widget.WidgetSettings
import com.vikstudios.bovary.widget.WordWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Everything the app learns about how it is used, sent to Supabase, as
 * `Analytics` on iOS (the same events, the same details, the same function).
 *
 * Each event is put in a queue kept on disk, then sent in batches to the
 * database function `log_events`: every twenty seconds, as soon as twenty-five
 * are waiting, and when the app leaves the screen. Each batch also carries what
 * the app knows about the install at that moment, which becomes the install's
 * row in `installs`. It works with or without an account: the publishable key
 * is enough.
 *
 * The install id is a random uuid kept in the app's preferences. Android has
 * no Keychain that outlives the app: an install is a reinstall only when
 * Android's backup brought the id back, which a marker kept outside the backup
 * (`noBackupFilesDir`) reveals. Every call is quiet: a lost connection only
 * delays the events.
 *
 * The events and their details are listed in the iOS README (section Analytics);
 * the Android differences in `android/README.md`.
 */
object Analytics {
    /** What RevenueCat says about the member's subscription. */
    data class Subscription(
        val isPremium: Boolean = false,
        val period: String? = null,
        val product: String? = null,
        val expiresAt: java.util.Date? = null,
        val willRenew: Boolean? = null,
        val appUserId: String? = null,
    )

    private const val INSTALL_KEY = "analyticsInstallID"
    private const val INSTALLED_AT_KEY = "analyticsInstalledAt"
    private const val REINSTALL_KEY = "analyticsReinstall"
    private const val FIRST_OPEN_KEY = "analyticsFirstOpenPending"
    private const val SESSIONS_KEY = "analyticsSessions"
    const val PREMIUM_STATUS_KEY = "analyticsPremiumStatus"
    /** The account's provider ("apple" or "google"), as on iOS. */
    const val AUTH_PROVIDER_KEY = "authProvider"
    private const val MARKER_FILE = "analytics_install_id"
    private const val QUEUE_FILE = "analytics_queue.json"
    private const val INTERVAL_MILLIS = 20_000L
    private const val SESSION_GAP_MILLIS = 30 * 60 * 1000L

    private var app: Context? = null
    private var queue: EventQueue? = null
    private var sender: EventSender? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var timer: Job? = null

    /** The install's id; empty until `start`. */
    @Volatile var installId: String = ""
        private set
    @Volatile private var isReinstall = false
    @Volatile private var installedAt = 0L

    /** The page or tab on screen, sent with every event. */
    @Volatile var currentScreen: String = "launch"
        private set
    @Volatile private var sessionId: String = newId()
    @Volatile var subscription = Subscription()

    // Touched on the main thread only (process lifecycle, activity).
    private var foregroundSince: Long? = null
    private var backgroundedAt: Long? = null
    private var openedFromNotification = false
    private var launched = false

    @Volatile private var dirty = false
    @Volatile private var widgets: List<String>? = null

    private fun newId() = UUID.randomUUID().toString().lowercase()

    // Starting and sessions

    /**
     * In `Application.onCreate`, before RevenueCat: the install id, the queue
     * left on disk, and the sessions. The process also starts for alarms and
     * widgets, so the launch is only counted when the app comes to the front.
     */
    fun start(context: Context) {
        if (queue != null) return
        val appContext = context.applicationContext
        app = appContext
        identify(appContext, fresh = false)
        val saved = EventQueue(File(appContext.filesDir, QUEUE_FILE))
        queue = saved
        sender = EventSender(saved) { batch -> Backend.logEvents(installContext(), batch) }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = didBecomeActive()
            override fun onStop(owner: LifecycleOwner) = didEnterBackground()
        })
    }

    /**
     * Reads the install id, or makes one. An id in the preferences without the
     * marker of this device came back with Android's backup: a reinstall.
     */
    private fun identify(context: Context, fresh: Boolean) {
        val marker = File(context.noBackupFilesDir, MARKER_FILE)
        val saved = if (fresh) null else Prefs.string(INSTALL_KEY)?.takeIf { AnalyticsJson.isUuid(it) }
        val local = if (fresh) null else runCatching { marker.readText().trim() }.getOrNull()
        if (saved != null && saved == local) {
            installId = saved
            isReinstall = Prefs.bool(REINSTALL_KEY, false)
        } else {
            val restored = saved != null
            installId = saved ?: newId()
            isReinstall = restored
            runCatching { marker.writeText(installId) }
            Prefs.putString(INSTALL_KEY, installId)
            Prefs.putBool(REINSTALL_KEY, restored)
            Prefs.putLong(INSTALLED_AT_KEY, System.currentTimeMillis())
            Prefs.putBool(FIRST_OPEN_KEY, true)
            // Counters of the previous install, if the backup brought them back.
            Prefs.remove(SESSIONS_KEY)
            Prefs.remove(PREMIUM_STATUS_KEY)
        }
        installedAt = Prefs.long(INSTALLED_AT_KEY, 0L).takeIf { it > 0 } ?: System.currentTimeMillis()
    }

    /** The app came to the front. Away for less than thirty minutes, it is the same session. */
    fun didBecomeActive() {
        if (queue == null) return
        val now = System.currentTimeMillis()
        if (!launched) {
            launched = true
            if (Prefs.bool(FIRST_OPEN_KEY, false)) {
                Prefs.putBool(FIRST_OPEN_KEY, false)
                track("first_open", mapOf("reinstall" to isReinstall))
            }
            track("app_launch", mapOf("cold" to true))
            startTimer()
        }
        val away = backgroundedAt
        if (away != null && now - away < SESSION_GAP_MILLIS) {
            backgroundedAt = null
            foregroundSince = now
            track("app_foreground", mapOf("away_seconds" to ((now - away) / 1000).toInt()))
            refreshContext()
            return
        }
        if (foregroundSince != null) return
        sessionId = newId()
        foregroundSince = now
        backgroundedAt = null
        val number = Prefs.int(SESSIONS_KEY, 0) + 1
        Prefs.putInt(SESSIONS_KEY, number)
        val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        track("session_start", mapOf(
            "number" to number,
            "days_since_install" to ((now - installedAt) / 86_400_000L).toInt(),
            "from_notification" to openedFromNotification,
            "hour" to time.hour,
            // As on iOS: Sunday is 1, Saturday is 7.
            "weekday" to time.dayOfWeek.value % 7 + 1,
            "streak" to UserStore.streak,
        ))
        openedFromNotification = false
        refreshContext()
    }

    /** The app left the screen: how long it was used, then send what is waiting. */
    fun didEnterBackground() {
        val since = foregroundSince ?: return
        val now = System.currentTimeMillis()
        foregroundSince = null
        backgroundedAt = now
        // A tap on a notification that came after the session started belongs to no later session.
        openedFromNotification = false
        track("app_background", mapOf("seconds" to ((now - since) / 1000).toInt()))
        val saved = queue ?: return
        scope.launch {
            save(saved)
            sender?.flush()
        }
    }

    /** A notification was tapped: the session it opens says so. */
    fun notificationOpened(id: String, lemma: String?) {
        openedFromNotification = true
        track("notification_opened", mapOf(
            "id" to id,
            "kind" to id.substringBefore('-'),
            "lemma" to lemma,
            "action" to "open",
        ))
    }

    private fun startTimer() {
        if (timer != null) return
        timer = scope.launch {
            while (isActive) {
                delay(INTERVAL_MILLIS)
                tick()
            }
        }
    }

    private suspend fun tick() {
        sender?.flush()
        val saved = queue ?: return
        if (dirty) save(saved)
    }

    private fun save(saved: EventQueue) {
        dirty = false
        saved.save()
    }

    // Events

    /** Records an event. Details are plain values: text, numbers, yes or no, lists of texts, dates. */
    fun track(name: String, props: Map<String, Any?> = emptyMap()) {
        val saved = queue ?: return
        if (!AnalyticsJson.NAME.matches(name)) return
        val event = AnalyticsJson.event(
            id = newId(),
            name = name,
            ts = AnalyticsJson.timestamp(System.currentTimeMillis()),
            sessionId = sessionId,
            screen = currentScreen,
            language = Translations.language.code,
            appVersion = BuildConfig.VERSION_NAME,
            isPremium = subscription.isPremium,
            props = AnalyticsJson.props(props),
        )
        dirty = true
        if (saved.add(event) >= EventSender.FLUSH_AT) flush()
    }

    /** Records the page on screen, for the events that follow. */
    fun screen(name: String, props: Map<String, Any?> = emptyMap()) {
        if (currentScreen == name) return
        currentScreen = name
        track("screen_viewed", props + ("screen" to name))
    }

    /** Sets the page on screen without recording a view (the onboarding records its own pages). */
    fun setScreen(name: String) {
        currentScreen = name
    }

    /** Sends what is waiting, a batch at a time. */
    fun flush() {
        val current = sender ?: return
        scope.launch { current.flush() }
    }

    /**
     * After "Delete my data": the events waiting here and the install id are
     * forgotten, and the app goes on as a new install with a fresh id.
     */
    fun forget() {
        val context = app ?: return
        queue?.clear()
        queue?.save()
        dirty = false
        runCatching { File(context.noBackupFilesDir, MARKER_FILE).delete() }
        Prefs.remove(INSTALL_KEY)
        Prefs.remove(FIRST_OPEN_KEY)
        identify(context, fresh = true)
        // Not a first open: the app is already in front.
        Prefs.putBool(FIRST_OPEN_KEY, false)
        sessionId = newId()
    }

    // The install

    /** Where this copy of the app comes from. Internal testing cannot be told from Play: it says "play". */
    private fun channel(): String = if (BuildConfig.DEBUG) "debug" else "play"

    private fun installer(context: Context): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    private fun notificationStatus(context: Context): String =
        if (Notifications.allowed(context)) "authorized" else "denied"

    /** The widgets on the Home Screen, which Android only tells asynchronously. */
    private fun refreshContext() {
        val context = app ?: return
        scope.launch {
            val placed = try {
                GlanceAppWidgetManager(context).getGlanceIds(WordWidget::class.java)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                return@launch
            }
            val kinds = placed.map { "word" }
            val previous = widgets
            if (previous != null && previous != kinds) {
                track("widgets_changed", mapOf("widgets" to kinds, "before" to previous))
            }
            widgets = kinds
        }
    }

    /** Everything known about the install right now, in the shape `log_events` reads. */
    private fun installContext(): JsonObject {
        val context = app
        val state = UserStore.state
        val sub = subscription
        val hasAccount = Backend.hasAccount
        val locale = Locale.getDefault()
        val zone = TimeZone.getDefault()
        val fields = mapOf<String, Any?>(
            "install_id" to installId,
            "installed_at" to Instant.ofEpochMilli(installedAt),
            "is_reinstall" to isReinstall,
            "rc_app_user_id" to sub.appUserId,
            "app_version" to BuildConfig.VERSION_NAME,
            "build" to BuildConfig.VERSION_CODE.toString(),
            "os_version" to Build.VERSION.RELEASE,
            "device_model" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(64),
            "device_locale" to locale.toString(),
            "device_languages" to LocaleList.getDefault().let { list -> (0 until minOf(list.size(), 10)).map { list[it].toLanguageTag() } },
            "region" to locale.country.ifEmpty { null },
            "timezone" to zone.id,
            "utc_offset_min" to zone.getOffset(System.currentTimeMillis()) / 60_000,
            "language" to Translations.language.code,
            "voice" to Prefs.string("voiceLanguage"),
            "display_name" to state.displayName.ifEmpty { null },
            "weekly_goal" to if (state.onboarding.containsKey(WeeklyGoal.QUESTION)) WeeklyGoal.current else null,
            "notification_status" to context?.let { notificationStatus(it) },
            "reminders_per_day" to Settings.remindersPerDay.value,
            "reminder_start_min" to Settings.reminderStart.value,
            "reminder_end_min" to Settings.reminderEnd.value,
            "theme" to Settings.theme.value,
            "icon_character" to Settings.iconCharacter.value,
            "icon_background" to Settings.iconBackground.value,
            "widget_color" to WidgetSettings.style(Settings.widgetColor.value).name,
            "widgets" to widgets,
            "has_account" to hasAccount,
            "auth_provider" to if (hasAccount) Prefs.string(AUTH_PROVIDER_KEY) else null,
            "is_premium" to sub.isPremium,
            "premium_period" to sub.period,
            "premium_product" to sub.product,
            "premium_expires_at" to sub.expiresAt,
            "premium_will_renew" to sub.willRenew,
            "favorites_count" to state.favorites.size,
            "collections_count" to state.collections.size,
            "custom_words_count" to state.customWords.size,
            "history_count" to state.history.size,
            "known_words" to ReviewStore.allBoxes.values.count { it >= 5 },
            "streak" to UserStore.streak,
        )
        val device = if (context == null) emptyMap() else deviceDetails(context)
        return AnalyticsJson.install(fields, device)
    }

    /** Screen, accessibility, power and where the build comes from: the install's `device`. */
    private fun deviceDetails(context: Context): Map<String, Any?> {
        val metrics = context.resources.displayMetrics
        val configuration = context.resources.configuration
        val calendar = Calendar.getInstance()
        return mapOf(
            "channel" to channel(),
            "installer" to (installer(context) ?: "unknown"),
            "onboarded" to Settings.hasOnboarded.value,
            "screen" to "${(metrics.widthPixels / metrics.density).toInt()}x${(metrics.heightPixels / metrics.density).toInt()}",
            "scale" to metrics.density.toDouble(),
            "font_scale" to configuration.fontScale.toDouble(),
            "voiceover" to (context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true),
            "reduce_motion" to (runCatching {
                android.provider.Settings.Global.getFloat(context.contentResolver,
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }.getOrDefault(false)),
            "bold_text" to (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && configuration.fontWeightAdjustment > 0),
            "low_power" to (context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true),
            "dark_mode" to ((configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES),
            "currency" to runCatching { java.util.Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull(),
            "calendar" to runCatching { calendar.calendarType }.getOrNull(),
            "first_weekday" to calendar.firstDayOfWeek,
            "sessions" to Prefs.int(SESSIONS_KEY, 0),
            "sdk" to Build.VERSION.SDK_INT,
        )
    }
}

/**
 * The JSON that `log_events` reads, with no Android in it (tested on its own).
 * The rules are the server's: a uuid for each event, a name of lower-case
 * letters, digits and underscores, details under 4 KB, the device under 2 KB.
 */
object AnalyticsJson {
    val NAME = Regex("^[a-z][a-z0-9_]{1,59}$")
    private val UUID_PATTERN = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    /** Kept well under the server's 4 KB (its binary JSON is larger than the text). */
    const val MAX_PROPS_BYTES = 2_500
    /** Kept well under the server's 2 KB. */
    const val MAX_DEVICE_BYTES = 1_200

    fun isUuid(text: String) = UUID_PATTERN.matches(text)

    /** ISO 8601 in UTC, with milliseconds: "2026-12-03T09:15:02.123Z". */
    fun timestamp(millis: Long): String = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis))

    /** Any plain value: text, number, yes or no, a list of texts, a date, a map of those. */
    fun value(any: Any?): JsonElement = when (any) {
        null -> JsonNull
        is JsonElement -> any
        is Boolean -> JsonPrimitive(any)
        is Int -> JsonPrimitive(any)
        is Long -> JsonPrimitive(any)
        is Double -> if (any.isFinite()) JsonPrimitive(any) else JsonNull
        is Float -> if (any.isFinite()) JsonPrimitive(any.toDouble()) else JsonNull
        is Number -> JsonPrimitive(any)
        is String -> JsonPrimitive(any.take(500))
        is Instant -> JsonPrimitive(timestamp(any.toEpochMilli()))
        is java.util.Date -> JsonPrimitive(timestamp(any.time))
        is Map<*, *> -> JsonObject(any.entries.mapNotNull { (key, item) ->
            val converted = value(item)
            if (key == null || converted is JsonNull) null else key.toString() to converted
        }.toMap())
        is Iterable<*> -> JsonArray(any.filterNotNull().take(50).map { JsonPrimitive(it.toString().take(200)) })
        is Array<*> -> value(any.toList())
        else -> JsonPrimitive(any.toString().take(500))
    }

    /** The details of an event, without empty values, made smaller if they are too large. */
    fun props(details: Map<String, Any?>): JsonObject {
        val all = details.entries.mapNotNull { (key, item) ->
            val converted = value(item)
            if (converted is JsonNull) null else key to converted
        }.toMap()
        return fit(JsonObject(all), MAX_PROPS_BYTES)
    }

    fun size(element: JsonElement): Int = element.toString().toByteArray(Charsets.UTF_8).size

    /** Shorter texts and lists first; if that is not enough, only the numbers and yes-or-no remain. */
    fun fit(details: JsonObject, limit: Int): JsonObject {
        if (size(details) <= limit) return details
        val shorter = JsonObject(details.mapValues { (_, item) -> shorten(item) })
        if (size(shorter) <= limit) return shorter
        val small = shorter.filterValues { it is JsonPrimitive && !it.isString } + ("truncated" to JsonPrimitive(true))
        return JsonObject(small)
    }

    private fun shorten(item: JsonElement): JsonElement = when {
        item is JsonPrimitive && item.isString -> JsonPrimitive(item.content.take(80))
        item is JsonArray -> JsonArray(item.take(10).map { shorten(it) })
        item is JsonObject -> JsonObject(item.entries.take(10).associate { (key, value) -> key to shorten(value) })
        else -> item
    }

    fun event(
        id: String,
        name: String,
        ts: String,
        sessionId: String,
        screen: String?,
        language: String,
        appVersion: String,
        isPremium: Boolean,
        props: JsonObject,
    ): JsonObject = buildJsonObject {
        put("event_id", id)
        put("name", name)
        put("ts", ts)
        put("session_id", sessionId)
        if (screen != null) put("screen", screen.take(60))
        put("language", language)
        put("app_version", appVersion)
        put("is_premium", isPremium)
        put("props", props)
    }

    /**
     * The install as `log_events` reads it: `fields` at the top level, `device`
     * as an object, both without empty values, and "platform" in both (the
     * server keeps `device`, and has no column of its own for it yet).
     */
    fun install(fields: Map<String, Any?>, device: Map<String, Any?>): JsonObject {
        val top = fields.entries.mapNotNull { (key, item) ->
            val converted = value(item)
            if (converted is JsonNull) null else key to converted
        }.toMap()
        val details = device.entries.mapNotNull { (key, item) ->
            val converted = value(item)
            if (converted is JsonNull) null else key to converted
        }.toMap() + ("platform" to JsonPrimitive("android"))
        return JsonObject(top + ("platform" to JsonPrimitive("android")) +
            ("device" to fit(JsonObject(details), MAX_DEVICE_BYTES)))
    }
}

/**
 * The events waiting to be sent, kept in a file so they survive the process.
 * At most `capacity`: past that, the oldest go. Safe from any thread.
 */
class EventQueue(private val file: File?, private val capacity: Int = 3000) {
    private val events = ArrayList<JsonObject>()

    init {
        val text = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }
        if (text != null) {
            runCatching {
                (Json.parseToJsonElement(text) as? JsonArray)?.forEach { if (it is JsonObject) events.add(it) }
            }
            trim()
        }
    }

    val size: Int
        @Synchronized get() = events.size

    /** Adds an event and returns how many are waiting. */
    @Synchronized
    fun add(event: JsonObject): Int {
        events.add(event)
        trim()
        return events.size
    }

    /** The oldest events, at most `count`, without taking them out. */
    @Synchronized
    fun batch(count: Int): List<JsonObject> = events.take(count)

    /** Takes out the events with these ids (sent and acknowledged). */
    @Synchronized
    fun remove(ids: Set<String>) {
        events.removeAll { id(it) in ids }
    }

    @Synchronized
    fun clear() = events.clear()

    @Synchronized
    fun ids(): List<String> = events.mapNotNull { id(it) }

    /** Writes the queue to its file: a whole new file, then a rename. */
    fun save() {
        val target = file ?: return
        val text = synchronized(this) { JsonArray(events.toList()).toString() }
        runCatching {
            target.parentFile?.mkdirs()
            val temporary = File(target.parentFile, target.name + ".part")
            temporary.writeText(text)
            if (!temporary.renameTo(target)) {
                target.writeText(text)
                temporary.delete()
            }
        }
    }

    private fun trim() {
        if (events.size > capacity) events.subList(0, events.size - capacity).clear()
    }

    companion object {
        fun id(event: JsonObject): String? = (event["event_id"] as? JsonPrimitive)?.takeIf { it.isString }?.content

        /** The event's name, for the tests. */
        fun name(event: JsonObject): String? = event["name"]?.jsonPrimitive?.content
    }
}

/**
 * Sends the queue a batch at a time, one sending at a time. A batch leaves the
 * queue only once the server took it, and the server ignores an event id it
 * already has: a batch sent again after a lost answer is never counted twice.
 */
class EventSender(
    private val queue: EventQueue,
    private val batchSize: Int = BATCH_SIZE,
    private val send: suspend (List<JsonObject>) -> Boolean,
) {
    private val sending = Mutex()

    /** Sends everything waiting. False when a batch failed (it stays for the next try) or a sending was already under way. */
    suspend fun flush(): Boolean {
        if (!sending.tryLock()) return false
        try {
            while (true) {
                val batch = queue.batch(batchSize)
                if (batch.isEmpty()) return true
                val sent = try {
                    send(batch)
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    false
                }
                if (!sent) return false
                queue.remove(batch.mapNotNull { EventQueue.id(it) }.toSet())
                queue.save()
            }
        } finally {
            sending.unlock()
        }
    }

    companion object {
        /** `log_events` takes at most 500 events a call. */
        const val BATCH_SIZE = 200
        /** A batch leaves as soon as this many events wait. */
        const val FLUSH_AT = 25
    }
}
