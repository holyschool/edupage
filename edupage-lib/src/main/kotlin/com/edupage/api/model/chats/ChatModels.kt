package com.edupage.api.model.chats

import java.time.LocalDateTime

/** A file attached to a chat message. */
data class ChatAttachment(
    val src: String,
    val name: String? = null,
    val width: Int? = null,
    val height: Int? = null,
)

/** One participant of a chat (or one member of a group). */
data class ChatParticipant(
    val userId: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
) {
    val name: String
        get() = listOfNotNull(firstName?.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
}

/** A single message in a direct message or group chat. */
data class ChatMessage(
    val messageId: Int?,
    val chatId: Int?,
    val senderId: String,
    val text: String,
    val timestamp: LocalDateTime?,
    val attachments: List<ChatAttachment> = emptyList(),
    val senderName: String? = null,
)

/**
 * A direct message or a group conversation from EduPage's chat list.
 *
 * Tokens in [participantIds] distinguish the kinds: two plain user tokens
 * (`Student-1+Student-2`) are a direct message, while `Plan…`, `Trieda…`,
 * `Triedny…`, `Rodicko…`, `Ucitel*` and similar tokens form a group.
 */
data class Chat(
    val chatId: Int,
    val name: String?,
    val ucastnici: String,
    val participantIds: List<String>,
    val lastMessageAt: LocalDateTime? = null,
    val lastMessageText: String? = null,
    val unreadCount: Int = 0,
    val isDirect: Boolean = false,
    val isGroup: Boolean = false,
    /** Profile picture of a subject group, resolved through `dbi.groupsubjects`. */
    val pictureUrl: String? = null,
    val closeable: Boolean = true,
    val enabled: Boolean = true,
    /** The `userid` field EduPage puts on a chat row, used to identify ourselves when sending. */
    val ownerId: String? = null,
)

/** A single conversation, including its messages and participants. */
data class ChatWindow(
    val chatId: Int,
    val chat: Chat?,
    val participants: Map<String, ChatParticipant>,
    val messages: List<ChatMessage>,
    val lastRead: Map<String, LocalDateTime?> = emptyMap(),
    val enabled: Boolean = true,
    /**
     * Timestamp of the oldest message that exists in this conversation, as reported by
     * EduPage. It lets the UI tell whether "show older messages" still has anything to load.
     */
    val oldestMessageAt: LocalDateTime? = null,
) {
    val pictureUrl: String?
        get() = chat?.pictureUrl
}

/** Result of a chat data-sync request. */
data class ChatSendResult(
    val actionKey: String,
    val accepted: Boolean,
    val messageId: Int? = null,
)