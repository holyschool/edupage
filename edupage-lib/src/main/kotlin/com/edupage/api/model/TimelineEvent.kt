package com.edupage.api.model

import com.google.gson.JsonObject
import java.time.LocalDateTime

data class PollAnswer(
    val id: String,
    val text: String,
    val votes: List<String> = emptyList(),
)

/** A file attached to a message, reply or homework. [url] is absolute. */
data class MessageAttachment(
    val url: String,
    val name: String,
)

data class TimelineEvent(
    val timelineId: Int,
    val type: String?,
    val timestamp: LocalDateTime?,
    val authorId: String?,
    val authorName: String?,
    val title: String?,
    val text: String?,
    val reactionTo: Int?,
    val isImportant: Boolean = false,
    val pollAnswers: List<PollAnswer>? = null,
    val pollAnonymous: Boolean = false,
    val pollMultiple: Boolean = true,
    val myVotes: List<String> = emptyList(),
    val isDone: Boolean = false,
    val isStarred: Boolean = false,
    val reactionCount: Int = 0,
    val createdAt: LocalDateTime? = null,
    val isRemoved: Boolean = false,
    val subjectId: Int? = null,
    val attachments: List<MessageAttachment> = emptyList(),
    /**
     * Raw `data` object of the timeline item. Kept for event-specific parsers
     * (absence notes, payments, lost & found) that read fields the generic
     * model does not surface.
     */
    val additionalData: JsonObject? = null,
    /** `cas_udalosti` — the moment the event refers to (e.g. the absent day). */
    val eventTime: LocalDateTime? = null,
)

