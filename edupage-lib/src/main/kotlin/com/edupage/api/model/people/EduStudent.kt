package com.edupage.api.model.people

import java.time.LocalDateTime

class EduStudent(
    personId: Int,
    name: String,
    gender: Gender?,
    inSchoolSince: LocalDateTime?,
    val classId: Int?,
    val numberInClass: Int?
) : EduAccount(personId, name, gender, inSchoolSince, EduAccountType.STUDENT) {

    private var studentOnly: Boolean = false

    fun setStudentOnly(value: Boolean) {
        studentOnly = value
    }

    /**
     * Recipient ID for a message. EduPage's `Student-<id>` targets the student *and* their
     * parents, while `StudentOnly-<id>` targets only the student.
     */
    fun recipientId(includeParents: Boolean): String =
        if (includeParents) super.getId() else super.getId().replace("Student", "StudentOnly")

    override fun getId(): String {
        val base = super.getId()
        return if (studentOnly) base.replace("Student", "StudentOnly") else base
    }

    override fun toString(): String =
        "EduStudent(personId=$personId, name='$name', classId=$classId, numberInClass=$numberInClass)"
}

