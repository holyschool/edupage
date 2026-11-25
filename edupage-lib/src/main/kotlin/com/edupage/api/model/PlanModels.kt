package com.edupage.api.model

/**
 * A topic in a subject plan (curriculum). Mirrors the read-only `PlanBrowser` data
 * used by the EduPage web app: [done] is the "taught" flag, [plannedLessons] and
 * [taughtLessons] are the lesson counts, and [lastTaught] is the last date the
 * topic was covered.
 */
data class PlanTopic(
    val topicId: Int? = null,
    val name: String,
    val chapterId: Int? = null,
    val done: Boolean = false,
    val plannedLessons: Int? = null,
    val taughtLessons: Int? = null,
    val lastTaught: String? = null,
    val materials: List<PlanMaterial> = emptyList(),
)

/** A chapter (grade/theme group) that plan topics belong to. */
data class PlanChapter(
    val chapterId: Int? = null,
    val name: String? = null,
    val numCards: Int? = null,
)

/**
 * A test, presentation or other material linked to a plan topic. [objectId] is the
 * id accepted by [com.edupage.api.Edupage.getMaterialFiles].
 */
data class PlanMaterial(
    val objectId: String? = null,
    val topicId: Int? = null,
    val kind: String? = null,
    val materialType: Int? = null,
    val name: String? = null,
)

/** A real file (usually a `.pptx`) embedded in a plan material. */
data class PlanMaterialFile(
    val name: String,
    val src: String,
)

/** The topic tree of a single subject plan. */
data class CurriculumPlan(
    val planId: Int? = null,
    val topics: List<PlanTopic> = emptyList(),
    val chapters: List<PlanChapter> = emptyList(),
)