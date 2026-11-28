package com.wiffles.edupage.data

import android.content.Context
import android.util.Log
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanChapter
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanTopic
import com.edupage.api.model.SchoolPlan
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

private data class CachedSchoolPlan(
    val planId: Int,
    val subjectId: Int? = null,
    val subjectName: String? = null,
    val teacherId: Int? = null,
    val teacherName: String? = null,
    val year: Int? = null,
    val seasonId: String? = null,
    val name: String? = null,
    val className: String? = null,
    val topicsCount: Int = 0,
    val taughtCount: Int = 0,
    val standardsCount: Int = 0,
    val isPublic: Boolean = false,
    val isValid: Boolean = false,
)

private data class CachedPlansFile(
    val fetchedAtMs: Long,
    val plans: List<CachedSchoolPlan>,
)

private data class CachedPlanMaterial(
    val objectId: String? = null,
    val topicId: Int? = null,
    val kind: String? = null,
    val materialType: Int? = null,
    val name: String? = null,
)

private data class CachedPlanTopic(
    val topicId: Int? = null,
    val name: String,
    val chapterId: Int? = null,
    val done: Boolean = false,
    val plannedLessons: Int? = null,
    val taughtLessons: Int? = null,
    val lastTaught: String? = null,
    val materials: List<CachedPlanMaterial> = emptyList(),
)

private data class CachedPlanChapter(
    val chapterId: Int? = null,
    val name: String? = null,
    val numCards: Int? = null,
)

private data class CachedPlanDetailFile(
    val fetchedAtMs: Long,
    val planId: Int,
    val chapters: List<CachedPlanChapter> = emptyList(),
    val topics: List<CachedPlanTopic> = emptyList(),
)

/**
 * On-device cache for the curriculum ("Plans") tab: the subject-plan list and the topic
 * tree of every opened plan. The quick action can therefore show the last known curriculum
 * immediately and offline, while a background refresh updates it.
 */
@Singleton
class CurriculumCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        private const val TAG = "CurriculumCache"
        private const val PLANS_FILE = "curriculum_plans.json"
        private const val DETAIL_PREFIX = "curriculum_plan_"
        const val STALE_MS = 24L * 60 * 60 * 1_000
    }

    private val gson = Gson()
    private val plansFile: File get() = File(context.filesDir, PLANS_FILE)

    fun savePlans(plans: List<SchoolPlan>) {
        val cached = plans.map { it.toCached() }
        val payload = CachedPlansFile(
            fetchedAtMs = System.currentTimeMillis(),
            plans = cached,
        )
        runCatching { plansFile.writeText(gson.toJson(payload)) }
            .onFailure { Log.e(TAG, "failed to write plan list: ${it.message}", it) }
    }

    fun loadPlans(): Pair<List<SchoolPlan>, Boolean>? {
        if (!plansFile.exists()) return null
        return try {
            val type = object : TypeToken<CachedPlansFile>() {}.type
            val payload: CachedPlansFile = gson.fromJson(plansFile.readText(), type)
            val plans = payload.plans.map { it.toSchoolPlan() }
            val stale = System.currentTimeMillis() - payload.fetchedAtMs > STALE_MS
            plans to stale
        } catch (e: Exception) {
            Log.e(TAG, "failed to read plan list: ${e.message}", e)
            null
        }
    }

    fun savePlan(plan: CurriculumPlan) {
        val planId = plan.planId ?: return
        val payload = CachedPlanDetailFile(
            fetchedAtMs = System.currentTimeMillis(),
            planId = planId,
            chapters = plan.chapters.map {
                CachedPlanChapter(it.chapterId, it.name, it.numCards)
            },
            topics = plan.topics.map { topic ->
                CachedPlanTopic(
                    topicId = topic.topicId,
                    name = topic.name,
                    chapterId = topic.chapterId,
                    done = topic.done,
                    plannedLessons = topic.plannedLessons,
                    taughtLessons = topic.taughtLessons,
                    lastTaught = topic.lastTaught,
                    materials = topic.materials.map {
                        CachedPlanMaterial(
                            objectId = it.objectId,
                            topicId = it.topicId,
                            kind = it.kind,
                            materialType = it.materialType,
                            name = it.name,
                        )
                    },
                )
            },
        )
        runCatching {
            detailFile(planId).writeText(gson.toJson(payload))
        }.onFailure { Log.e(TAG, "failed to write plan $planId: ${it.message}", it) }
    }

    fun loadPlan(planId: Int): CurriculumPlan? {
        val file = detailFile(planId)
        if (!file.exists()) return null
        return try {
            val type = object : TypeToken<CachedPlanDetailFile>() {}.type
            val payload: CachedPlanDetailFile = gson.fromJson(file.readText(), type)
            CurriculumPlan(
                planId = payload.planId,
                chapters = payload.chapters.map {
                    PlanChapter(it.chapterId, it.name, it.numCards)
                },
                topics = payload.topics.map { topic ->
                    PlanTopic(
                        topicId = topic.topicId,
                        name = topic.name,
                        chapterId = topic.chapterId,
                        done = topic.done,
                        plannedLessons = topic.plannedLessons,
                        taughtLessons = topic.taughtLessons,
                        lastTaught = topic.lastTaught,
                        materials = topic.materials.map {
                            PlanMaterial(
                                objectId = it.objectId,
                                topicId = it.topicId,
                                kind = it.kind,
                                materialType = it.materialType,
                                name = it.name,
                            )
                        },
                    )
                },
            )
        } catch (e: Exception) {
            Log.e(TAG, "failed to read plan $planId: ${e.message}", e)
            null
        }
    }

    fun clear() {
        plansFile.delete()
        context.filesDir.listFiles()
            ?.filter { it.name.startsWith(DETAIL_PREFIX) }
            ?.forEach { it.delete() }
    }

    private fun detailFile(planId: Int): File =
        File(context.filesDir, "$DETAIL_PREFIX$planId.json")

    private fun SchoolPlan.toCached() = CachedSchoolPlan(
        planId = planId,
        subjectId = subjectId,
        subjectName = subjectName,
        teacherId = teacherId,
        teacherName = teacherName,
        year = year,
        seasonId = seasonId,
        name = name,
        className = className,
        topicsCount = topicsCount,
        taughtCount = taughtCount,
        standardsCount = standardsCount,
        isPublic = isPublic,
        isValid = isValid,
    )

    private fun CachedSchoolPlan.toSchoolPlan() = SchoolPlan(
        planId = planId,
        subjectId = subjectId,
        subjectName = subjectName,
        teacherId = teacherId,
        teacherName = teacherName,
        year = year,
        seasonId = seasonId,
        name = name,
        className = className,
        topicsCount = topicsCount,
        taughtCount = taughtCount,
        standardsCount = standardsCount,
        isPublic = isPublic,
        isValid = isValid,
    )
}