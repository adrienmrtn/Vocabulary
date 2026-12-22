package com.vikstudios.bovary.data

import kotlinx.serialization.Serializable

/**
 * What goes further than the story of a great speech, as on iOS
 * (`SpeechAnalysis.swift`): how it came to be given, its picture looked at
 * detail by detail, its stylistic devices, and what happened next. From
 * `speech_analysis_<code>.json`, in the member's language.
 */
@Serializable
data class SpeechAnalysis(
    /** How it came to this, in a few lines. */
    val before: String? = null,
    /** What happened next. */
    val after: String? = null,
    val devices: List<Device> = emptyList(),
) {
    @Serializable
    data class Device(
        /** "Anaphore". */
        val name: String,
        /** The words of the speech where it is heard. */
        val line: String,
        /** What the figure is, then what it does here. */
        val what: String,
        val effect: String,
    )

    @Serializable
    data class Picture(val title: String, val intro: String, val details: List<Detail>, val closing: String) {
        @Serializable
        data class Detail(val title: String, val text: String)
    }

    /** Where the camera stops, as fractions of the picture: shared by every language, in `speech_spots.json`. */
    @Serializable
    data class Spot(val x: Float, val y: Float, val zoom: Float)

    @Serializable
    data class File(val speeches: Map<String, SpeechAnalysis> = emptyMap(), val pictures: Map<String, Picture> = emptyMap())

    companion object {
        private val file = LanguageFile { code ->
            readAsset("speech_analysis_$code.json") { Catalog.json.decodeFromString<File>(it) } ?: File()
        }
        private var spots: Map<String, List<Spot>>? = null

        /** For tests. */
        fun use(code: String, file: File, spots: Map<String, List<Spot>>) {
            this.file.use(code, file)
            this.spots = spots
        }

        fun of(lesson: Lesson): SpeechAnalysis? = file.current.speeches[lesson.id]

        /** The picture of a lesson with its stops, when it has been studied. */
        fun picture(asset: String): Pair<Picture, List<Spot>>? {
            val text = file.current.pictures[asset] ?: return null
            val stops = (spots ?: readAsset("speech_spots.json") { Catalog.json.decodeFromString<Map<String, List<Spot>>>(it) }
                ?.also { spots = it })?.get(asset).orEmpty()
            return (text to stops).takeIf { stops.isNotEmpty() && stops.size == text.details.size }
        }

        /**
         * The passages of a speech with its analysis: how it came to this and
         * its picture after the setting, then after the story its devices, the
         * speech itself, and what happened next.
         */
        fun enrich(lesson: Lesson, told: List<LessonStep>): List<LessonStep> {
            if (lesson.kind != Lesson.SPEECH) return told
            val analysis = of(lesson)
            val steps = told.toMutableList()
            if (!analysis?.devices.isNullOrEmpty()) {
                val reading = steps.indexOfFirst { it.type == "speech" }
                steps.add(if (reading >= 0) reading else steps.size, LessonStep(type = DEVICES))
            }
            analysis?.after?.let { steps += LessonStep(type = AFTER, text = it) }
            val opening = listOfNotNull(
                analysis?.before?.let { LessonStep(type = BEFORE, text = it) },
                picture(lesson.cover)?.let { LessonStep(type = EXPLORE, asset = lesson.cover) },
            )
            val setting = steps.indexOfFirst { it.type == "context" }.takeIf { it >= 0 } ?: steps.indexOfFirst { it.type == "title" }
            steps.addAll(setting + 1, opening)
            return steps
        }

        const val BEFORE = "before"
        const val EXPLORE = "explore"
        const val DEVICES = "devices"
        const val AFTER = "after"
    }
}
