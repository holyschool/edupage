package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.Eqap
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.model.EduCloudFile
import com.edupage.api.model.people.EduAccount
import com.edupage.api.model.people.EduStudent
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.random.Random

internal class Messages(private val session: EdupageSession) {

    private suspend fun createItem(form: Map<String, String>): Int = withContext(Dispatchers.IO) {
        val url = "https://${session.subdomain}.edupage.org/timeline/?=&akcia=createItem&eqav=1&maxEqav=7"
        val body = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return@withContext -1
        if (responseStr == "0") return@withContext -1

        val decoded = Eqap.decodeResponse(responseStr)
        val parsed = runCatching { JsonParser.parseString(decoded) }.getOrNull()
        if (parsed?.isJsonObject != true) return@withContext -1
        val changes = parsed.asJsonObject.getAsJsonArray("changes") ?: return@withContext -1
        if (changes.isEmpty) return@withContext -1
        runCatching { changes[0].asJsonObject?.get("timelineid")?.asInt }.getOrNull() ?: -1
    }

    /**
     * Recipient selection string for the timeline form.
     *
     * Students default to `StudentOnly-<id>` (the student alone); [includeParents] switches
     * them to `Student-<id>`, which EduPage delivers to the student and their parents.
     */
    private fun recipientSelection(account: EduAccount, includeParents: Boolean): String =
        if (account is EduStudent) account.recipientId(includeParents) else account.getId()

    private fun buildAttachements(files: List<EduCloudFile>): String {
        if (files.isEmpty()) return "{}"
        val obj = JsonObject()
        files.forEach { file ->
            val url = "https://${session.subdomain}.edupage.org${file.uploadPath}"
            obj.addProperty(url, file.fileName)
        }
        return obj.toString()
    }

    suspend fun sendMessage(recipients: List<EduAccount>, body: String): Int =
        sendMessage(recipients, body, important = false)

    suspend fun sendMessage(
        recipients: List<EduAccount>,
        body: String,
        important: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
        includeParents: Boolean = false,
    ): Int {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (recipients.isEmpty() || body.isBlank()) return -1

        val form = linkedMapOf(
            "selectedUser" to recipients.joinToString(";") {
                recipientSelection(it, includeParents)
            },
            "text" to body,
            "attachements" to buildAttachements(files),
            "receipt" to (if (important) "1" else "0"),
            "typ" to "sprava",
        )
        return createItem(form)
    }

    suspend fun sendMessage(
        recipient: EduAccount,
        body: String,
        important: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
        includeParents: Boolean = false,
    ): Int = sendMessage(listOf(recipient), body, important, files, includeParents)

    /**
     * Send a message to raw EduPage recipient tokens, e.g. `*` (whole school),
     * `Trieda-22` (whole class) or `StudTrieda-22` (class students only).
     *
     * This bypasses the [EduAccount] model because group recipients are not
     * represented by individual accounts.
     */
    suspend fun sendMessageToRecipientIds(
        recipientIds: List<String>,
        body: String,
        important: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
    ): Int {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (recipientIds.isEmpty() || body.isBlank()) return -1

        val form = linkedMapOf(
            "selectedUser" to recipientIds.joinToString(";"),
            "text" to body,
            "attachements" to buildAttachements(files),
            "receipt" to (if (important) "1" else "0"),
            "typ" to "sprava",
        )
        return createItem(form)
    }

    suspend fun sendReply(
        recipientUserString: String?,
        body: String,
        replyToTimelineId: Int,
        files: List<EduCloudFile> = emptyList(),
    ): Int {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (body.isBlank()) return -1

        val recipient = recipientUserString?.trim().orEmpty()

        // The reply body follows the same `moredata` contract as the official editor:
        // `{"attachments":[{ "<cloud file path>": "<name>" }]}`.
        val moredata = JsonObject().apply {
            add("attachments", JsonArray().apply {
                files.forEach { file ->
                    val obj = JsonObject()
                    obj.addProperty(
                        "https://${session.subdomain}.edupage.org${file.uploadPath}",
                        file.fileName,
                    )
                    add(obj)
                }
            })
        }

        // `eqav`/`maxEqav` opt into the same compressed-request protocol the composer
        // uses for `createItem`. Without them the server rejects the `eqaz=1` payload,
        // which silently produced replies that reached nobody.
        val url = "https://${session.subdomain}.edupage.org/timeline/" +
            "?=&akcia=createReply&eqav=1&maxEqav=7"
        val form = linkedMapOf(
            "groupid" to replyToTimelineId.toString(),
            "recipient" to recipient,
            "text" to body,
            "moredata" to moredata.toString(),
        )
        val body2 = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body2.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return -1
        if (responseStr == "0") return -1

        val decoded = Eqap.decodeResponse(responseStr)
        val parsed = runCatching { JsonParser.parseString(decoded) }.getOrNull()
        if (parsed?.isJsonObject != true) return -1
        val root = parsed.asJsonObject

        // Newer responses report created items through `changes`; older ones answer
        // with the refreshed root message under `data.reakcie`. Accept both so a
        // successful reply is never mistaken for a failure.
        root.getAsJsonArray("changes")
            ?.firstOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("timelineid")
            ?.takeIf { !it.isJsonNull }
            ?.let { return runCatching { it.asInt }.getOrDefault(-1) }

        root.getAsJsonObject("data")
            ?.getAsJsonArray("reakcie")
            ?.lastOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("timelineid")
            ?.takeIf { !it.isJsonNull }
            ?.let { return runCatching { it.asInt }.getOrDefault(0) }

        return 0
    }

