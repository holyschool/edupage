package com.edupage.api.model.grades

import java.time.LocalDateTime
import java.time.Month

data class SubjectAverage(
    val subjectId: Int,
    val subjectName: String?,
    val average: Double?,
    val gradeCount: Int,
    val weights: Double,
    val bestGrade: Double?,
    val worstGrade: Double?,
    val lastGrade: EduGrade?,
)

data class GradeStats(
    val overallAverage: Double?,
    val totalGrades: Int,
    val weightedAverage: Double?,
    val bySubject: List<SubjectAverage>,
    val byMonth: List<MonthBucket>,
    val trend: List<EduGrade>,
    /** Mean percentage across percent/points grades, or null when there are none. */
    val percentAverage: Double? = null,
    /** Number of score (percent/points) grades included in [percentAverage]. */
    val scoreGradeCount: Int = 0,
    /** Number of verbal grades (no numeric classification value). */
    val verbalCount: Int = 0,
)

data class MonthBucket(
    val year: Int,
    val month: Month,
    val average: Double?,
    val gradeCount: Int,
)

/** Classification value of a grade, or null when it is verbal or a score (points/percent). */
fun EduGrade.classificationValue(): Double? {
    if (verbal || isScoreGrade) return null
    return when (val n = gradeN) {
        is Double -> n
        is String -> n.toDoubleOrNull() ?: SLOVAK_GRADE_MAP[n.lowercase()]
        else -> null
    }
}

fun List<EduGrade>.computeStats(): GradeStats {
    // Only true 1–5 classifications feed the average. Points and percent grades
    // (e.g. 20/23 or 86 %) are scores and must not be treated as grades.
    val classificationPairs = mapNotNull { it.classificationValue() }
        .filter { it > 0 }

    val overallAverage = classificationPairs.takeIf { it.isNotEmpty() }?.let { it.average() }

    val percentValues = mapNotNull { grade ->
        grade.percent?.takeIf { !it.isInfinite() && !it.isNaN() }
    }
    val percentAverage = percentValues.takeIf { it.isNotEmpty() }?.let { it.average() }

    val bySubject = groupBy { it.subjectId }
        .map { (id, grades) ->
            val nums = grades.mapNotNull { it.classificationValue() }
            val last = grades.maxByOrNull { it.date }
            SubjectAverage(
                subjectId = id,
                subjectName = grades.firstNotNullOfOrNull { it.subjectName },
                average = nums.takeIf { it.isNotEmpty() }?.let { it.average() },
                gradeCount = grades.size,
                weights = nums.sum(),
                bestGrade = nums.minOrNull(),
                worstGrade = nums.maxOrNull(),
                lastGrade = last,
            )
        }
        .sortedBy { it.subjectName?.lowercase() ?: "" }

    val byMonth = groupBy { it.date.year to it.date.month }
        .map { (key, grades) ->
            val nums = grades.mapNotNull { it.classificationValue() }
            MonthBucket(
                year = key.first,
                month = key.second,
                average = nums.takeIf { it.isNotEmpty() }?.let { it.average() },
                gradeCount = grades.size,
            )
        }
        .sortedWith(compareBy<MonthBucket> { it.year }.thenBy { it.month.value })

    val trend = sortedBy { it.date }
        .filter { it.classificationValue()?.let { v -> v > 0 } == true }

    return GradeStats(
        overallAverage = overallAverage,
        totalGrades = size,
        weightedAverage = overallAverage,
        bySubject = bySubject,
        byMonth = byMonth,
        trend = trend,
        percentAverage = percentAverage,
        scoreGradeCount = percentValues.size,
        verbalCount = count { it.verbal },
    ).let { stats ->
        if (trend.isEmpty()) stats.copy(overallAverage = null, weightedAverage = null)
        else stats
    }
}

private fun List<Double>.average(): Double = sum() / size
