package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.Eqap
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.exceptions.RequestError
import com.edupage.api.model.CurriculumPlan
import com.edupage.api.model.PlanChapter
import com.edupage.api.model.PlanMaterial
import com.edupage.api.model.PlanMaterialFile
import com.edupage.api.model.PlanTopic
import com.edupage.api.model.SchoolPlan
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

internal class Plans(private val session: EdupageSession) {

    private val formType = "application/x-www-form-urlencoded".toMediaType()

    private fun JsonObject.str(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull) return null
        return try { el.asString } catch (_: Exception) { null }
    }

    private fun JsonObject.int(key: String): Int? = str(key)?.toIntOrNull()

    private fun JsonObject.strList(key: String): List<String> = runCatching {
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.asString } ?: emptyList()
    }.getOrElse { emptyList() }

    suspend fun getPlans(): List<SchoolPlan> = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val dbi = session.data?.getAsJsonObject("dbi") ?: return@withContext emptyList()
        val plans = dbi.getAsJsonObject("plans") ?: return@withContext emptyList()

        val subjects = dbi.getAsJsonObject("subjects")
        val teachers = dbi.getAsJsonObject("teachers")
        val classes = dbi.getAsJsonObject("classes")

        plans.entrySet().mapNotNull { (key, value) ->
            if (value == null || value.isJsonNull) return@mapNotNull null
            val p = try { value.asJsonObject } catch (_: Exception) { return@mapNotNull null }
            val planId = p.str("planid")?.toIntOrNull()
                ?: key.toIntOrNull()
                ?: return@mapNotNull null

            val subjectId = p.str("predmetid")?.toIntOrNull()
            val subjectName = subjectId?.let { subjects?.getAsJsonObject(it.toString())
                ?.let { s -> s.str("name") ?: s.str("short") } }

            val teacherId = p.str("ucitelid")?.toIntOrNull() ?: p.strList("ucitelids").firstOrNull()?.toIntOrNull()
            val teacherName = teacherId?.let {
                val t = teachers?.getAsJsonObject(it.toString())
                    ?: teachers?.getAsJsonObject((-it).toString())
                t?.let { tr -> "${tr.str("firstname").orEmpty()} ${tr.str("lastname").orEmpty()}".trim().ifEmpty { null } }
            }

            val classIds = p.strList("triedy")
            val className = classIds.firstOrNull()?.let { c ->
                classes?.getAsJsonObject(c)?.let { cl -> cl.str("name") ?: cl.str("short") }
            }

            SchoolPlan(
                planId = planId,
                subjectId = subjectId,
                subjectName = subjectName,
                teacherId = teacherId,
                teacherName = teacherName,
                year = p.str("rok")?.toIntOrNull(),
                seasonId = p.str("obdobie"),
                name = p.str("nazovPlanu") ?: subjectName,
                className = className,
                topicsCount = p.int("countTopics") ?: 0,
                taughtCount = p.int("countTaught") ?: 0,
                standardsCount = p.int("countStandards") ?: 0,
                isPublic = p.str("zverejnit_studentom") == "1",
                isValid = p.str("valid") == "1",
            )
        }
    }

    // ---------------------------------------------------------------------------------------
    // Plan browser (curricula, topics, materials) — a Kotlin port of the Python
    // `edupage_api.plans` module. Only the read-only `getData` endpoints are used.
    // ---------------------------------------------------------------------------------------

    private val arrayKeys = setOf("courses", "plans", "objekty")

    private fun JsonElement?.stringOrNull(): String? = when {
        this == null || isJsonNull -> null
        isJsonPrimitive -> try { asString } catch (_: Exception) { null }
        else -> null
    }

    private fun JsonElement?.intOrNull(): Int? {
        if (this == null || isJsonNull) return null
        val text = try { if (isJsonPrimitive) asString else null } catch (_: Exception) { null }
        return text?.toIntOrNull()
    }

    private fun JsonElement?.boolValue(): Boolean {
        if (this == null || isJsonNull) return false
        return try {
            val primitive = asJsonPrimitive
            when {
                primitive.isBoolean -> primitive.asBoolean
                primitive.isNumber -> primitive.asInt != 0
                else -> primitive.asString.trim().lowercase() in
                    setOf("1", "true", "yes", "y", "ano", "áno")
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun JsonObject.firstValue(vararg keys: String): JsonElement? {
        for (key in keys) {
            val value = get(key)
            if (value != null && !value.isJsonNull) return value
        }
        return null
    }

    private fun JsonElement?.labelOrNull(): String? {
        if (this == null || isJsonNull) return null
        if (isJsonObject) {
            return asJsonObject.firstValue("name", "nazov", "title", "short", "skratka")
                ?.stringOrNull()
        }
        return stringOrNull()
    }

    private fun iterItems(element: JsonElement?): List<JsonObject> {
        if (element == null || element.isJsonNull) return emptyList()
        val out = mutableListOf<JsonObject>()
        when {
            element.isJsonArray -> element.asJsonArray.forEach { item ->
                if (item != null && item.isJsonObject) out.add(item.asJsonObject)
            }
            element.isJsonObject -> element.asJsonObject.entrySet().forEach { (key, value) ->
                if (value != null && value.isJsonObject) {
                    val item = value.asJsonObject
                    if (!item.has("id")) item.addProperty("id", key)
                    out.add(item)
                }
            }
        }
        return out
    }

    private fun extract(payload: JsonElement, key: String): JsonElement? {
        if (payload.isJsonArray) return if (key in arrayKeys) payload else null
        if (!payload.isJsonObject) return null
        val obj = payload.asJsonObject
        obj.get(key)?.takeIf { !it.isJsonNull }?.let { return it }
        for (wrapper in listOf("data", "result", "response")) {
            val nested = obj.get(wrapper)
            if (nested != null && nested.isJsonObject) {
                nested.asJsonObject.get(key)?.takeIf { !it.isJsonNull }?.let { return it }
            }
        }
        return null
    }

    private suspend fun post(url: String, body: String): JsonElement? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .post(body.toRequestBody(formType))
            .build()
        session.httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) return@use null
            val decoded = runCatching { Eqap.decodeResponse(text) }.getOrNull().orEmpty()
            if (decoded.isBlank()) return@use null
            runCatching { JsonParser.parseString(decoded) }.getOrNull()
        }
    }

    private suspend fun request(
        cmd: String,
        form: Map<String, String>,
        vararg expectedKeys: String,
        action: String = "getData",
    ): JsonElement {
        val url = "https://${session.subdomain}.edupage.org/elearning/?cmd=$cmd&akcia=$action"
        val clean = form.mapValues { it.value }
        val plain = clean.entries.joinToString("&") { (key, value) ->
            "${Eqap.quote(key)}=${Eqap.quote(value)}"
        }
        val encoded = Eqap.encodeRequestBody(clean)

        var payload: JsonElement? = null
        // EduPage sometimes answers with a valid but empty object when the body is not
        // eqap/eqz-encoded, so retry with the encoded body when the expected key is missing.
        for (body in listOf(plain, encoded)) {
            val candidate = post(url, body) ?: continue
            payload = candidate
            if (expectedKeys.isEmpty() || expectedKeys.any { extract(candidate, it) != null }) {
                return candidate
            }
        }
        return payload ?: throw RequestError("Edupage returned an unreadable response for $cmd.")
    }

    private fun bootstrapPlanId(): Int? {
        val dbi = session.data?.getAsJsonObject("dbi") ?: return null
        val planIds = dbi.get("planids")
        if (planIds != null && planIds.isJsonArray) {
            planIds.asJsonArray.firstOrNull()?.intOrNull()?.let { return it }
        }
        val plans = dbi.get("plans")
        if (plans != null && plans.isJsonObject) {
            plans.asJsonObject.keySet().firstOrNull()?.toIntOrNull()?.let { return it }
        }
        if (plans != null && plans.isJsonArray) {
            plans.asJsonArray.firstOrNull()?.let { first ->
                if (first.isJsonObject) {
                    first.asJsonObject.firstValue("planid", "planId", "id")?.intOrNull()
                } else {
                    first.intOrNull()
                }
            }?.let { return it }
        }
        return null
    }

    private fun parseTopic(raw: JsonObject): PlanTopic = PlanTopic(
        topicId = raw.firstValue("titleid", "temaid", "temaId", "id")?.intOrNull(),
        name = raw.firstValue("name", "nazov", "title", "tema")?.stringOrNull().orEmpty(),
        chapterId = raw.firstValue("gradeid", "chapterid", "chapterId")?.intOrNull(),
        done = raw.firstValue("done", "oducena", "taught").boolValue(),
        plannedLessons = raw.firstValue("plannedLessons", "planovaneHodiny")?.intOrNull(),
        taughtLessons = raw.firstValue("taughtLessons", "oduceneHodinyPocet")?.intOrNull(),
        lastTaught = raw.firstValue("lastTaught", "posledneOducene")?.stringOrNull(),
    )

    private fun parseChapter(raw: JsonObject): PlanChapter = PlanChapter(
        chapterId = raw.firstValue("gradeid", "chapterid", "chapterId", "id")?.intOrNull(),
        name = raw.firstValue("name", "nazov", "title")?.stringOrNull(),
        numCards = raw.firstValue("numCards", "pocetKariet")?.intOrNull(),
    )

    private fun parseMaterial(raw: JsonObject): PlanMaterial = PlanMaterial(
        objectId = raw.firstValue("testid", "objektid", "objectid", "id")?.stringOrNull(),
        topicId = raw.firstValue("temaid", "temaId")?.intOrNull(),
        kind = raw.firstValue("typ", "type")?.stringOrNull(),
        materialType = raw.firstValue("testyp", "etestType", "etesttype")?.intOrNull(),
        name = raw.firstValue("name", "nazov", "title", "testnazov")?.stringOrNull(),
    )

    /** All subject plans, using the plan id from login data as the browser bootstrap. */
    suspend fun getPlanCourses(): List<SchoolPlan> {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val bootstrap = bootstrapPlanId()
        val form = if (bootstrap != null) mapOf("planid" to bootstrap.toString()) else emptyMap()
        val payload = request("PlanBrowser", form, "courses", "plans")
        val courses = extract(payload, "courses") ?: extract(payload, "plans") ?: return emptyList()
        return iterItems(courses).mapNotNull { raw ->
            val planId = raw.firstValue("planid", "planId", "id")?.intOrNull() ?: return@mapNotNull null
            val subjectName = raw.firstValue(
                "predmetMeno", "subject", "predmet", "predmet_meno",
            )?.labelOrNull()
            val className = raw.firstValue(
                "triedaMeno", "class", "trieda", "className",
            )?.labelOrNull()
            val teacherName = raw.firstValue("teachers", "ucitelia", "menaUcitelov")
                ?.let { element ->
                    val direct = element.takeIf { it.isJsonArray }?.asJsonArray
                        ?.mapNotNull { it.stringOrNull() }
                        .orEmpty()
                    direct.firstOrNull()
                }
            SchoolPlan(
                planId = planId,
                subjectName = subjectName,
                teacherName = teacherName,
                className = className,
                name = raw.firstValue("name", "nazov")?.stringOrNull() ?: subjectName,
                year = raw.firstValue("rok", "year")?.intOrNull(),
            )
        }
    }

    suspend fun getPlan(planId: Int, includeMaterials: Boolean = false): CurriculumPlan? {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val payload = request(
            "PlanBrowser",
            mapOf("planid" to planId.toString()),
            "titlesPlan",
            "chaptersPlan",
        )
        val topics = extract(payload, "titlesPlan")
        val chapters = extract(payload, "chaptersPlan")
        if (topics == null && chapters == null) return null

        var plan = CurriculumPlan(
            planId = planId,
            topics = iterItems(topics).map(::parseTopic),
            chapters = iterItems(chapters).map(::parseChapter),
        )

        if (includeMaterials) {
            val materials = getPlanMaterials(planId).orEmpty().groupBy { it.topicId }
            plan = plan.copy(
                topics = plan.topics.map { topic ->
                    topic.copy(materials = materials[topic.topicId].orEmpty())
                },
            )
        }
        return plan
    }

    suspend fun getPlanMaterials(planId: Int): List<PlanMaterial>? {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val payload = request(
            "CompetenceSelector",
            mapOf(
                "subjectid" to "planid:$planId",
                "planid" to planId.toString(),
            ),
            "objekty",
        )
        val objects = extract(payload, "objekty") ?: return null
        return iterItems(objects).map(::parseMaterial)
    }

    suspend fun getMaterial(testId: String): JsonObject? {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val payload = request(
            "MaterialPlayer",
            mapOf("testid" to testId),
            "materialData",
            action = "getETestData",
        )
        val material = extract(payload, "materialData")
        return material?.takeIf { it.isJsonObject }?.asJsonObject
    }

    suspend fun getMaterialFiles(testId: String): List<PlanMaterialFile>? {
        val material = getMaterial(testId) ?: return null
        return extractMaterialFiles(material)
    }

    suspend fun downloadMaterialFile(src: String, destination: File): File = withContext(Dispatchers.IO) {
        if (!src.startsWith("/") || src.startsWith("//") || "://" in src) {
            throw RequestError("Invalid material file path.")
        }
        val url = "https://${session.subdomain}.edupage.org$src"
        val request = Request.Builder().url(url).get().build()
        // A presentation can be several megabytes, so allow a generous read timeout just for
        // the download while sharing the session's cookie jar and connection pool.
        val client = session.httpClient.newBuilder()
            .readTimeout(300, TimeUnit.SECONDS)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.code != 200) {
                    throw RequestError("Failed to download the material file (HTTP ${response.code}).")
                }
                val body = response.body ?: throw RequestError("Empty material file response.")
                destination.parentFile?.mkdirs()
                destination.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
        } catch (e: Exception) {
            // Never leave a truncated file behind: the UI reuses cached files by size.
            destination.delete()
            throw e
        }
        destination
    }
}

