package com.edupage.api.model.grades

import com.edupage.api.model.people.EduTeacher
import java.time.LocalDateTime

enum class Term(val value: String) {
    FIRST("P1"),
    SECOND("P2")
}

val SLOVAK_GRADE_MAP: Map<String, Double> = mapOf(
    "1" to 1.0,
    "2" to 2.0,
    "3" to 3.0,
    "4" to 4.0,
    "5" to 5.0,

    "v" to 1.0,
    "ch" to 2.0,
    "d" to 3.0,
    "ds" to 4.0,
    "n" to 5.0,

    "m" to 5.0,
    "p" to 1.0,
)

data class EduGrade(
    val eventId: Int,
    val title: String,

    val gradeN: Any?,
    val comment: String?,
    val date: LocalDateTime,
    val subjectId: Int,
    val subjectName: String?,
    val teacher: EduTeacher?,
    val maxPoints: Double?,
    val moreDetails: List<String>?,
    val importance: Double?,
    val verbal: Boolean,
    val percent: Double?,
    val classGradeAvg: Double?,
    /** Raw EduPage grade type (`p_typ_udalosti`): 1 = classification, 2 = points, 3 = percent. */
    val gradeType: Int? = null,
) {
    /**
     * A scored grade (points or percent). Its raw value is a score, not a 1–5
     * classification, so it must never be averaged or coloured like one.
     */
    val isScoreGrade: Boolean
        get() = gradeType == 2 || gradeType == 3 || (maxPoints ?: 0.0) > 0.0

    /** Percent grade (type 3): the score is already presented as a percentage. */
    val isPercentGrade: Boolean
        get() = gradeType == 3 || (gradeType == null && isScoreGrade && maxPoints == 100.0)
}

