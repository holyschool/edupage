package com.wiffles.edupage.ui.messages

/**
 * A selectable group of EduPage message recipients.
 *
 * EduPage accepts group tokens in the timeline form's `selectedUser` field:
 *  - `*`                         whole school
 *  - `Trieda-<id>`               whole class (students and their parents)
 *  - `StudTrieda-<id>`           students of the class only
 *  - `Student*` / `StudentOnly*` all students (with / without parents)
 *  - `Ucitel*`                   all teachers
 *
 * A grade group joins the class tokens of every class in that grade with `;`.
 * Class ids in the API are negative; the message tokens use the absolute value.
 */
data class BatchGroup(
    val id: String,
    val title: String,
    /** Token(s) used when parents should receive the message too. */
    val withParentsToken: String,
    /** Students-only token(s), or null when the group has no such variant. */
    val studentsOnlyToken: String?,
    /** Names of the people we can list locally for the confirmation sheet. */
    val memberNames: List<String>,
    val memberKind: BatchMemberKind,
    val category: BatchCategory,
) {
    val hasParentsVariant: Boolean get() = studentsOnlyToken != null

    val memberCount: Int get() = memberNames.size

    fun tokenFor(includeParents: Boolean): String =
        if (includeParents || studentsOnlyToken == null) withParentsToken else studentsOnlyToken
}

enum class BatchMemberKind { STUDENTS, TEACHERS, MIXED }

enum class BatchCategory { SCHOOL, GRADE, CLASS }

sealed interface BatchGroupsState {
    object Idle : BatchGroupsState
    object Loading : BatchGroupsState
    data class Ready(val groups: List<BatchGroup>) : BatchGroupsState
    data class Error(val message: String) : BatchGroupsState
}

/** Roman numerals used by Czech/Slovak class names such as "IX. třída" or "I.A třída". */
private val ROMAN_GRADE = Regex("""^\s*(X{0,3})(IX|IV|V?I{0,3})\s*[.\s]""", RegexOption.IGNORE_CASE)

/**
 * Best-effort grade for a class whose `grade` field is empty. EduPage usually fills `grade`
 * itself; this only covers older/renamed classes, so a null result is perfectly fine.
 */
internal fun gradeFromClassName(name: String?): Int? {
    if (name.isNullOrBlank()) return null
    val match = ROMAN_GRADE.find(name) ?: return null
    val roman = (match.groupValues[1] + match.groupValues[2]).uppercase()
    if (roman.isEmpty()) return null
    var total = 0
    var previous = 0
    for (char in roman.reversed()) {
        val value = when (char) {
            'I' -> 1
            'V' -> 5
            'X' -> 10
            else -> return null
        }
        total += if (value < previous) -value else value
        previous = maxOf(previous, value)
    }
    return total.takeIf { it > 0 }
}