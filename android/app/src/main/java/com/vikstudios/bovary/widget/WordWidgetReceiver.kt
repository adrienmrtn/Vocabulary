package com.vikstudios.bovary.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** The widget's receiver. It also takes the midnight alarm, so the new word shows from the first minute. */
class WordWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WordWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetSync.ACTION_MIDNIGHT) {
            WidgetSync.refresh(context)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetSync.scheduleMidnight(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetSync.cancelMidnight(context)
    }
}
