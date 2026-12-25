package com.wiffles.edupage.ui.dms

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.model.chats.Chat
import com.edupage.api.model.chats.ChatAttachment
import com.edupage.api.model.chats.ChatMessage
import com.edupage.api.model.chats.ChatParticipant
import com.edupage.api.model.chats.ChatWindow
import com.edupage.api.model.people.EduAccount
import com.edupage.api.model.people.EduAccountType
import com.wiffles.edupage.R
import com.wiffles.edupage.data.DmIconCache
import com.wiffles.edupage.ui.util.ConnectivityObserver
import com.wiffles.edupage.ui.util.loadErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import javax.inject.Inject

sealed interface DmListState {
    data object Loading : DmListState
    data class Error(val message: String) : DmListState
    data class Success(
        val chats: List<Chat>,
        val refreshing: Boolean = false,
    ) : DmListState
}

data class DmThreadState(
    val chat: Chat,
    val window: ChatWindow? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val sending: Boolean = false,
    val sendError: String? = null,
    /** True while the next page of older history is being fetched. */
    val loadingOlder: Boolean = false,
    /** Set when loading older history failed; the control offers a retry. */
    val olderError: String? = null,
    /** Cursor for the next older page: the earliest timestamp we have asked for. */
    val olderCursor: LocalDateTime? = null,
    /** Whether EduPage may still have messages older than the ones loaded. */
    val hasMoreOlder: Boolean = false,
)

/** A file chosen in the composer, waiting to be uploaded with the next message. */
data class DmAttachmentPick(
    val uri: Uri,
    val name: String,
    val mimeType: String?,
)

/** One selectable person in the "new message" sheet. */
data class DmPerson(
    val token: String,
    val name: String,
    val isTeacher: Boolean,
)

sealed interface DmPeopleState {
    data object Idle : DmPeopleState
    data object Loading : DmPeopleState
    data class Error(val message: String) : DmPeopleState
    data class Ready(val people: List<DmPerson>) : DmPeopleState
}

data class DmCreateState(
    val creating: Boolean = false,
    val error: String? = null,
)

/**
 * Direct messages and group chats. The list is fetched when the screen opens; opening a
 * conversation pulls its window. Sending posts through EduPage's chat sync endpoint and then
 * refreshes the window so the server's ordering wins. Attachments are uploaded first and then
 * referenced from the message's `moredata`.
 */
