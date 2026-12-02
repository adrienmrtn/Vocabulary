package com.vikstudios.bovary.widget

import androidx.compose.ui.graphics.Color

/**
 * The widget's colours, in the order the iOS widget knows them
 * (`WidgetSettings.colors`). The chosen one is `Settings.widgetColor`.
 */
object WidgetSettings {
    data class Style(val name: String, val background: Color, val text: Color)

    private val ink = Color(0xFF1B1A2E)

    val colors = listOf(
        Style("Blue", Color(0xFF0A5CFF), Color.White),
        Style("Cream", Color(0xFFFFF8F4), ink),
        Style("Coral", Color(0xFFF54B40), Color.White),
        Style("Mustard", Color(0xFFFAB128), ink),
        Style("Lime", Color(0xFFE4F06A), ink),
        Style("Purple", Color(0xFF762C89), Color.White),
        Style("Teal", Color(0xFF1F8A8C), Color.White),
        Style("Pink", Color(0xFFF9A8D4), ink),
    )

    fun style(index: Int) = colors[index.coerceIn(0, colors.size - 1)]
}
