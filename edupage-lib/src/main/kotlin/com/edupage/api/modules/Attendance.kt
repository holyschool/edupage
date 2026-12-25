package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.exceptions.MissingDataException
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.Absence
import com.edupage.api.model.AbsenceNote
import com.edupage.api.model.AbsenceStatus
import com.edupage.api.model.TimelineEvent
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.time.LocalDate

internal class Attendance(private val session: EdupageSession) {

    private val ABSENCE_TYPES = setOf(
        "ospravedlnenka", "ospravedlnenka_reminder",
        "student_absent", "absence_note", "zameskane",
    )

    fun fromTimeline(events: List<TimelineEvent>): List<Absence> {
        return events
            .filter { it.type?.lowercase() in ABSENCE_TYPES }
            .map { event ->
                val excused = event.type?.lowercase()?.startsWith("ospravedlnenka") == true
                    || event.type?.lowercase() == "absence_note"
                Absence(
                    timelineId = event.timelineId,
                    status = if (excused) AbsenceStatus.EXCUSED else AbsenceStatus.UNEXCUSED,
                    date = event.timestamp,
                    lessonInfo = null,
                    text = event.text,
                    excuseReason = event.title,
                    absentLessons = 1,
                    excusedLessons = if (excused) 1 else 0,
                    unexcusedLessons = if (excused) 0 else 1,
                )
            }
            .sortedByDescending { it.date }
    }

    fun totalCount(events: List<TimelineEvent>): Int = fromTimeline(events).size

    fun excusedCount(events: List<TimelineEvent>): Int =
        fromTimeline(events).count { it.status == AbsenceStatus.EXCUSED }

    fun unexcusedCount(events: List<TimelineEvent>): Int =
        fromTimeline(events).count { it.status == AbsenceStatus.UNEXCUSED }

    /**
     * Load the attendance summary from EduPage's attendance endpoint.
     *
     * The timeline only carries `student_absent` / `ospravedlnenka`
     * notifications, which are not a reliable count (they can be repeated,
     * split per lesson, or missing entirely). The attendance page aggregates
     * the real per-day lesson counts instead.
     */
    suspend fun getAbsences(dateFrom: LocalDate): List<Absence> = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()

        val subdomain = session.subdomain
            ?: throw MissingDataException("Missing school subdomain")
        val request = Request.Builder()
            .url("https://$subdomain.edupage.org/dashboard/eb.php?mode=attendance")
            .get()
            .build()

