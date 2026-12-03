package com.vikstudios.bovary.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** Redraws the Home Screen widgets, and wakes them at midnight for the new word. */
object WidgetSync {
    const val ACTION_MIDNIGHT = "com.vikstudios.bovary.WIDGET_MIDNIGHT"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Redraw now (a new colour, a new language, a new day), then plan the next midnight. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val placed = runCatching { GlanceAppWidgetManager(app).getGlanceIds(WordWidget::class.java) }.getOrDefault(emptyList())
            if (placed.isEmpty()) return@launch
            WordWidget().updateAll(app)
            scheduleMidnight(app)
        }
    }

    private fun midnight(context: Context): PendingIntent = PendingIntent.getBroadcast(context, 3,
        Intent(context, WordWidgetReceiver::class.java).setAction(ACTION_MIDNIGHT),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun scheduleMidnight(context: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5_000
        context.getSystemService(AlarmManager::class.java)
            ?.setAndAllowWhileIdle(AlarmManager.RTC, at, midnight(context))
    }

    fun cancelMidnight(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(midnight(context))
    }
}