    suspend fun createPoll(
        recipients: List<EduAccount>,
        question: String,
        answers: List<String>,
        anonymous: Boolean = false,
        singleChoice: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
        includeParents: Boolean = false,
    ): Int {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (recipients.isEmpty() || question.isBlank() || answers.isEmpty()) return -1

        val votingParams = JsonObject().apply {
            add("answers", JsonArray().apply {
                answers.forEach { a ->
                    add(JsonObject().apply {
                        addProperty("text", a)
                        addProperty("id", Random.nextLong().toULong().toString(16))
                    })
                }
            })
            addProperty("multiple", !singleChoice)
        }

        val form = linkedMapOf(
            "selectedUser" to recipients.joinToString(";") {
                recipientSelection(it, includeParents)
            },
            "text" to question,
            "attachements" to buildAttachements(files),
            "receipt" to "0",
            "typ" to "sprava",
            "votingParams" to votingParams.toString(),
        )
        return createItem(form)
    }

    suspend fun deleteItem(timelineId: Int): Boolean = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val url = "https://${session.subdomain}.edupage.org/timeline/?=&akcia=deleteItem&eqav=1&maxEqav=7"
        val form = linkedMapOf(
            "timelineid" to timelineId.toString(),
        )
        val body = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return@withContext false
        responseStr != "0"
    }

    private suspend fun sendConfirmation(
        timelineId: Int,
        confirmType: String,
        value: String = "",
    ): Boolean = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val url = "https://${session.subdomain}.edupage.org/timeline/?akcia=createConfirmation"
        val form = linkedMapOf(
            "groupid" to timelineId.toString(),
            "confirmType" to confirmType,
            "val" to value,
        )
        val body = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return@withContext false
        responseStr != "0"
    }

    suspend fun markAsSeen(timelineId: Int): Boolean =
        sendConfirmation(timelineId, "receipt")

    suspend fun markAsLiked(timelineId: Int, liked: Boolean): Boolean =
        sendConfirmation(timelineId, "like", if (liked) "1" else "0")

    suspend fun markAsDone(timelineId: Int, done: Boolean): Boolean =
        flagHomeWork(timelineId, "done", done)

    suspend fun markAsStarred(timelineId: Int, starred: Boolean): Boolean =
        flagHomeWork(timelineId, "important", starred)

    private suspend fun flagHomeWork(
        timelineId: Int,
        flag: String,
        value: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) return@withContext false
        val url = "https://${session.subdomain}.edupage.org/timeline/?akcia=homeworkFlag"
        val form = linkedMapOf(
            "homeworkid" to "timeline:$timelineId",
            "flag" to flag,
            "value" to (if (value) "1" else "0"),
        )
        val body = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return@withContext false
        runCatching {
            val decoded = Eqap.decodeResponse(responseStr)
            JsonParser.parseString(decoded).isJsonObject
        }.getOrElse { false }
    }

    suspend fun voteOnPoll(timelineId: Int, answerIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (answerIds.isEmpty()) return@withContext false
        val url = "https://${session.subdomain}.edupage.org/timeline/?akcia=vote"
        val q = answerIds.joinToString(",")
        val form = linkedMapOf(
            "timelineid" to timelineId.toString(),
            "votingParams" to q,
        )
        val body = Eqap.encodeRequestBody(form)
        val request = Request.Builder().url(url)
            .post(body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
            .build()
        val response = session.httpClient.newCall(request).execute()
        val responseStr = response.body?.string() ?: return@withContext false
        responseStr != "0"
    }
}
