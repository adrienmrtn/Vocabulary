package com.vikstudios.bovary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.vikstudios.bovary.MainActivity
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.FeedFilter
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import java.time.LocalDate

/**
 * The word of the day on the Home Screen: the first word of today's feed, in
 * the language and colour chosen in the app.
 */
class WordWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val day = DayWord.today(context)
        val style = WidgetSettings.style(Settings.widgetColor.value)
        val heading = tr("Word of the day").uppercase(Translations.language.locale)
        provideContent { Content(day, heading, style) }
    }

    @Composable
    private fun Content(word: DayWord.Entry, heading: String, style: WidgetSettings.Style) {
        val wide = LocalSize.current.width >= 250.dp
        val text = ColorProvider(style.text)
        Column(
            GlanceModifier.fillMaxSize().background(style.background).cornerRadius(22.dp).padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Text(heading, style = TextStyle(color = ColorProvider(style.text.copy(alpha = 0.8f)), fontSize = 10.sp,
                fontWeight = FontWeight.Bold), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            Text(word.lemma, style = TextStyle(color = text, fontSize = if (wide) 30.sp else 24.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            Text(word.meaning, style = TextStyle(color = text, fontSize = if (wide) 15.sp else 13.sp),
                maxLines = if (wide) 3 else 4)
        }
    }
}

/** The day's word, with the iOS widget's rule. */
object DayWord {
    data class Entry(val lemma: String, val meaning: String)

    /** Days of the era as Foundation counts them (see WordPlan). */
    private const val ERA_OFFSET = 719_165L

    /** The index of the day's word among [count]: `(day * 20) % count`, as on iOS. */
    fun index(date: LocalDate, count: Int): Int =
        if (count <= 0) 0 else (((date.toEpochDay() + ERA_OFFSET) * 20) % count).toInt()

    fun today(context: Context, date: LocalDate = LocalDate.now()): Entry {
        // The first word of today's feed, so the widget and the app agree. The
        // iOS rule over the bundled words stays as the fallback.
        val word = runCatching { FeedFilter.everything.words().firstOrNull() }.getOrNull() ?: run {
            val words = Catalog.bundled(context, Translations.language).ifEmpty { listOf(Catalog.fallback) }
            words[index(date, words.size)]
        }
        return Entry(word.text, word.definition)
    }
}
