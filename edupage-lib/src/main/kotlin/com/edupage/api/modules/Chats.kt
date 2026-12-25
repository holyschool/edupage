package com.edupage.api.modules

import com.edupage.api.EdupageSession
import com.edupage.api.exceptions.InsufficientPermissionsException
import com.edupage.api.exceptions.MissingDataException
import com.edupage.api.exceptions.NotLoggedInException
import com.edupage.api.exceptions.RequestError
import com.edupage.api.model.chats.Chat
import com.edupage.api.model.chats.ChatAttachment
import com.edupage.api.model.chats.ChatMessage
import com.edupage.api.model.chats.ChatParticipant
import com.edupage.api.model.chats.ChatSendResult
import com.edupage.api.model.chats.ChatWindow
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.StringReader
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Token prefixes that describe a group of people rather than one person. */
private val GROUP_TOKEN_PREFIXES = listOf(
    "Plan",
    "Trieda",
    "StudTrieda",
    "Triedny",
    "Rodicko",
    "Skupina",
    "Kurz",
    "Timeline",
)

private val CHAT_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun isGroupToken(token: String): Boolean =
    token == "Ucitel*" || GROUP_TOKEN_PREFIXES.any(token::startsWith)

/**
 * EduPage direct messages and group chats, served by the `/chat/` endpoints.
 *
 * `ChatList` and `ChatWindow` answer with HTML that embeds a `var props = {...}`
 * JSON blob; this module parses that blob instead of scraping the rendered rows.
 * Sending uses the browser's data-sync endpoint (`/chat/slow?akcia=sync`).
 */
internal class Chats(private val session: EdupageSession) {

    private fun host(): String = "https://${session.subdomain}.edupage.org"