        val html = session.httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw MissingDataException(
                    "Could not load attendance (HTTP ${response.code})"
                )
            }
            response.body?.string()
                ?: throw MissingDataException("Empty attendance response")
        }

        val payload = parseAttendancePayload(html)
        val dateStats = payload.get("dateStats")
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return@withContext emptyList()

        val studentKey = selectStudentKey(payload, dateStats)
            ?: return@withContext emptyList()
        val days = dateStats.get(studentKey)
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return@withContext emptyList()

        days.entrySet().mapNotNull { (day, value) ->
            val stats = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val absent = stats.intOrDefault("absent")
            if (absent <= 0) return@mapNotNull null

            val date = runCatching { LocalDate.parse(day) }.getOrNull()
                ?: return@mapNotNull null
            if (date.isBefore(dateFrom)) return@mapNotNull null

            val unexcused = stats.intOrDefault("unexcused")
            val excused = stats.intOrDefault("excused")

            Absence(
                timelineId = date.toEpochDay().toInt(),
                status = if (unexcused > 0) AbsenceStatus.UNEXCUSED else AbsenceStatus.EXCUSED,
                date = date.atStartOfDay(),
                lessonInfo = stats.stringOrNull("lessonInfo")
                    ?: stats.stringOrNull("lessons")
                    ?: stats.stringOrNull("info"),
                text = stats.stringOrNull("text"),
                excuseReason = stats.stringOrNull("reason")
                    ?: stats.stringOrNull("excuse"),
                absentLessons = absent,
                excusedLessons = excused,
                unexcusedLessons = unexcused,
            )
        }.sortedByDescending { it.date }
    }

    /**
     * Read the absence notes / written excuses from the timeline. They are not part of the
     * aggregated attendance page, so this is a separate read of [dateFrom]..now.
     */
    suspend fun getAbsenceNotes(dateFrom: LocalDate): List<AbsenceNote> = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        Timeline(session)
            .getTimelineHistory(dateFrom)
            .asSequence()
            .filter { it.type?.trim()?.lowercase() in ABSENCE_TYPES }
            .mapNotNull { parseNote(it) }
            .sortedByDescending { it.date }
            .toList()
    }

    private fun parseNote(event: TimelineEvent): AbsenceNote? {
        val data = event.additionalData
        val rawType = event.type?.trim()?.lowercase()
        val status = if (rawType?.startsWith("ospravedlnenka") == true || rawType == "absence_note") {
            AbsenceStatus.EXCUSED
        } else {
            AbsenceStatus.UNEXCUSED
        }

        var reason = data?.stringOrNull("title")
            ?: data?.stringOrNull("nazov")
            ?: data?.stringOrNull("reason")
            ?: data?.stringOrNull("dovod")
            ?: data?.stringOrNull("excuse")
            ?: data?.stringOrNull("ospravedlnenie")
        var text = data?.stringOrNull("messageContent") ?: event.text?.stripHtml()
        if (reason.isNullOrBlank() && !text.isNullOrBlank()) reason = text
        if (text.isNullOrBlank() && !reason.isNullOrBlank()) text = reason
        if (text.isNullOrBlank() && reason.isNullOrBlank()) return null

        return AbsenceNote(
            noteId = event.timelineId,
            status = status,
            date = event.eventTime ?: event.timestamp,
            text = text?.takeIf { it.isNotBlank() },
            reason = reason?.takeIf { it.isNotBlank() },
            rawType = event.type,
            authorName = event.authorName?.takeIf { it.isNotBlank() },
        )
    }

    private fun String.stripHtml(): String =
        replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]*>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()

    private fun parseAttendancePayload(html: String): JsonObject {
        val marker = "ASC.requireAsync(\"/dashboard/dochadzka.js#initZiak\").then"
        if (!html.contains(marker)) {
            throw MissingDataException("Unexpected attendance response")
        }

        val afterMarker = html.substringAfter(marker)
        val prefix = Regex("""^\(function\(f\)\{return f\(gi\d+,gi\d+,""")
            .find(afterMarker)
            ?: throw MissingDataException("Unexpected attendance response")

        var body = afterMarker.substring(prefix.range.last + 1)
        val payloadEnd = body.indexOf("],true);});")
        if (payloadEnd < 0) throw MissingDataException("Unexpected attendance response")
        body = body.substring(0, payloadEnd)

        // The JSON is followed by the list of student ids, e.g. `,[-832]`.
        val idsStart = body.lastIndexOf(",[")
        if (idsStart >= 0) body = body.substring(0, idsStart)

        val parsed = runCatching { JsonParser.parseString(body) }.getOrNull()
            ?: throw MissingDataException("Unexpected attendance response")
        return parsed.takeIf { it.isJsonObject }?.asJsonObject
            ?: throw MissingDataException("Unexpected attendance response")
    }

    /**
     * Pick the student whose statistics should be shown. Parent accounts get
     * every child in `order`; the first one is the currently selected child.
     */
    private fun selectStudentKey(payload: JsonObject, dateStats: JsonObject): String? {
        val available = payload.get("order")
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.mapNotNull { it.takeIf { value -> value.isJsonPrimitive }?.asString }
            ?.filter { dateStats.has(it) }
            .orEmpty()

        if (available.isEmpty()) return dateStats.keySet().firstOrNull()

        val self = session.getUserId()
            ?.filter { it.isDigit() || it == '-' }
            ?.takeIf { it.isNotEmpty() }
        val normalizedSelf = self?.let { if (it.startsWith("-")) it else "-$it" }

        return available.firstOrNull { it == normalizedSelf } ?: available.first()
    }

    private fun JsonObject.intOrDefault(name: String): Int {
        val value = get(name) ?: return 0
        if (!value.isJsonPrimitive || !value.asJsonPrimitive.isNumber) return 0
        return value.asDouble.toInt()
    }

    private fun JsonObject.stringOrNull(name: String): String? {
        val value = get(name) ?: return null
        if (value.isJsonNull || !value.isJsonPrimitive) return null
        return value.asString.trim().takeIf { it.isNotEmpty() }
    }
}