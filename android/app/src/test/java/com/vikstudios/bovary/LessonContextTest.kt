package com.vikstudios.bovary

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonContext
import com.vikstudios.bovary.data.LessonIntro
import com.vikstudios.bovary.data.LessonStep
import com.vikstudios.bovary.data.SpeechText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LessonContextTest {
    private fun read(context: String) =
        Catalog.json.decodeFromString<List<Lesson>>("""[{"id":"a","kind":"speech"$context},{"id":"b"}]""").also {
            // Whatever the context, the lessons after it are read.
            assertEquals("b", it[1].id)
        }.first().context

    @Test fun aContextIsReadWithTheFactsItHas() {
        val full = read(""","context":{"date":"9 juillet 1849","place":"Paris","work":"x","audience":"y","scene":"z"}""")
        assertEquals(LessonContext("9 juillet 1849", "Paris", "x", "y", "z"), full)
        assertEquals("9 juillet 1849 · Paris", full!!.line)
        assertEquals("Paris", read(""","context":{"place":"Paris","date":""}""")!!.line)
        assertEquals("1849", read(""","context":{"date":1849}""")!!.date)
    }

    @Test fun aMissingOrBadlyWrittenContextNeverCostsTheLesson() {
        assertNull(read(""))
        assertNull(read(""","context":null"""))
        assertNull(read(""","context":"Paris""""))
        assertNull(read(""","context":[1]"""))
        assertNull(read(""","context":{"date":null,"place":" ","work":{"a":1}}"""))
    }

    @Test fun theContextFollowsTheTitleOfSpeechesAndQuotationsOnly() {
        val steps = listOf(LessonStep("image"), LessonStep("title"), LessonStep("text"))
        val context = LessonContext(date = "1849")
        fun types(kind: String, context: LessonContext?, steps: List<LessonStep>) =
            LessonIntro.steps(Lesson("no-such-lesson", kind = kind, steps = steps, context = context)).map { it.type }
        assertEquals(listOf("image", "title", "context", "text"), types(Lesson.QUOTE, context, steps))
        assertEquals(listOf("context", "text"), types(Lesson.QUOTE, context, steps.drop(2)))
        assertEquals(listOf("image", "title", "text"), types(Lesson.QUOTE, null, steps))
        assertEquals(listOf("image", "title", "text"), types(Lesson.WORD, context, steps))
    }

    @Test fun aSpeechIsShownInTheMembersLanguageOnlyWhenItIsAnother() {
        val speech = SpeechText(lang = "pt", text = "Texto", translations = mapOf("fr" to "Texte", "es" to "Texto es"))
        assertNull(speech.translation("pt-BR"))
        assertEquals("Texte", speech.translation("fr"))
        assertEquals("Texto es", speech.translation("es-419"))
        assertNull(speech.translation("de"))
    }
}