/** Find the real files (usually a `.pptx`) embedded in a material's card widgets. */
internal fun extractMaterialFiles(material: JsonObject): List<PlanMaterialFile> {
    val files = mutableListOf<PlanMaterialFile>()
    val seen = mutableSetOf<Pair<String, String>>()
    collectMaterialFiles(material.get("cardsData"), files, seen)
    return files
}

private fun collectMaterialFiles(
    node: JsonElement?,
    files: MutableList<PlanMaterialFile>,
    seen: MutableSet<Pair<String, String>>,
) {
    if (node == null || node.isJsonNull) return

    if (node.isJsonPrimitive) {
        val text = node.asString.trim()
        if (!text.startsWith("{") && !text.startsWith("[")) return
        val parsed = runCatching { JsonParser.parseString(text) }.getOrNull() ?: return
        collectMaterialFiles(parsed, files, seen)
        return
    }

    if (node.isJsonArray) {
        node.asJsonArray.forEach { collectMaterialFiles(it, files, seen) }
        return
    }

    if (!node.isJsonObject) return
    val obj = node.asJsonObject

    if (obj.get("widgetClass")?.takeIf { it.isJsonPrimitive }?.asString == "FileETestWidget") {
        val props = obj.get("props")?.takeIf { it.isJsonObject }?.asJsonObject
        val fileArray = props?.get("files")?.takeIf { it.isJsonArray }?.asJsonArray
        fileArray?.forEach { item ->
            val file = item?.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val src = file.get("src")?.takeIf { it.isJsonPrimitive }?.asString
                ?.takeIf { it.isNotBlank() } ?: return@forEach
            val name = file.get("name")?.takeIf { it.isJsonPrimitive }?.asString
                ?.takeIf { it.isNotBlank() } ?: "file"
            if (seen.add(src to name)) files.add(PlanMaterialFile(name = name, src = src))
        }
    }

    obj.entrySet().forEach { (_, value) -> collectMaterialFiles(value, files, seen) }
}