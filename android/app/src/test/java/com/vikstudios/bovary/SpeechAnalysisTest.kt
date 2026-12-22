package com.vikstudios.bovary

import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonStep
import com.vikstudios.bovary.data.SpeechAnalysis
import com.vikstudios.bovary.ui.lessons.explorerShift
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechAnalysisTest {
    private val speech = Lesson("hugo", Lesson.SPEECH, cover = "hugo_picture")
    private val told = listOf("image", "title", "context", "text", "speech").map { LessonStep(type = it) }
    private val picture = SpeechAnalysis.Picture("T", "I", listOf(SpeechAnalysis.Picture.Detail("a", "b")), "C")
    private val spot = SpeechAnalysis.Spot(0.5f, 0.5f, 2f)

    private fun use(spots: List<SpeechAnalysis.Spot>) = SpeechAnalysis.use("en", SpeechAnalysis.File(
        mapOf("hugo" to SpeechAnalysis("before", "after", listOf(SpeechAnalysis.Device("n", "l", "w", "e")))),
        mapOf("hugo_picture" to picture)), mapOf("hugo_picture" to spots))

    private fun types(steps: List<LessonStep>) = steps.map { it.type }

    @After fun reset() = SpeechAnalysis.use("en", SpeechAnalysis.File(), emptyMap())

    @Test fun aSpeechGoesFurtherAroundItsStory() {
        use(listOf(spot))
        assertEquals(listOf("image", "title", "context", "before", "explore", "text", "devices", "speech", "after"),
            types(SpeechAnalysis.enrich(speech, told)))
        // Without a setting, right after the title; without either, first.
        assertEquals(listOf("title", "before", "explore", "text", "devices", "after"),
            types(SpeechAnalysis.enrich(speech, listOf(LessonStep(type = "title"), LessonStep(type = "text")))))
        assertEquals(listOf("before", "explore", "text", "devices", "after"),
            types(SpeechAnalysis.enrich(speech, listOf(LessonStep(type = "text")))))
    }

    @Test fun aPictureNeedsAsManyStopsAsDetails() {
        use(listOf(spot, spot))
        assertNull(SpeechAnalysis.picture("hugo_picture"))
        assertNull(SpeechAnalysis.picture("unknown"))
    }

    @Test fun withoutAnalysisTheLessonIsUnchanged() {
        assertEquals(told, SpeechAnalysis.enrich(speech, told))
        use(listOf(spot))
        assertEquals(told, SpeechAnalysis.enrich(speech.copy(kind = Lesson.QUOTE), told))
    }

    @Test fun theCameraNeverLeavesThePicture() {
        assertEquals(0f, explorerShift(0.5f, 100f, 100f, 2f), 0.01f)
        assertEquals(20f, explorerShift(0.4f, 100f, 100f, 2f), 0.01f)
        // A corner: the picture's edge stops at the frame's.
        assertEquals(50f, explorerShift(0f, 100f, 100f, 2f), 0.01f)
        assertEquals(-50f, explorerShift(1f, 100f, 100f, 2f), 0.01f)
        // Narrower than its frame even when zoomed: it stays in the middle.
        assertEquals(0f, explorerShift(0f, 40f, 100f, 2f), 0.01f)
    }
}