@HiltViewModel
class DmsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val iconCache: DmIconCache,
) : ViewModel() {

    companion object {
        private const val TAG = "DmsViewModel"

        /** Matches the roughly four-month step EduPage's web client uses per older page. */
        private const val OLDER_HISTORY_WINDOW_DAYS = 124L

        /** Group avatars render at 36–44 dp, so decoding to this size keeps memory tiny. */
        private const val AVATAR_TARGET_PX = 192

        /** How many group icons to fetch in parallel when warming the cache. */
        private const val PREFETCH_BATCH = 3

        /** Upper bound on decoded avatars kept in memory. */
        private const val MAX_PICTURES = 64
    }

    private val _listState = MutableStateFlow<DmListState>(DmListState.Loading)
    val listState: StateFlow<DmListState> = _listState.asStateFlow()

    private val _threadState = MutableStateFlow<DmThreadState?>(null)
    val threadState: StateFlow<DmThreadState?> = _threadState.asStateFlow()

    private val _peopleState = MutableStateFlow<DmPeopleState>(DmPeopleState.Idle)
    val peopleState: StateFlow<DmPeopleState> = _peopleState.asStateFlow()

    private val _createState = MutableStateFlow(DmCreateState())
    val createState: StateFlow<DmCreateState> = _createState.asStateFlow()

    /** Attachment sources currently being downloaded, so rows can show progress. */
    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()

    val ownUserId: String?
        get() = edupage.getUserId()

    private var listJob: Job? = null
    private var threadJob: Job? = null
    private var olderJob: Job? = null
    private var sendJob: Job? = null
    private var peopleJob: Job? = null
    private var createJob: Job? = null
    private var iconJob: Job? = null

    /**
     * Decoded group pictures, keyed by chat id and picture URL so a new image replaces the old.
     * Access-ordered and bounded: avatars are cheap to decode from the disk cache again.
     */
    private val pictureCache = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > MAX_PICTURES
    }

    /** Called when the overlay opens; keeps the previous list visible while refreshing. */
    fun onScreenVisible() {
        refresh()
    }

    fun refresh() {
        val current = _listState.value
        if (listJob?.isActive == true) return
        listJob?.cancel()
        _listState.value = when (current) {
            is DmListState.Success -> current.copy(refreshing = true)
            else -> DmListState.Loading
        }
        listJob = viewModelScope.launch {
            runCatching { edupage.getChats() }
                .onSuccess { chats ->
                    _listState.value = DmListState.Success(chats.sortedByDescending { it.lastMessageAt })
                    prefetchGroupIcons(chats)
                }
                .onFailure { error ->
                    _listState.value = if (current is DmListState.Success) {
                        current.copy(refreshing = false)
                    } else {
                        DmListState.Error(loadErrorMessage(context, error, R.string.dms_error))
                    }
                }
        }
    }

    fun openChat(chat: Chat) {
        if (_threadState.value?.chat?.chatId == chat.chatId) return
        sendJob?.cancel()
        olderJob?.cancel()
        _threadState.value = DmThreadState(chat = chat, loading = true)
        loadThread(chat.chatId)
    }

    fun closeChat() {
        threadJob?.cancel()
        olderJob?.cancel()
        sendJob?.cancel()
        _threadState.value = null
    }

    fun retryThread() {
        val current = _threadState.value ?: return
        _threadState.value = current.copy(loading = current.window == null, error = null)
        loadThread(current.chat.chatId)
    }

    private fun loadThread(chatId: Int) {
        threadJob?.cancel()
        threadJob = viewModelScope.launch {
            runCatching { edupage.getChat(chatId) }
                .onSuccess { window ->
                    val current = _threadState.value ?: return@onSuccess
                    if (current.chat.chatId != chatId) return@onSuccess

                    // A refresh may return only the latest slice; keep any older history
                    // that is already loaded so the conversation never shrinks.
                    val merged = (current.window?.messages.orEmpty() + window.messages)
                        .mergeMessages()
                        .withParticipantNames(window.participants)
                    val nextWindow = window.copy(messages = merged)
                    // EduPage's own "show previous messages" always works with day
                    // boundaries, never exact message timestamps. Starting at the day
                    // after the oldest loaded message makes sure a busy day is fetched
                    // completely instead of leaving an unloaded slice inside it.
                    val cursor = merged.firstOrNull()?.timestamp
                        ?.toLocalDate()
                        ?.plusDays(1)
                        ?.atStartOfDay()
                    // A refresh must not move an already-established history cursor
                    // forward, or the pages in between would silently disappear.
                    val establishedCursor = current.olderCursor
                    _threadState.value = current.copy(
                        chat = window.chat ?: current.chat,
                        window = nextWindow,
                        loading = false,
                        error = null,
                        loadingOlder = false,
                        olderError = null,
                        olderCursor = establishedCursor ?: cursor,
                        hasMoreOlder = if (establishedCursor != null) {
                            current.hasMoreOlder
                        } else {
                            hasOlderMessages(nextWindow, cursor)
                        },
                    )
                }
                .onFailure { error ->
                    val current = _threadState.value ?: return@onFailure
                    if (current.chat.chatId != chatId) return@onFailure
                    _threadState.value = current.copy(
                        loading = false,
                        error = loadErrorMessage(context, error, R.string.dms_error),
                    )
                }
        }
    }

    fun send(text: String, files: List<DmAttachmentPick> = emptyList()) {
        val thread = _threadState.value ?: return
        val body = text.trim()
        if ((body.isEmpty() && files.isEmpty()) || thread.sending) return

        sendJob?.cancel()
        _threadState.value = thread.copy(sending = true, sendError = null)
        sendJob = viewModelScope.launch {
            var uploaded: List<ChatAttachment> = emptyList()
            runCatching {
                uploaded = files.map { pick ->
                    val bytes = context.contentResolver.openInputStream(pick.uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not read ${pick.name}")
                    edupage.uploadChatAttachment(bytes, pick.name, pick.mimeType)
                }
                edupage.sendChatMessage(thread.chat.chatId, body, uploaded)
            }
                .onSuccess { result ->
                    val current = _threadState.value ?: return@onSuccess
                    if (current.chat.chatId != thread.chat.chatId) return@onSuccess

                    val refreshed = runCatching { edupage.getChat(thread.chat.chatId) }.getOrNull()
                    val base = current.window ?: refreshed
                    val merged = (current.window?.messages.orEmpty() + refreshed?.messages.orEmpty())
                        .mergeMessages()
                        .withOptimistic(
                            chatId = thread.chat.chatId,
                            senderId = ownUserId.orEmpty(),
                            senderName = null,
                            text = body,
                            messageId = result.messageId,
                            attachments = uploaded,
                        )
                    val window = base?.copy(
                        messages = merged,
                        oldestMessageAt = refreshed?.oldestMessageAt ?: base.oldestMessageAt,
                    )
                    // Same day-boundary cursor as the initial load, so a later "show
                    // older" request lines up with EduPage's own pagination steps.
                    val cursor = merged.firstOrNull()?.timestamp
                        ?.toLocalDate()
                        ?.plusDays(1)
                        ?.atStartOfDay()

                    // Sending must never reset the history cursor: moving it forward would
                    // skip the gap between the last loaded page and the new cursor.
                    val establishedCursor = current.olderCursor
                    _threadState.value = current.copy(
                        window = window,
                        loading = false,
                        sending = false,
                        sendError = null,
                        olderCursor = establishedCursor ?: cursor,
                        hasMoreOlder = if (establishedCursor != null) {
                            current.hasMoreOlder
                        } else if (window != null) {
                            hasOlderMessages(window, cursor)
                        } else {
                            current.hasMoreOlder
                        },
                    )
                    refresh()
                }
                .onFailure { error ->
                    val current = _threadState.value ?: return@onFailure
                    if (current.chat.chatId != thread.chat.chatId) return@onFailure
                    Log.e(TAG, "send failed: ${error.message}", error)
                    _threadState.value = current.copy(
                        sending = false,
                        sendError = loadErrorMessage(context, error, R.string.dms_send_failed),
                    )
                }
        }
    }

    // ------------------------------------------------------------------ older history

    /**
     * Prepends one page of messages older than the currently loaded history. EduPage serves
     * history in windows, so the cursor moves even when a window is empty (long quiet gaps).
     */
    fun loadOlder() {
        val current = _threadState.value ?: return
        val window = current.window ?: return
        if (current.loadingOlder || !current.hasMoreOlder) return

        val before = current.olderCursor ?: window.messages.firstOrNull()?.timestamp
            ?.toLocalDate()
            ?.plusDays(1)
            ?.atStartOfDay()
            ?: return
        val nextCursor = before.minusDays(OLDER_HISTORY_WINDOW_DAYS)

        olderJob?.cancel()
        _threadState.value = current.copy(loadingOlder = true, olderError = null)
        olderJob = viewModelScope.launch {
            runCatching { edupage.getOlderChatMessages(current.chat.chatId, before) }
                .onSuccess { older ->
                    val state = _threadState.value ?: return@onSuccess
                    if (state.chat.chatId != current.chat.chatId) return@onSuccess
                    val currentWindow = state.window ?: return@onSuccess

                    val named = older.withParticipantNames(currentWindow.participants)
                    val merged = (named + currentWindow.messages).mergeMessages()
                    val nextWindow = currentWindow.copy(messages = merged)
                    Log.i(TAG, "loaded ${older.size} older messages before $before (next cursor $nextCursor)")
                    // Keep offering older pages while the next window can still contain
                    // something newer than the conversation's first known message. If the
                    // server never reported a first message, stop once a page is empty.
                    val more = currentWindow.oldestMessageAt
                        ?.let { nextCursor.isAfter(it) }
                        ?: older.isNotEmpty()
                    _threadState.value = state.copy(
                        window = nextWindow,
                        loadingOlder = false,
                        olderError = null,
                        olderCursor = nextCursor,
                        hasMoreOlder = more,
                    )
                }
                .onFailure { error ->
                    val state = _threadState.value ?: return@onFailure
                    if (state.chat.chatId != current.chat.chatId) return@onFailure
                    Log.e(TAG, "loading older messages failed: ${error.message}", error)
                    _threadState.value = state.copy(
                        loadingOlder = false,
                        olderError = loadErrorMessage(context, error, R.string.dms_older_failed),
                    )
                }
        }
    }

    // ------------------------------------------------------------------ new conversation

    /** Loads the student and teacher directory used by the new-message sheet. */
    fun ensurePeopleLoaded() {
        if (peopleJob?.isActive == true) return
        val current = _peopleState.value
        if (current is DmPeopleState.Ready || current is DmPeopleState.Loading) return

        if (!ConnectivityObserver.isOnline.value) {
            _peopleState.value = DmPeopleState.Error(context.getString(R.string.network_error))
            return
        }

        _peopleState.value = DmPeopleState.Loading
        peopleJob = viewModelScope.launch {
            runCatching {
                coroutineScope {
                    // Keep the two lookups independent so one failing source does not hide
                    // the other; if both fail the sheet shows the real error instead of an
                    // empty (and apparently valid) directory.
                    val studentsDeferred = async { runCatching { edupage.getStudents() ?: emptyList() } }
                    val teachersDeferred = async { runCatching { edupage.getTeachers() ?: emptyList() } }
                    val studentsResult = studentsDeferred.await()
                    val teachersResult = teachersDeferred.await()

                    if (studentsResult.isFailure && teachersResult.isFailure) {
                        throw studentsResult.exceptionOrNull()
                            ?: teachersResult.exceptionOrNull()
                            ?: IllegalStateException("Could not load the people directory")
                    }

                    (studentsResult.getOrNull().orEmpty() + teachersResult.getOrNull().orEmpty())
                        .filter { it.personId > 0 }
                        .map { it.toDmPerson() }
                        .filter { it.token != ownUserId }
                        .distinctBy { it.token }
                        .sortedBy { it.name.lowercase() }
                }
            }
                .onSuccess { people ->
                    Log.i(TAG, "loaded ${people.size} chat recipients")
                    _peopleState.value = DmPeopleState.Ready(people)
                }
                .onFailure { error ->
                    Log.e(TAG, "failed to load chat recipients: ${error.message}", error)
                    _peopleState.value = DmPeopleState.Error(
                        loadErrorMessage(context, error, R.string.dms_error),
                    )
                }
        }
    }

    fun retryPeople() {
        _peopleState.value = DmPeopleState.Idle
        ensurePeopleLoaded()
    }

    /**
     * Finds or starts a conversation. One selected person becomes a direct message, two or
     * more become a group (with the optional [name] as its title).
     */
    fun createConversation(tokens: List<String>, name: String? = null) {
        val clean = tokens.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty() || _createState.value.creating) return

        createJob?.cancel()
        _createState.value = DmCreateState(creating = true)
        createJob = viewModelScope.launch {
            runCatching { edupage.createChat(clean, name?.takeIf { it.isNotBlank() }) }
                .onSuccess { chat ->
                    _createState.value = DmCreateState()
                    val chats = (_listState.value as? DmListState.Success)?.chats.orEmpty()
                    _listState.value = DmListState.Success(
                        (chats.filter { it.chatId != chat.chatId } + chat)
                            .sortedByDescending { it.lastMessageAt },
                    )
                    openChat(chat)
                    refresh()
                }
                .onFailure { error ->
                    Log.e(TAG, "create chat failed: ${error.message}", error)
                    _createState.value = DmCreateState(
                        error = loadErrorMessage(context, error, R.string.dms_create_failed),
                    )
                }
        }
    }

    fun clearCreateError() {
        if (_createState.value.error != null) _createState.value = DmCreateState()
    }

    // ------------------------------------------------------------------ attachments

    /** Downloads a chat attachment into the cache and hands it to an external viewer. */
    fun downloadAttachment(attachment: ChatAttachment) {
        val key = attachment.src
        if (key.isBlank() || key in _downloading.value) return

        _downloading.value = _downloading.value + key
        viewModelScope.launch {
            try {
                val name = displayName(attachment)
                val dir = File(context.cacheDir, "chat_attachments").apply { mkdirs() }
                val destination = File(dir, "${key.hashCode().toUInt().toString(16)}-${sanitize(name)}")

                val downloaded = if (destination.length() > 0L) {
                    destination
                } else {
                    val bytes = edupage.downloadChatAttachment(key)
                        ?: throw IllegalStateException("empty attachment")
                    destination.writeBytes(bytes)
                    destination
                }
                if (downloaded.length() == 0L) throw IllegalStateException("empty file")
                openFile(downloaded, name)
            } catch (error: Exception) {
                Log.e(TAG, "attachment download failed for $key: ${error.message}", error)
                Toast.makeText(context, R.string.dms_download_failed, Toast.LENGTH_SHORT).show()
            } finally {
                _downloading.value = _downloading.value - key
            }
        }
    }

    /**
     * Returns a group's picture, reading the on-disk cache first so the avatar appears
     * immediately on the next launch. Only successful decodes are kept in memory: a failed
     * download must not hide the group behind the initials badge until the process dies.
     */
    suspend fun groupPicture(chat: Chat): ImageBitmap? {
        val url = chat.pictureUrl ?: return null
        val key = pictureKey(chat.chatId, url)
        pictureCache[key]?.let { return it }

        val bitmap = withContext(Dispatchers.IO) {
            val bytes = iconCache.read(chat.chatId, url)
                ?: runCatching { edupage.downloadChatGroupPicture(chat) }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?.also { iconCache.write(chat.chatId, url, it) }
            bytes?.let(::decodeAvatar)
        }
        if (bitmap != null) pictureCache[key] = bitmap
        return bitmap
    }

    /** Fills the disk cache for group avatars that were never shown, three downloads at a time. */
    private fun prefetchGroupIcons(chats: List<Chat>) {
        val missing = chats.mapNotNull { chat ->
            val url = chat.pictureUrl ?: return@mapNotNull null
            if (chat.isGroup && !iconCache.contains(chat.chatId, url)) chat to url else null
        }
        if (missing.isEmpty() || iconJob?.isActive == true) return

        iconJob = viewModelScope.launch {
            missing.chunked(PREFETCH_BATCH).forEach { batch ->
                batch.map { (chat, url) ->
                    async {
                        runCatching { edupage.downloadChatGroupPicture(chat) }
                            .getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { bytes -> iconCache.write(chat.chatId, url, bytes) }
                    }
                }.awaitAll()
            }
        }
    }

    private fun pictureKey(chatId: Int, url: String): String = "$chatId:${url.hashCode()}"

    private fun decodeAvatar(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= AVATAR_TARGET_PX) sample *= 2

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }

    // ------------------------------------------------------------------ helpers

    private fun EduAccount.toDmPerson(): DmPerson = DmPerson(
        token = when (accountType) {
            EduAccountType.STUDENT -> "Student-$personId"
            EduAccountType.TEACHER -> "Ucitel-$personId"
            EduAccountType.PARENT -> "Rodic-$personId"
        },
        name = name,
        isTeacher = accountType == EduAccountType.TEACHER,
    )

    private fun displayName(attachment: ChatAttachment): String =
        attachment.name?.takeIf { it.isNotBlank() }
            ?: attachment.src.substringAfterLast('/').substringBefore('?').ifBlank { "attachment" }

    /**
     * Merges messages from several EduPage slices. Messages are keyed by `spravaid`; the
     * copy that arrives later wins, but it never loses a sender name or attachments that the
     * earlier copy already had.
     */
    private fun List<ChatMessage>.mergeMessages(): List<ChatMessage> {
        if (isEmpty()) return this
        val byKey = LinkedHashMap<String, ChatMessage>()
        for (message in this) {
            val key = message.messageId?.let { "id:$it" }
                ?: "tmp:${message.senderId}:${message.timestamp}:${message.text}:${message.attachments.joinToString { it.src }}"
            val existing = byKey[key]
            byKey[key] = if (existing == null) {
                message
            } else {
                message.copy(
                    senderName = message.senderName ?: existing.senderName,
                    attachments = message.attachments.ifEmpty { existing.attachments },
                )
            }
        }
        return byKey.values.sortedWith(
            compareBy<ChatMessage>({ it.timestamp == null }, { it.timestamp }, { it.messageId ?: 0 }),
        )
    }

    private fun List<ChatMessage>.withParticipantNames(
        participants: Map<String, ChatParticipant>,
    ): List<ChatMessage> {
        if (participants.isEmpty()) return this
        return map { message ->
            if (message.senderName != null) {
                message
            } else {
                message.copy(
                    senderName = participants[message.senderId]?.name?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private fun hasOlderMessages(window: ChatWindow, cursor: LocalDateTime?): Boolean {
        val oldestLoaded = cursor ?: window.messages.firstOrNull()?.timestamp ?: return false
        val oldestEver = window.oldestMessageAt
        return if (oldestEver != null) oldestLoaded.isAfter(oldestEver) else true
    }

    private fun List<ChatMessage>.withOptimistic(
        chatId: Int,
        senderId: String,
        senderName: String?,
        text: String,
        messageId: Int?,
        attachments: List<ChatAttachment>,
    ): List<ChatMessage> {
        if (messageId != null && any { it.messageId == messageId }) return this

        // When the server does not return an id, do not append a second identical bubble.
        val attachmentKeys = attachments.map { it.src }
        val recent = LocalDateTime.now().minusMinutes(2)
        val alreadyThere = any { message ->
            message.senderId == senderId &&
                message.text == text &&
                message.attachments.map { it.src } == attachmentKeys &&
                message.timestamp?.isAfter(recent) == true
        }
        if (alreadyThere) return this

        return this + ChatMessage(
            messageId = messageId,
            chatId = chatId,
            senderId = senderId,
            text = text,
            timestamp = LocalDateTime.now(),
            attachments = attachments,
            senderName = senderName,
        )
    }

    private fun openFile(file: File, displayName: String) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeOf(displayName, file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (error: Exception) {
            Log.e(TAG, "no activity can open $displayName", error)
            Toast.makeText(context, R.string.dms_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "attachment" }

    private fun mimeOf(name: String, file: File): String {
        val ext = name.substringAfterLast('.', "").ifBlank { file.extension }.lowercase()
        val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!fromMap.isNullOrBlank()) return fromMap
        return when (ext) {
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            else -> "*/*"
        }
    }
}