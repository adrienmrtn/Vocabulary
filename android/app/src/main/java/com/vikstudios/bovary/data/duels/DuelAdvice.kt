package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.ExpressionCatalog
import com.vikstudios.bovary.data.ExpressionProgress
import com.vikstudios.bovary.data.Idiom
import com.vikstudios.bovary.data.Lesson
import com.vikstudios.bovary.data.LessonCatalog
import com.vikstudios.bovary.data.LessonProgress
import com.vikstudios.bovary.data.Quotes
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.Word

/** A page of the app that explains a missed question. `kind` is a key of the strings files. */
sealed interface DuelStudyItem {
    val id: String
    val kind: String
    val art: String
    val title: String
    val detail: String

    /** A word's page is free; lessons and expressions follow Explore's rule. */
    val needsPremium: Boolean

    data class OfWord(val word: Word) : DuelStudyItem {
        override val id get() = "w|" + word.text
        override val kind get() = "Word"
        override val art get() = "obj_book"
        override val title get() = word.text
        override val detail get() = word.meaning
        override val needsPremium get() = false
    }

    data class OfLesson(val lesson: Lesson) : DuelStudyItem {
        override val id get() = "l|" + lesson.id
        override val kind get() = lesson.kindLabel
        override val art get() = lesson.kindArt
        override val title get() = if (lesson.kind == Lesson.QUOTE) Quotes.wrap(lesson.quotation) else lesson.title
        override val detail get() = lesson.hand
        override val needsPremium get() = lesson.id !in LessonProgress.read
    }

    data class OfExpression(val idiom: Idiom) : DuelStudyItem {
        override val id get() = "e|" + idiom.id
        override val kind get() = "Expression"
        override val art get() = "obj_lorgnette"
        override val title get() = idiom.expression
        override val detail get() = idiom.meaning
        override val needsPremium get() = idiom.id !in ExpressionProgress.read
    }
}

/**
 * "How to improve": what a set of answers says (`DuelAdvice.swift`). A
 * question's id ends with the word, the lesson or the expression it was
 * written from, so each mistake leads straight to the page that explains it.
 */
class DuelAdvice(entries: List<DuelReviewEntry>) {
    /** `label` is a key of the strings files: "Words", "Speeches"… */
    data class Score(val label: String, val right: Int, val total: Int) {
        val share: Float get() = if (total == 0) 0f else right.toFloat() / total
    }

    /** The right answers by subject, the weakest first. */
    val scores: List<Score> = entries.groupBy { label(it.question.subject.orEmpty()) }
        .map { (label, played) -> Score(label, played.count(::isRight), played.size) }
        .sortedWith(compareBy({ it.share }, { it.label }))

    val items: List<DuelStudyItem> = entries.filterNot(::isRight).mapNotNull { item(it.question) }.distinctBy { it.id }

    private companion object {
        /** Answered right, whoever was the faster. */
        fun isRight(entry: DuelReviewEntry): Boolean =
            if (entry.question.kind == DuelQuestionKind.SLIDER) entry.playerPoint
            else entry.mine?.c != null && entry.mine.c == entry.question.correctIndex

        fun label(subject: String): String = when {
            subject == "speeches" || subject.startsWith("s_") -> "Speeches"
            subject == "quotes" || subject.startsWith("q_") -> "Quotes"
            subject == "expressions" || subject.startsWith("e_") -> "Expressions"
            else -> "Words"
        }

        /** "fr:speeches:speech_line_year:hugo-misere#q" leads to the lesson "hugo-misere". */
        fun item(question: DuelQuestion): DuelStudyItem? {
            val parts = question.id.split(":", limit = 4)
            // A duel played in another language says nothing of this one's catalogue.
            if (parts.size != 4 || parts[0] != Translations.language.code) return null
            val key = parts[3].substringBefore('#')
            when (label(parts[1])) {
                "Expressions" -> return ExpressionCatalog.all.firstOrNull { it.id == key }?.let { DuelStudyItem.OfExpression(it) }
                "Speeches", "Quotes" -> LessonCatalog.all.firstOrNull { it.id == key && !it.isWord }?.let { return DuelStudyItem.OfLesson(it) }
            }
            // Many quotations are those of the words' own pages.
            return Catalog.word(key)?.let { DuelStudyItem.OfWord(it) }
        }
    }
}
