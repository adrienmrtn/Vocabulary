package com.vikstudios.bovary.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vikstudios.bovary.MainActivity
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import java.time.ZoneId

/**
 * The word notifications and the trial reminder, as `Notifications` on iOS.
 *
 * Android has no queue of planned notifications: one alarm waits for the next
 * word, and when it rings the word is shown and the following alarm is set.
 * The alarms are inexact (`setAndAllowWhileIdle`: no exact-alarm permission,
 * which Android 14 and later deny by default), so a word can come a few minutes
 * late while the phone sleeps. The plan is set again when the app comes to the
 * front, when a setting changes, and after a restart, an update or a clock
 * change. Setting an alarm never throws out of here: a phone that refuses one
 * only misses that word.
 */
object Notifications {
    private const val WORDS_CHANNEL = "words"
    private const val TRIAL_CHANNEL = "trial"
    private const val TRIAL_KEY = "trialReminderAt"
    private const val WORD_REQUEST = 1
    private const val TRIAL_REQUEST = 2
    private const val TRIAL_ID = -2

    const val ACTION_WORD = "com.vikstudios.bovary.WORD"
    const val ACTION_TRIAL = "com.vikstudios.bovary.TRIAL"
    const val EXTRA_SERIAL = "serial"
    const val EXTRA_SLOT = "slot"
    /** On the intent a notification opens: which notification ("word-3", "trial") and its word, for the analytics. */
    const val EXTRA_NOTIFICATION = "notification"
    const val EXTRA_LEMMA = "lemma"

    /** Set once the system has asked the member (Android 13 and later): it is never asked again from the app. */
    private const val ASKED_KEY = "notificationsAsked"

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Whether the app may still show the system's request (Android 13 and later, never asked yet). */
    fun canAsk(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !allowed(context) && !Prefs.bool(ASKED_KEY, false)

    /** The system's request was shown and answered. */
    fun markAsked() = Prefs.putBool(ASKED_KEY, true)

    /**
     * The app's notification settings, where a refusal can be undone. Falls
     * back to the app's info page on the rare phone without that screen.
     */
    fun openSettings(context: Context) {
        val notifications = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        val details = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null))
        if (runCatching { context.startActivity(notifications) }.isFailure) {
            runCatching { context.startActivity(details) }
        }
    }

    /** An inexact alarm that may ring while the phone dozes. Some phones refuse alarms: the word is skipped, the app goes on. */
    private fun setAlarm(context: Context, at: Long, intent: PendingIntent) {
        runCatching { alarms(context)?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent) }
    }

    /** The channels, named in the app's language; creating them again renames them. */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(WORDS_CHANNEL, tr("Reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        manager.createNotificationChannel(
            NotificationChannel(TRIAL_CHANNEL, tr("Free trial reminder"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun pending(context: Context, action: String, request: Int, extras: Intent.() -> Unit = {}): PendingIntent =
        PendingIntent.getBroadcast(context, request,
            Intent(context, AlarmReceiver::class.java).setAction(action).apply(extras),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /**
     * Sets the alarm for the next word. Nothing is planned without permission,
     * and the waiting alarm goes.
     */
    fun scheduleWords(context: Context, now: Long = System.currentTimeMillis()) {
        val alarms = alarms(context) ?: return
        if (!allowed(context)) {
            runCatching { alarms.cancel(pending(context, ACTION_WORD, WORD_REQUEST)) }
            return
        }
        runCatching { createChannels(context) }
        val next = WordPlan.next(now, ZoneId.systemDefault(), Settings.remindersPerDay.value,
            Settings.reminderStart.value, Settings.reminderEnd.value) ?: return
        val intent = pending(context, ACTION_WORD, WORD_REQUEST) {
            putExtra(EXTRA_SERIAL, next.serial)
            putExtra(EXTRA_SLOT, next.slot)
        }
        setAlarm(context, next.fireAt, intent)
    }

    /** The reminder promised with the free trial: one notification the day before it ends. */
    fun scheduleTrialReminder(context: Context, trialDays: Int, now: Long = System.currentTimeMillis()) {
        val at = WordPlan.trialReminder(now, trialDays) ?: return
        Prefs.putLong(TRIAL_KEY, at)
        setTrialAlarm(context)
    }

    private fun setTrialAlarm(context: Context) {
        val at = Prefs.long(TRIAL_KEY, 0)
        if (at <= 0) return
        setAlarm(context, maxOf(at, System.currentTimeMillis() + 1000), pending(context, ACTION_TRIAL, TRIAL_REQUEST))
    }

    /** After a restart or a clock change: the alarms are gone or out of step. */
    fun restore(context: Context) {
        scheduleWords(context)
        setTrialAlarm(context)
    }

    /** Opens the app; each notification has its own request code, so it keeps its own word. */
    private fun openApp(context: Context, request: Int, id: String, lemma: String? = null): PendingIntent =
        PendingIntent.getActivity(context, request,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_NOTIFICATION, id)
                .apply { if (lemma != null) putExtra(EXTRA_LEMMA, lemma) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    @android.annotation.SuppressLint("MissingPermission")
    internal fun showWord(context: Context, serial: Long, slot: Int) {
        val words = Catalog.all
        if (words.isEmpty() || !allowed(context)) return
        createChannels(context)
        val word = words[WordPlan.Entry(0, slot, 0, serial).wordIndex(words.size)]
        val notification = NotificationCompat.Builder(context, WORDS_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(word.text.replaceFirstChar { it.uppercase() })
            .setContentText(word.definition)
            .setStyle(NotificationCompat.BigTextStyle().bigText(word.definition))
            .setContentIntent(openApp(context, 100 + slot, "word-$slot", word.text))
            .setAutoCancel(true)
            .setSilent(slot != 0)
            .build()
        // One notification per slot of the day, as each iOS request has its own name.
        runCatching { NotificationManagerCompat.from(context).notify(WORDS_CHANNEL, slot, notification) }
    }

    @android.annotation.SuppressLint("MissingPermission")
    internal fun showTrial(context: Context) {
        Prefs.remove(TRIAL_KEY)
        if (!allowed(context)) return
        createChannels(context)
        val body = tr("Your Bovary subscription starts tomorrow. You can cancel anytime in your Google Play settings.")
        val notification = NotificationCompat.Builder(context, TRIAL_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("Your free trial ends tomorrow"))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp(context, 200, "trial"))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(TRIAL_ID, notification) }
    }
}

/** Shows the word or the trial reminder when its alarm rings, then sets the next alarm. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Notifications.ACTION_WORD -> {
                Notifications.showWord(context, intent.getLongExtra(Notifications.EXTRA_SERIAL, 0),
                    intent.getIntExtra(Notifications.EXTRA_SLOT, 0))
                // A minute on, so the word just shown is not planned again.
                Notifications.scheduleWords(context, System.currentTimeMillis() + 60_000)
            }
            Notifications.ACTION_TRIAL -> Notifications.showTrial(context)
        }
    }
}

/** A restart, an update or a clock change: the alarms are set again. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED ->
                Notifications.restore(context)
        }
    }
}
