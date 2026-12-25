package com.edupage.api.model

import java.time.LocalDate
import java.time.LocalDateTime

enum class AbsenceStatus {
    EXCUSED,
    UNEXCUSED,
    UNKNOWN
}

data class Absence(
    val timelineId: Int,
    val status: AbsenceStatus,
    val date: LocalDateTime?,
    val lessonInfo: String?,
    val text: String?,
    val excuseReason: String?,
    val absentLessons: Int = 1,
    val excusedLessons: Int = 0,
    val unexcusedLessons: Int = 0,
)

/** A read-only absence note / written excuse from the timeline. */
data class AbsenceNote(
    val noteId: Int,
    val status: AbsenceStatus,
    val date: LocalDateTime?,
    val text: String?,
    val reason: String?,
    val rawType: String? = null,
    val authorName: String? = null,
) {
    val isExcused: Boolean get() = status == AbsenceStatus.EXCUSED
}