    private suspend fun postProps(url: String, form: Map<String, String> = emptyMap()): JsonObject =
        withContext(Dispatchers.IO) {
            val builder = FormBody.Builder()
            form.forEach { (key, value) -> builder.add(key, value) }
            val request = Request.Builder().url(url).post(builder.build()).build()
            val response = session.httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.code != 200) {
                throw RequestError("Edupage returned an error: status=${response.code}")
            }
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the chat request to the login page.")
            }
            extractProps(body)
        }

    /**
     * Posts to a JSON endpoint (the app data-sync endpoints) and checks the transport before
     * handing the body back. Unlike [postProps], no HTML wrapper is involved.
     */
    private suspend fun postJson(url: String, form: Map<String, String>): JsonObject =
        withContext(Dispatchers.IO) {
            val builder = FormBody.Builder()
            form.forEach { (key, value) -> builder.add(key, value) }
            val request = Request.Builder().url(url).post(builder.build()).build()
            val response = session.httpClient.newCall(request).execute()
            val body = response.body?.string().orEmpty()

            if (response.code != 200) {
                throw RequestError("Edupage returned an error: status=${response.code}")
            }
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the chat request to the login page.")
            }
            JsonParser.parseString(body)
                .takeIf { it.isJsonObject }
                ?.asJsonObject
                ?: throw RequestError("EduPage returned invalid chat data")
        }

    // ------------------------------------------------------------------ reading

    suspend fun getChats(): List<Chat> {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val props = postProps("${host()}/chat/?cmd=ChatList")
        val dbi = props.objectOrNull("dbi")
        if (dbi != null) session.chatDbi = dbi
        return props.arrayOrNull("chats").objects().map { parseChat(it, dbi) }
    }

    suspend fun getChat(chatId: Int): ChatWindow {
        if (!session.isLoggedIn) throw NotLoggedInException()
        val props = postProps("${host()}/chat/?cmd=ChatWindow&chatid=$chatId")
        val dbi = props.objectOrNull("dbi") ?: session.chatDbi

        val chats = props.arrayOrNull("chats").objects()
        val chat = chats.firstOrNull { it.int("chatid") == chatId }?.let { parseChat(it, dbi) }
            ?: chats.firstOrNull()?.let { parseChat(it, dbi) }

        val info = props.objectOrNull("info")
        val participants = info?.objectOrNull("ucastnici")?.entrySet()
            ?.mapNotNull { (token, value) ->
                value.takeIf { it.isJsonObject }?.asJsonObject?.let { token to parseParticipant(token, it) }
            }
            ?.toMap()
            .orEmpty()

        val messages = parseMessages(props.get("messages"), participants)
        val lastRead = props.objectOrNull("lastReadByUser")?.entrySet()
            ?.associate { (token, value) -> token to value.stringOrNull()?.toDateTime() }
            .orEmpty()
        val oldestMessageAt = info?.stringOrNull("minSpravaCas")?.toDateTime()
            ?: props.stringOrNull("minSpravaCas")?.toDateTime()

        return ChatWindow(
            chatId = chatId,
            chat = chat,
            participants = participants,
            messages = messages,
            lastRead = lastRead,
            enabled = info?.bool("enabled") ?: true,
            oldestMessageAt = oldestMessageAt,
        )
    }

    suspend fun getMessages(chatId: Int): List<ChatMessage> = getChat(chatId).messages

    /**
     * Loads one page of messages older than [before] through EduPage's app data-sync
     * endpoint. The web client requests the `ChatMessages` table with a `timefrom`/`timeto`
     * window; the server returns every message whose `cas` falls in that range.
     *
     * [historyWindowDays] mirrors EduPage's own "show previous messages" step (roughly four
     * months per click). Callers should advance the cursor to `before - historyWindowDays`
     * after each request, even when the page comes back empty.
     */
    suspend fun getOlderMessages(
        chatId: Int,
        before: LocalDateTime,
        historyWindowDays: Long = 124,
    ): List<ChatMessage> {
        if (!session.isLoggedIn) throw NotLoggedInException()

        val timeTo = before.format(CHAT_DATETIME)
        val timeFrom = before.minusDays(historyWindowDays).format(CHAT_DATETIME)
        // Mirror the web client's ChatWindow table set. It always asks for ChatInfo and
        // ChatLastRead alongside ChatMessages; some accounts only return the requested
        // history page when the chat metadata is part of the same sync request.
        val tables = JsonObject().apply {
            add(
                "ChatMessages",
                JsonObject().apply {
                    add("keys", JsonArray().apply { add(chatId) })
                    add("keysLastSync", JsonObject().apply { addProperty(chatId.toString(), "") })
                    addProperty("timefrom", timeFrom)
                    addProperty("timeto", timeTo)
                },
            )
            add(
                "ChatLastRead",
                JsonObject().apply {
                    add("keys", JsonArray().apply { add(chatId) })
                    add("keysLastSync", JsonObject().apply { addProperty(chatId.toString(), "") })
                },
            )
            add(
                "ChatInfo",
                JsonObject().apply {
                    add("keys", JsonArray().apply { add(chatId) })
                },
            )
        }

        val payload = postJson(
            "${host()}/app/websync",
            linkedMapOf(
                "tables" to tables.toString(),
                "actions" to "{}",
                "lastsync0" to "",
                "fromEdupage" to (session.subdomain ?: ""),
                "lang" to "en",
                "version" to "2026.0.31",
                "nativeVersion" to "",
            ),
        )

        if (payload.stringOrNull("status") == "insufficient_privileges") {
            throw InsufficientPermissionsException("EduPage did not allow reading this chat history")
        }

        // The data-sync response nests each table as `tables.<table>.data.<key>`
        // (see EdupageAppData.storeDataInCache in the web client). Older servers
        // occasionally answer without the `data` wrapper, so accept both shapes.
        val chatTable = payload.objectOrNull("tables")?.objectOrNull("ChatMessages")
        val rows = (chatTable?.objectOrNull("data") ?: chatTable)?.get(chatId.toString())
        return parseMessages(rows, emptyMap())
    }

    // ------------------------------------------------------------------ pictures

    /** Profile picture URL of a subject group; null for DMs and groups without one. */
    fun getGroupPicture(chat: Chat): String? = chat.pictureUrl

    suspend fun getGroupPicture(chatId: Int): String? =
        getChats().firstOrNull { it.chatId == chatId }?.pictureUrl

    /** Downloads the group picture through the logged-in session (cookies included). */
    suspend fun downloadGroupPicture(chat: Chat): ByteArray? = withContext(Dispatchers.IO) {
        val url = chat.pictureUrl ?: return@withContext null
        val request = Request.Builder().url(url).get().build()
        val response = session.httpClient.newCall(request).execute()
        if (response.code != 200) return@withContext null
        response.body?.bytes()
    }

    // ------------------------------------------------------------------ sending

    suspend fun sendMessage(
        chatId: Int,
        text: String,
        attachments: List<ChatAttachment> = emptyList(),
    ): ChatSendResult {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (text.isBlank() && attachments.isEmpty()) {
            throw IllegalArgumentException("A chat message needs text or an attachment")
        }

        val randid = UUID.randomUUID().toString().replace("-", "").take(20)
        val key = "chatsprava_$randid"
        val action = JsonObject().apply {
            addProperty("type", "chatsprava")
            addProperty("text", text)
            addProperty("chatid", chatId)
            addProperty("randid", randid)
            addProperty("key", key)
            if (attachments.isNotEmpty()) {
                add(
                    "moredata",
                    JsonObject().apply {
                        add(
                            "attachements",
                            JsonArray().apply {
                                attachments.forEach { attachment ->
                                    add(
                                        JsonObject().apply {
                                            addProperty("src", attachment.src)
                                            attachment.name?.takeIf { it.isNotBlank() }
                                                ?.let { addProperty("name", it) }
                                            attachment.width?.let { addProperty("img_width", it) }
                                            attachment.height?.let { addProperty("img_height", it) }
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }

        val form = linkedMapOf(
            "akcia" to "sync",
            "openedChats" to "",
            "uid" to (session.getUserId() ?: ownerId()),
            "uidsgn" to uidsgn(),
            // The browser sends a JSON object keyed by the action key, not an array.
            "actions" to JsonObject().apply { add(key, action) }.toString(),
        )

        val body = withContext(Dispatchers.IO) {
            val builder = FormBody.Builder()
            form.forEach { (k, v) -> builder.add(k, v) }
            val request = Request.Builder()
                .url("${host()}/chat/slow?cmd=ChatList&t=&e=${session.subdomain}")
                .post(builder.build())
                .build()
            val response = session.httpClient.newCall(request).execute()
            val responseBody = response.body?.string().orEmpty()
            if (response.code != 200) {
                throw RequestError("Edupage returned an error: status=${response.code}")
            }
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the chat request to the login page.")
            }
            responseBody
        }

        val payload = runCatching { JsonParser.parseString(body) }
            .getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?: throw RequestError("EduPage returned invalid chat data")

        if (payload.stringOrNull("status") == "insufficient_privileges") {
            throw InsufficientPermissionsException("EduPage did not allow sending this chat message")
        }

        val results = payload.objectOrNull("actionsRes")
        val accepted = results == null || results.size() == 0 || results.has(key)
        val result = results?.get(key)
        val messageId = when {
            result == null || result.isJsonNull -> null
            result.isJsonObject -> listOf("spravaid", "id", "messageid")
                .firstNotNullOfOrNull { result.asJsonObject.int(it) }
            result.isJsonPrimitive -> result.asString.toIntOrNull()
            else -> null
        }

        return ChatSendResult(actionKey = key, accepted = accepted, messageId = messageId)
    }

    /**
     * Uploads one file for a chat message.
     *
     * EduPage's composer posts the file to `/timeline/?akcia=uploadAtt` and answers with
     * `{"status":"ok","data":{"file":...}}`; the returned `file` value goes into the
     * message's `moredata.attachements` list.
     */
    suspend fun uploadAttachment(
        bytes: ByteArray,
        fileName: String,
        mimeType: String? = null,
    ): ChatAttachment {
        if (!session.isLoggedIn) throw NotLoggedInException()

        val responseBody = withContext(Dispatchers.IO) {
            val mediaType = (mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream")
                .toMediaTypeOrNull()
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("att", fileName, bytes.toRequestBody(mediaType))
                .build()
            val request = Request.Builder()
                .url("${host()}/timeline/?akcia=uploadAtt")
                .post(body)
                .build()
            val response = session.httpClient.newCall(request).execute()
            val text = response.body?.string().orEmpty()
            if (response.code != 200) {
                throw RequestError("Edupage returned an error: status=${response.code}")
            }
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the upload to the login page.")
            }
            text
        }

        val payload = runCatching { JsonParser.parseString(responseBody) }
            .getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?: throw RequestError("EduPage returned invalid upload data")
        if (payload.stringOrNull("status") != "ok") {
            throw RequestError("EduPage did not accept the attachment")
        }
        val data = payload.objectOrNull("data")
            ?: throw RequestError("EduPage did not return the uploaded file")
        val src = data.stringOrNull("file")
            ?: throw RequestError("EduPage did not return the uploaded file path")

        return ChatAttachment(
            src = src,
            name = data.stringOrNull("name") ?: fileName,
            width = data.int("img_width"),
            height = data.int("img_height"),
        )
    }

    /** Downloads one chat attachment through the logged-in session. */
    suspend fun downloadAttachment(src: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!session.isLoggedIn) throw NotLoggedInException()
        if (src.isBlank()) return@withContext null
        val request = Request.Builder().url(schoolUrl(src)).get().build()
        val response = session.httpClient.newCall(request).execute()
        if (response.code != 200) return@withContext null
        response.body?.bytes()
    }

    /**
     * Finds or creates a conversation for [participantIds] (the other people only).
     *
     * The web composer posts the tokens to `/chat/?cmd=NewChat` with `akcia=getChatId`
     * and reads `chatid` back. Direct messages reuse an existing two-person chat.
     */
    suspend fun createChat(participantIds: List<String>, name: String? = null): Chat {
        if (!session.isLoggedIn) throw NotLoggedInException()

        val tokens = participantIds.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        if (tokens.isEmpty()) throw IllegalArgumentException("At least one participant is required")

        val ownId = session.getUserId()
        val wanted = tokens.filter { it != ownId }.sorted()
        runCatching { getChats() }.getOrNull()
            ?.firstOrNull { chat -> chat.participantIds.filter { it != ownId }.sorted() == wanted }
            ?.let { return it }

        val isGroup = tokens.any(::isGroupToken) || tokens.count { it != ownId } > 1
        val form = linkedMapOf(
            "ucastnici" to tokens.joinToString("+"),
            "akcia" to "getChatId",
            "nazov" to name.orEmpty(),
            "editChatid" to "",
        )

        val responseBody = withContext(Dispatchers.IO) {
            val builder = FormBody.Builder()
            form.forEach { (key, value) -> builder.add(key, value) }
            val request = Request.Builder()
                .url("${host()}/chat/?cmd=NewChat")
                .post(builder.build())
                .build()
            val response = session.httpClient.newCall(request).execute()
            val text = response.body?.string().orEmpty()
            if (response.code != 200) {
                throw RequestError("Edupage returned an error: status=${response.code}")
            }
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the chat request to the login page.")
            }
            text
        }

        val payload = runCatching { JsonParser.parseString(responseBody) }
            .getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?: throw RequestError("EduPage returned invalid chat data")
        val chatId = payload.int("chatid")
            ?: payload.objectOrNull("data")?.int("chatid")
            ?: throw RequestError("EduPage did not return a chat id")

        return runCatching { getChats() }.getOrNull()
            ?.firstOrNull { it.chatId == chatId }
            ?: Chat(
                chatId = chatId,
                name = name,
                ucastnici = tokens.joinToString("+"),
                participantIds = tokens,
                isDirect = !isGroup,
                isGroup = isGroup,
            )
    }

    private suspend fun ownerId(): String =
        getChats().firstNotNullOfOrNull { it.ownerId }
            ?: throw MissingDataException("Could not determine the logged-in user id")

    /** Session signature required by the chat data-sync endpoint. */
    private suspend fun uidsgn(): String {
        session.chatUidsgn?.let { return it }
        session.data?.stringOrNull("uidsgn")?.takeIf { it.isNotBlank() }?.let {
            session.chatUidsgn = it
            return it
        }

        val html = withContext(Dispatchers.IO) {
            val request = Request.Builder().url("${host()}/user/").get().build()
            val response = session.httpClient.newCall(request).execute()
            if ("/login/" in response.request.url.toString()) {
                throw NotLoggedInException("EduPage redirected the session request to the login page.")
            }
            response.body?.string().orEmpty()
        }
        val match = Regex("\"uidsgn\"\\s*:\\s*\"([0-9a-fA-F]+)\"").find(html)
            ?: throw MissingDataException("Could not read the chat signature (uidsgn) from EduPage")
        session.chatUidsgn = match.groupValues[1]
        return match.groupValues[1]
    }

    // ------------------------------------------------------------------ parsing

    private fun extractProps(html: String): JsonObject {
        val match = Regex("var\\s+props\\s*=").find(html)
            ?: throw MissingDataException("EduPage did not return the chat data blob (var props)")
        val start = html.indexOf('{', match.range.last + 1)
        if (start < 0) throw MissingDataException("Malformed chat data blob")
        return runCatching {
            val reader = JsonReader(StringReader(html.substring(start))).apply { isLenient = true }
            JsonParser.parseReader(reader).takeIf { it.isJsonObject }?.asJsonObject
        }.getOrNull() ?: throw MissingDataException("Invalid chat data blob")
    }

    private fun parseChat(row: JsonObject, dbi: JsonObject?): Chat {
        val ucastnici = row.stringOrNull("ucastnici").orEmpty().trim()
        val participantIds = ucastnici.split("+").filter { it.isNotEmpty() }
        val isDirect = participantIds.size == 2 && participantIds.none(::isGroupToken)

        var pictureUrl: String? = null
        if (dbi != null) {
            for (token in participantIds) {
                if (!token.startsWith("Plan")) continue
                val group = dbi.objectOrNull("groupsubjects")?.objectOrNull(token.substring(4))
                val img = group?.stringOrNull("img")
                if (!img.isNullOrBlank()) {
                    pictureUrl = staticUrl(img)
                    break
                }
            }
        }

        return Chat(
            chatId = row.int("chatid") ?: 0,
            name = row.stringOrNull("name") ?: row.stringOrNull("nazov"),
            ucastnici = ucastnici,
            participantIds = participantIds,
            lastMessageAt = row.stringOrNull("posledna_sprava")?.toDateTime(),
            lastMessageText = row.stringOrNull("posledna_sprava_text"),
            unreadCount = row.int("pocet_novych") ?: 0,
            isDirect = isDirect,
            isGroup = !isDirect,
            pictureUrl = pictureUrl,
            closeable = row.bool("closeable") ?: true,
            enabled = row.bool("disabled") != true,
            ownerId = row.stringOrNull("userid"),
        )
    }

    private fun parseParticipant(userId: String, row: JsonObject) = ChatParticipant(
        userId = userId,
        firstName = row.stringOrNull("firstname"),
        lastName = row.stringOrNull("lastname"),
        email = row.stringOrNull("email"),
    )

    private fun parseMessages(
        container: JsonElement?,
        participants: Map<String, ChatParticipant>,
    ): List<ChatMessage> {
        // A sync table is an object keyed by message id; the row itself has no
        // `spravaid` field. Keep the key so merged slices dedupe correctly.
        val rows: List<Pair<String?, JsonObject>> = when {
            container == null || container.isJsonNull -> emptyList()
            container.isJsonArray -> container.asJsonArray.objects().map { null to it }
            container.isJsonObject -> container.asJsonObject.entrySet().mapNotNull { (key, value) ->
                value.asObjectOrNull()?.let { key to it }
            }
            else -> emptyList()
        }

        return rows.mapNotNull { (key, row) ->
            // Deleted messages remain in the table with stav=1; the web client hides them.
            if (row.stringOrNull("stav") == "1") return@mapNotNull null
            val senderId = row.stringOrNull("userid").orEmpty()
            val timestamp = (row.stringOrNull("cas") ?: row.stringOrNull("timestamp"))?.toDateTime()
            ChatMessage(
                messageId = row.int("spravaid") ?: key?.toIntOrNull(),
                chatId = row.int("chatid"),
                senderId = senderId,
                text = row.stringOrNull("data").orEmpty(),
                timestamp = timestamp,
                attachments = parseAttachments(row.get("moredata")),
                senderName = participants[senderId]?.name?.takeIf { it.isNotBlank() },
            )
        }.sortedWith(
            compareBy<ChatMessage>({ it.timestamp == null }, { it.timestamp }, { it.messageId ?: 0 }),
        )
    }

    private fun parseAttachments(element: JsonElement?): List<ChatAttachment> {
        val container = when {
            element == null || element.isJsonNull -> return emptyList()
            element.isJsonObject -> element.asJsonObject
            element.isJsonPrimitive -> runCatching {
                JsonParser.parseString(element.asString)
            }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: return emptyList()
            else -> return emptyList()
        }

        val entries = container.get("attachements") ?: container.get("attachments")
            ?: return emptyList()

        return when {
            entries.isJsonArray -> entries.asJsonArray.mapNotNull { item ->
                val obj = item.asObjectOrNull() ?: return@mapNotNull null
                val src = obj.stringOrNull("src") ?: obj.stringOrNull("file")
                    ?: return@mapNotNull null
                ChatAttachment(
                    src = src,
                    name = obj.stringOrNull("name"),
                    width = obj.int("img_width"),
                    height = obj.int("img_height"),
                )
            }
            entries.isJsonObject -> entries.asJsonObject.entrySet().mapNotNull { (src, value) ->
                if (src.isBlank()) return@mapNotNull null
                ChatAttachment(src = src, name = value.stringOrNull())
            }
            else -> emptyList()
        }
    }

    // ------------------------------------------------------------------ URLs

    private fun schoolUrl(url: String): String = when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> "${host()}$url"
        else -> "${host()}/$url"
    }

    /** Resolve an `img` field the same way EduPage's `staticUrl` does. */
    private fun staticUrl(url: String): String = when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") && !url.startsWith("/elearn/") &&
            !url.startsWith("/files/") && !url.startsWith("/photos/") ->
            "https://static.edupage.org$url"
        else -> schoolUrl(url)
    }
}

// ---------------------------------------------------------------------- helpers

private fun JsonArray?.objects(): List<JsonObject> =
    this?.mapNotNull { it.asObjectOrNull() }.orEmpty()

private fun JsonElement.asObjectOrNull(): JsonObject? =
    takeIf { it.isJsonObject }?.asJsonObject

private fun JsonObject.stringOrNull(key: String): String? {
    val element = get(key) ?: return null
    if (element.isJsonNull) return null
    return runCatching { element.asString }.getOrNull()
}

private fun JsonElement.stringOrNull(): String? {
    if (isJsonNull) return null
    return runCatching { asString }.getOrNull()
}

private fun JsonObject.int(key: String): Int? {
    val element = get(key) ?: return null
    if (element.isJsonNull) return null
    if (element.isJsonPrimitive) {
        return runCatching { element.asInt }.getOrNull()
            ?: runCatching { element.asString.toIntOrNull() }.getOrNull()
    }
    return null
}

private fun JsonObject.bool(key: String): Boolean? {
    val element = get(key) ?: return null
    if (element.isJsonNull) return null
    return runCatching { element.asBoolean }.getOrNull()
}

private fun JsonObject.arrayOrNull(name: String): JsonArray? {
    val element = get(name) ?: return null
    return if (element.isJsonArray) element.asJsonArray else null
}

private fun JsonObject.objectOrNull(name: String): JsonObject? {
    val element = get(name) ?: return null
    return if (element.isJsonObject) element.asJsonObject else null
}

private fun String.toDateTime(): LocalDateTime? {
    if (isBlank()) return null
    val trimmed = trim()
    return runCatching { LocalDateTime.parse(trimmed, CHAT_DATETIME) }
        .getOrNull()
        ?: runCatching { LocalDateTime.parse(trimmed.take(19), CHAT_DATETIME) }.getOrNull()
        ?: runCatching { java.time.LocalDate.parse(trimmed.take(10)).atStartOfDay() }.getOrNull()
}