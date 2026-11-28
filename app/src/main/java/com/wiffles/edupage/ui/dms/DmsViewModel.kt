package com.wiffles.edupage.ui.dms

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.model.chats.Chat
import com.edupage.api.model.chats.ChatMessage
import com.edupage.api.model.chats.ChatWindow
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.util.loadErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
)

/**
 * Direct messages and group chats. The list is fetched when the screen opens; opening a
 * conversation pulls its window. Sending posts through EduPage's chat sync endpoint and then
 * refreshes the window so the server's ordering wins.
 */
@HiltViewModel
class DmsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
) : ViewModel() {

    private val _listState = MutableStateFlow<DmListState>(DmListState.Loading)
    val listState: StateFlow<DmListState> = _listState.asStateFlow()

    private val _threadState = MutableStateFlow<DmThreadState?>(null)
    val threadState: StateFlow<DmThreadState?> = _threadState.asStateFlow()

    val ownUserId: String?
        get() = edupage.getUserId()

    private var listJob: Job? = null
    private var threadJob: Job? = null
    private var sendJob: Job? = null

    private val pictureCache = mutableMapOf<Int, ImageBitmap?>()

    /** Called when the overlay opens; keeps the previous list visible while refreshing. */
    fun onScreenVisible() {
        refresh()
    }

    fun refresh() {
        val current = _listState.value
        if (current is DmListState.Loading || (current is DmListState.Success && current.refreshing)) return
        listJob?.cancel()
        _listState.value = when (current) {
            is DmListState.Success -> current.copy(refreshing = true)
            else -> DmListState.Loading
        }
        listJob = viewModelScope.launch {
            runCatching { edupage.getChats() }
                .onSuccess { chats ->
                    _listState.value = DmListState.Success(chats.sortedByDescending { it.lastMessageAt })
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
        _threadState.value = DmThreadState(chat = chat, loading = true)
        loadThread(chat.chatId)
    }

    fun closeChat() {
        threadJob?.cancel()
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
                    _threadState.value = current.copy(
                        chat = window.chat ?: current.chat,
                        window = window,
                        loading = false,
                        error = null,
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

    fun send(text: String) {
        val thread = _threadState.value ?: return
        val body = text.trim()
        if (body.isEmpty() || thread.sending) return

        sendJob?.cancel()
        _threadState.value = thread.copy(sending = true, sendError = null)
        sendJob = viewModelScope.launch {
            runCatching { edupage.sendChatMessage(thread.chat.chatId, body) }
                .onSuccess { result ->
                    val current = _threadState.value ?: return@onSuccess
                    if (current.chat.chatId != thread.chat.chatId) return@onSuccess

                    val refreshed = runCatching { edupage.getChat(thread.chat.chatId) }.getOrNull()
                    val window = if (refreshed != null) {
                        refreshed.copy(
                            messages = refreshed.messages.withOptimistic(
                                chatId = thread.chat.chatId,
                                senderId = ownUserId.orEmpty(),
                                senderName = null,
                                text = body,
                                messageId = result.messageId,
                            ),
                        )
                    } else {
                        current.window?.copy(
                            messages = current.window.messages.withOptimistic(
                                chatId = thread.chat.chatId,
                                senderId = ownUserId.orEmpty(),
                                senderName = null,
                                text = body,
                                messageId = result.messageId,
                            ),
                        )
                    }

                    _threadState.value = current.copy(
                        window = window,
                        loading = false,
                        sending = false,
                        sendError = null,
                    )
                    refresh()
                }
                .onFailure { error ->
                    val current = _threadState.value ?: return@onFailure
                    if (current.chat.chatId != thread.chat.chatId) return@onFailure
                    _threadState.value = current.copy(
                        sending = false,
                        sendError = loadErrorMessage(context, error, R.string.dms_send_failed),
                    )
                }
        }
    }

    /** Group pictures are downloaded once per chat and cached for the session. */
    suspend fun groupPicture(chat: Chat): ImageBitmap? {
        if (pictureCache.containsKey(chat.chatId)) return pictureCache[chat.chatId]
        if (chat.pictureUrl == null) {
            pictureCache[chat.chatId] = null
            return null
        }
        val bytes = runCatching { edupage.downloadChatGroupPicture(chat) }.getOrNull()
        val bitmap = bytes?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
        }
        pictureCache[chat.chatId] = bitmap
        return bitmap
    }

    private fun List<ChatMessage>.withOptimistic(
        chatId: Int,
        senderId: String,
        senderName: String?,
        text: String,
        messageId: Int?,
    ): List<ChatMessage> {
        if (messageId != null && any { it.messageId == messageId }) return this
        return this + ChatMessage(
            messageId = messageId,
            chatId = chatId,
            senderId = senderId,
            text = text,
            timestamp = LocalDateTime.now(),
            senderName = senderName,
        )
    }
}