package com.vikstudios.bovary.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.vikstudios.bovary.data.Translations

/**
 * The lessons' texts carry **bold**, *italics* and ==highlighted== words:
 * the highlight is a stroke of yellow marker.
 */
object LessonText {
    private val marker = Color(0xFFFFE08A)

    /** `strong` colours the bold words; `strongGround` puts a ground under them. */
    fun styled(source: String, strong: Color? = null, strongGround: Color? = null): AnnotatedString = buildAnnotatedString {
        var bold = false
        var italic = false
        var marked = false
        var from = 0
        val text = StringBuilder()
        // (start, end, bold, italic, marked)
        val runs = mutableListOf<IntArray>()
        fun close() {
            if (text.length > from) {
                runs.add(intArrayOf(from, text.length, if (bold) 1 else 0, if (italic) 1 else 0, if (marked) 1 else 0))
            }
            from = text.length
        }
        var i = 0
        while (i < source.length) {
            val c = source[i]
            val next = source.getOrNull(i + 1)
            when {
                c == '\\' && next != null -> { text.append(next); i += 2 }
                c == '*' && next == '*' -> { close(); bold = !bold; i += 2 }
                c == '=' && next == '=' -> { close(); marked = !marked; i += 2 }
                // A lone star between spaces is a star, not the start of italics.
                c == '*' && !(!italic && (next == null || next == ' ')) -> { close(); italic = !italic; i += 1 }
                else -> { text.append(c); i += 1 }
            }
        }
        close()
        append(text.toString())
        for (run in runs) {
            if (run[2] == 1) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strong ?: Color.Unspecified,
                    background = strongGround ?: Color.Unspecified), run[0], run[1])
            }
            if (run[3] == 1) addStyle(SpanStyle(fontStyle = if (Translations.language.allowsItalic) FontStyle.Italic else null), run[0], run[1])
            if (run[4] == 1) addStyle(SpanStyle(background = marker), run[0], run[1])
        }
    }

    /** The text with its marks removed, to share it. */
    fun plain(source: String): String = styled(source).text
}
