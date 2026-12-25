package com.wiffles.edupage.ui.messages

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.model.EduCloudFile
import com.edupage.api.model.TimelineEvent
import com.edupage.api.model.people.EduAccount
import com.wiffles.edupage.R
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.LocalHomeworkStore
import com.wiffles.edupage.data.MessagesViewMode
import com.wiffles.edupage.data.TimelineCache
import com.wiffles.edupage.network.BackendRegistrationManager
import com.wiffles.edupage.ui.util.isNetworkError
import com.wiffles.edupage.ui.util.loadErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.abs

private const val PAGE_SIZE = 20

private data class PreparedTimeline(
    val events: List<TimelineEvent>,
    val unread: Int,
    val groups: List<MessageGroup>,
)

private val HIDDEN_TYPES = setOf(
    "h_timetable", "h_dailyplan", "h_clearplany", "h_pripravy",
    "h_clearcache", "h_cleardbi", "h_clearisicdata",
)

/**
 * Notification types that render as the "Grade" category. The default Messages view hides
 * them, so the unread badge must hide them too or it counts messages the inbox never shows.
 */
internal val GRADE_TYPES = setOf("znamka", "znamkydoc", "h_znamky", "settings")

internal fun isGradeType(type: String?): Boolean = type?.lowercase() in GRADE_TYPES

data class MessageGroup(
    val main: TimelineEvent,
    val replies: List<TimelineEvent> = emptyList()
)

/** True when an event has something meaningful to show (body, title, attachment or poll). */
internal fun TimelineEvent.hasContent(): Boolean =
    !text.isNullOrBlank() ||
        !title.isNullOrBlank() ||
        attachments.isNotEmpty() ||
        !pollAnswers.isNullOrEmpty()

sealed interface MessagesUiState {
    object Loading : MessagesUiState
    data class Error(val message: String) : MessagesUiState
    data class Success(
        val groups: List<MessageGroup>,
        val isRefreshing: Boolean = false,
        val isLoadingMore: Boolean = false,
        val canLoadMore: Boolean = true,
        val seenIds: Set<Int> = emptySet(),
        /** Newest timeline id up to which every message counts as read. */
        val readAllThrough: Int = -1,
        val isSending: Boolean = false,
        val sendError: String? = null,
    ) : MessagesUiState
}

/** Read check that also honours the "mark all" watermark covering unloaded history. */
internal fun MessagesUiState.Success.isSeen(timelineId: Int): Boolean =
    (timelineId > 0 && timelineId <= readAllThrough) || timelineId in seenIds

sealed interface RecipientsState {
    object Idle : RecipientsState
    object Loading : RecipientsState
    data class Ready(val recipients: List<EduAccount>) : RecipientsState
    data class Error(val message: String) : RecipientsState
}

@HiltViewModel
class MessagesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
    private val prefs: AppPreferences,
    private val cache: TimelineCache,
    private val backendRegistrationManager: BackendRegistrationManager,
    private val homeworkStore: LocalHomeworkStore,
) : ViewModel() {

    companion object {
        private const val TAG = "MessagesViewModel"
    }

    private val _uiState = MutableStateFlow<MessagesUiState>(MessagesUiState.Loading)
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()

    private val _recipientsState = MutableStateFlow<RecipientsState>(RecipientsState.Idle)
    val recipientsState: StateFlow<RecipientsState> = _recipientsState.asStateFlow()

    private val _batchGroupsState = MutableStateFlow<BatchGroupsState>(BatchGroupsState.Idle)
    val batchGroupsState: StateFlow<BatchGroupsState> = _batchGroupsState.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _importedHomework = MutableStateFlow(0)
    val importedHomework: StateFlow<Int> = _importedHomework.asStateFlow()

    fun consumeImportedHomework() {
        _importedHomework.value = 0
    }

    /**
     * A message notification asked for one specific timeline entry. The Messages screen resolves
     * it against the real groups (with replies and working actions) instead of opening a detached
     * preview sheet, and clears the request once the message has been shown.
     */
    private val _pendingOpenMessage = MutableStateFlow<Int?>(null)
    val pendingOpenMessage: StateFlow<Int?> = _pendingOpenMessage.asStateFlow()

    fun requestOpenMessage(timelineId: Int) {
        if (timelineId <= 0) return
        _pendingOpenMessage.value = timelineId
        // The notification can arrive before the tab has ever fetched the timeline.
        onScreenVisible()
    }

    fun consumePendingOpenMessage() {
        _pendingOpenMessage.value = null
    }

    val viewModeFlow: Flow<MessagesViewMode> = prefs.messagesViewModeFlow
    val priorityFlow: Flow<Boolean> = prefs.messagesPriorityFlow
    val newOnTopFlow: Flow<Boolean> = prefs.messagesNewOnTopFlow
    val expressiveShapesFlow: Flow<Boolean> = prefs.expressiveShapesFlow

    /** Manually pinned conversations. Independent of starring. */
    val pinnedMessageIdsFlow: Flow<Set<Int>> = prefs.pinnedMessageIdsFlow

    fun toggleMessagePinned(timelineId: Int) {
        if (timelineId <= 0) return
        prefs.toggleMessagePinned(timelineId)
    }

    fun setViewMode(mode: MessagesViewMode) {
        prefs.messagesViewMode = mode
        updateUnreadCount()
    }

    fun setPriorityMessages(value: Boolean) {
        prefs.messagesPriority = value
    }

    fun setNewOnTop(value: Boolean) {
        prefs.messagesNewOnTop = value
    }

    private var allEvents: List<TimelineEvent> = emptyList()

    private var historyMonthsBack: Int = 1

    private var loadJob: Job? = null

    private var screenVisible = false
    private var networkLoadStarted = false

    init {
        Log.i(TAG, "init: loading timeline")
        loadInitial()
    }

    /**
     * The shell builds this view model during startup only so the bottom bar can show the
     * unread badge. Reading the cache is enough for that; the network fetch is postponed until
     * the Messages tab is actually shown, so it no longer competes with the overview load for
     * the CPU and the connection during the first seconds of a cold start.
     */
    fun onScreenVisible() {
        if (screenVisible) return
        screenVisible = true
        startNetworkLoad()
    }

    private fun startNetworkLoad() {
        if (networkLoadStarted) return
        networkLoadStarted = true
        loadJob = viewModelScope.launch {
            fetchAndUpdate(backgroundUpdate = _uiState.value is MessagesUiState.Success)
        }
    }

    fun refresh() {
        Log.i(TAG, "refresh triggered")
        networkLoadStarted = true
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _uiState.value
            if (current is MessagesUiState.Success) {
                _uiState.value = current.copy(isRefreshing = true)
            } else {
                _uiState.value = MessagesUiState.Loading
            }
            historyMonthsBack = 1
            fetchAndUpdate(backgroundUpdate = current is MessagesUiState.Success)
        }
    }

    fun loadMore() {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        if (current.isLoadingMore || !current.canLoadMore) return
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) return
        Log.i(TAG, "loadMore: historyMonthsBack=$historyMonthsBack")
        viewModelScope.launch {
            _uiState.value = current.copy(isLoadingMore = true)
            try {
                val dateFrom = LocalDate.now().minusMonths(historyMonthsBack.toLong() + 1)
                historyMonthsBack++
                val newEvents = edupage.getNotificationHistory(dateFrom)
                    .sortedByDescending { it.timestamp }

                val existingIds = allEvents.map { it.timelineId }.toSet()
                val newUnique = newEvents.filter { it.timelineId !in existingIds }
                allEvents = (allEvents + newUnique).sortedByDescending { it.timestamp }

                cache.save(allEvents)
                updateUnreadCount()
                val canLoadMore = newUnique.size >= PAGE_SIZE
                Log.i(TAG, "loadMore: got ${newUnique.size} new items, canLoadMore=$canLoadMore")
                _uiState.value = current.copy(
                    groups        = allEvents.toGroups(),
                    isLoadingMore = false,
                    canLoadMore   = canLoadMore,
                    seenIds       = prefs.getSeenTimelineIds(),
                    readAllThrough = prefs.readAllTimelineId,
                )
            } catch (e: Exception) {
                Log.e(TAG, "loadMore failed: ${e.message}", e)
                _uiState.value = current.copy(isLoadingMore = false)
            }
        }
    }

    fun markAllSeen() {
        val current = _uiState.value as? MessagesUiState.Success ?: return

        // Important messages must stay unread until the user opens one and confirms
        // the "Important message" warning. A blanket read watermark would silently
        // swallow them, so cap it just below the oldest unread important message and
        // register the remaining non-important ids explicitly.
        val unseenImportantIds = allEvents
            .filter { it.isImportant && !prefs.isTimelineSeen(it.timelineId) }
            .map { it.timelineId }
        val watermarkCap = unseenImportantIds.minOrNull()?.minus(1) ?: Int.MAX_VALUE
        val nonImportantIds = allEvents.filter { !it.isImportant }.map { it.timelineId }

        val newest = minOf(
            maxOf(nonImportantIds.maxOrNull() ?: 0, prefs.readAllTimelineId),
            watermarkCap,
        )
        if (newest > 0) prefs.markAllTimelineSeenThrough(newest)
        prefs.markTimelineIdsSeen(nonImportantIds)
        _uiState.value = current.copy(
            seenIds = prefs.getSeenTimelineIds(),
            readAllThrough = prefs.readAllTimelineId,
        )
        updateUnreadCount()
        viewModelScope.launch {
            // Recent ids go out immediately; the rest of the history is walked in the
            // background so receipts for never-loaded messages reach the server too.
            backendRegistrationManager.markMessagesRead(nonImportantIds)
            nonImportantIds.forEach { id -> try { edupage.markMessageSeen(id) } catch (_: Exception) {} }

            val allIds = fetchAllHistoryEvents()
                .filter { !it.isImportant }
                .mapTo(mutableSetOf()) { it.timelineId }
            val olderIds = allIds - nonImportantIds.toSet()
            if (olderIds.isNotEmpty()) {
                Log.i(TAG, "markAllSeen: registering ${olderIds.size} older ids")
                olderIds.chunked(500).forEach { chunk ->
                    backendRegistrationManager.markMessagesRead(chunk)
                }
            }
        }
    }

    /** Every timeline event we can reach, walking further back in coarse steps. */
    private suspend fun fetchAllHistoryEvents(): List<TimelineEvent> {
        val events = allEvents.toMutableList()
        for (months in listOf(6L, 12L, 24L, 36L)) {
            val batch = runCatching {
                edupage.getTimelineHistory(LocalDate.now().minusMonths(months))
            }.getOrNull() ?: continue
            events += batch
        }
        return events.distinctBy { it.timelineId }
    }

    fun markMessageSeen(timelineId: Int, allowImportant: Boolean = false) {
        if (timelineId <= 0) return
        // Important messages are only ever marked read from the explicit consent
        // dialog. Every other caller (notification deep links, "mark all", scroll
        // visibility) must leave them unread for the teacher.
        if (!allowImportant) {
            val event = allEvents.find { it.timelineId == timelineId }
            if (event?.isImportant == true) return
        }
        // Already covered by an earlier read or by the mark-all watermark: no need to hit
        // the network again for every recomposition/scroll.
        if (prefs.isTimelineSeen(timelineId)) return
        prefs.markTimelineIdsSeen(listOf(timelineId))
        if (timelineId > prefs.lastTimelineId) prefs.lastTimelineId = timelineId
        val current = _uiState.value as? MessagesUiState.Success
        if (current != null) {
            _uiState.value = current.copy(
                seenIds = prefs.getSeenTimelineIds(),
                readAllThrough = prefs.readAllTimelineId,
            )
        }
        updateUnreadCount()
        viewModelScope.launch {
            backendRegistrationManager.markMessagesRead(listOf(timelineId))
            try { edupage.markMessageSeen(timelineId) } catch (_: Exception) {}
        }
    }

    fun getEventById(timelineId: Int): TimelineEvent? {
        return allEvents.find { it.timelineId == timelineId }
    }

    fun loadRecipients() {
        if (_recipientsState.value is RecipientsState.Loading ||
            _recipientsState.value is RecipientsState.Ready) return
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) {
            _recipientsState.value = RecipientsState.Error(context.getString(R.string.network_error))
            return
        }
        viewModelScope.launch {
            _recipientsState.value = RecipientsState.Loading
            try {
                // runCatching keeps an inline failure from cancelling this coroutine before await().
                val studentsDeferred = async { runCatching { edupage.getStudents() ?: emptyList() } }
                val teachersDeferred = async { runCatching { edupage.getTeachers() ?: emptyList() } }
                val students = studentsDeferred.await().getOrThrow()
                // EduPage's `Student` recipient targets the student *and their parents*;
                // `StudentOnly` targets just the student. Default to student-only; the
                // composer's "Include parents" switch opts back into `Student`.
                students.forEach { it.setStudentOnly(true) }
                val all: List<EduAccount> = students + teachersDeferred.await().getOrThrow()
                Log.i(TAG, "loaded ${all.size} recipients")
                _recipientsState.value = RecipientsState.Ready(all)
            } catch (e: Exception) {
                Log.e(TAG, "failed to load recipients: ${e.message}", e)
                _recipientsState.value = RecipientsState.Error(
                    if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    fun loadBatchGroups() {
        if (_batchGroupsState.value is BatchGroupsState.Loading ||
            _batchGroupsState.value is BatchGroupsState.Ready) return
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) {
            _batchGroupsState.value = BatchGroupsState.Error(context.getString(R.string.network_error))
            return
        }
        viewModelScope.launch {
            _batchGroupsState.value = BatchGroupsState.Loading
            try {
                val classesDeferred = async { runCatching { edupage.getClasses() ?: emptyList() } }
                val allStudentsDeferred = async { runCatching { edupage.getAllStudents() ?: emptyList() } }
                val teachersDeferred = async { runCatching { edupage.getTeachers() ?: emptyList() } }
                // Full names are only available for the logged-in student's own class; every
                // other class can only be listed by initials (EduPage's maindbi restriction).
                val ownStudentsDeferred = async { runCatching { edupage.getStudents() ?: emptyList() } }

                val classes = classesDeferred.await().getOrElse { emptyList() }
                val allStudents = allStudentsDeferred.await().getOrThrow()
                val teachers = teachersDeferred.await().getOrElse { emptyList() }
                val ownStudents = ownStudentsDeferred.await().getOrElse { emptyList() }
                val ownNames = ownStudents.associate { it.personId to it.name }

                fun studentName(student: com.edupage.api.model.people.EduStudentSkeleton): String =
                    ownNames[student.personId] ?: student.nameShort

                val studentsByClass = allStudents
                    .mapNotNull { student -> student.classId?.let { abs(it) to student } }
                    .groupBy({ it.first }, { it.second })

                val groups = mutableListOf<BatchGroup>()

                groups += BatchGroup(
                    id = "school_all",
                    title = context.getString(R.string.batch_entire_school),
                    withParentsToken = "*",
                    studentsOnlyToken = null,
                    memberNames = (allStudents.map { studentName(it) } + teachers.map { it.name }).sorted(),
                    memberKind = BatchMemberKind.MIXED,
                    category = BatchCategory.SCHOOL,
                )

                if (allStudents.isNotEmpty()) {
                    groups += BatchGroup(
                        id = "students_all",
                        title = context.getString(R.string.batch_all_students),
                        withParentsToken = "Student*",
                        studentsOnlyToken = "StudentOnly*",
                        memberNames = allStudents.map { studentName(it) }.sorted(),
                        memberKind = BatchMemberKind.STUDENTS,
                        category = BatchCategory.SCHOOL,
                    )
                }
                if (teachers.isNotEmpty()) {
                    groups += BatchGroup(
                        id = "teachers_all",
                        title = context.getString(R.string.batch_all_teachers),
                        withParentsToken = "Ucitel*",
                        studentsOnlyToken = null,
                        memberNames = teachers.map { it.name }.sorted(),
                        memberKind = BatchMemberKind.TEACHERS,
                        category = BatchCategory.SCHOOL,
                    )
                }

                data class ClassEntry(
                    val id: Int,
                    val name: String,
                    val grade: Int?,
                    val members: List<String>,
                )

                val classEntries = classes
                    .filter { abs(it.classId) in studentsByClass }
                    .map { eduClass ->
                        val classId = abs(eduClass.classId)
                        ClassEntry(
                            id = classId,
                            name = eduClass.name ?: "#$classId",
                            grade = eduClass.grade ?: gradeFromClassName(eduClass.name),
                            members = studentsByClass[classId].orEmpty()
                                .map { studentName(it) }
                                .sorted(),
                        )
                    }
                    .sortedWith(compareBy({ it.grade ?: Int.MAX_VALUE }, { it.name }))

                // Multiple classes per grade get their own "whole grade" token. A grade with a
                // single class is already covered by that class entry, so it is not duplicated.
                classEntries
                    .mapNotNull { entry -> entry.grade?.let { it to entry } }
                    .groupBy({ it.first }, { it.second })
                    .toSortedMap()
                    .forEach { (grade, entries) ->
                        if (entries.size < 2) return@forEach
                        groups += BatchGroup(
                            id = "grade_$grade",
                            title = context.getString(R.string.batch_grade_label, grade),
                            withParentsToken = entries.joinToString(";") { "Trieda-${it.id}" },
                            studentsOnlyToken = entries.joinToString(";") { "StudTrieda-${it.id}" },
                            memberNames = entries.flatMap { it.members }.sorted(),
                            memberKind = BatchMemberKind.STUDENTS,
                            category = BatchCategory.GRADE,
                        )
                    }

                classEntries.forEach { entry ->
                    groups += BatchGroup(
                        id = "class_${entry.id}",
                        title = entry.name,
                        withParentsToken = "Trieda-${entry.id}",
                        studentsOnlyToken = "StudTrieda-${entry.id}",
                        memberNames = entry.members,
                        memberKind = BatchMemberKind.STUDENTS,
                        category = BatchCategory.CLASS,
                    )
                }

                Log.i(TAG, "loaded ${groups.size} batch groups")
                _batchGroupsState.value = BatchGroupsState.Ready(groups)
            } catch (e: Exception) {
                Log.e(TAG, "failed to load batch groups: ${e.message}", e)
                _batchGroupsState.value = BatchGroupsState.Error(
                    if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    fun sendBatchMessage(
        recipientIds: List<String>,
        body: String,
        important: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
    ) {
        if (recipientIds.isEmpty() || body.isBlank()) return
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            _uiState.value = current.copy(isSending = true, sendError = null)
            try {
                edupage.sendMessageToRecipientIds(recipientIds, body, important, files)
                Log.i(TAG, "batch message sent, refreshing")

                historyMonthsBack = 1
                fetchAndUpdate(backgroundUpdate = true)
            } catch (e: Exception) {
                Log.e(TAG, "sendBatchMessage failed: ${e.message}", e)
                val afterSend = _uiState.value as? MessagesUiState.Success ?: current
                _uiState.value = afterSend.copy(
                    isSending = false,
                    sendError = if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    fun sendMessage(
        recipients: List<EduAccount>,
        body: String,
        important: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
        includeParents: Boolean = false,
    ) {
        if (recipients.isEmpty() || body.isBlank()) return
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            _uiState.value = current.copy(isSending = true, sendError = null)
            try {
                edupage.sendMessage(recipients, body, important, files, includeParents)
                Log.i(TAG, "message sent, refreshing")

                historyMonthsBack = 1
                fetchAndUpdate(backgroundUpdate = true)
            } catch (e: Exception) {
                Log.e(TAG, "sendMessage failed: ${e.message}", e)
                val afterSend = _uiState.value as? MessagesUiState.Success ?: current
                _uiState.value = afterSend.copy(
                    isSending = false,
                    sendError = if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    fun clearSendError() {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        _uiState.value = current.copy(sendError = null)
    }

    fun getCurrentUserId(): String? = edupage.getUserId()

    fun sendReply(body: String, replyToTimelineId: Int, recipientUserString: String?) {
        if (body.isBlank()) return
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            _uiState.value = current.copy(isSending = true, sendError = null)
            try {
                val sentId = edupage.sendReply(recipientUserString, body, replyToTimelineId)
                Log.i(
                    TAG,
                    "reply sent to $replyToTimelineId (id=$sentId, recipient=${recipientUserString ?: "<all>"}), refreshing",
                )
                if (sentId < 0) throw IllegalStateException(context.getString(R.string.messages_send_error))
                historyMonthsBack = 1
                fetchAndUpdate(backgroundUpdate = true)
            } catch (e: Exception) {
                Log.e(TAG, "sendReply failed: ${e.message}", e)
                val afterSend = _uiState.value as? MessagesUiState.Success ?: current
                _uiState.value = afterSend.copy(
                    isSending = false,
                    sendError = if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    fun deleteMessage(timelineId: Int) {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            try {
                edupage.deleteMessage(timelineId)
                allEvents = allEvents.filter { it.timelineId != timelineId }
                cache.save(allEvents)
                val pinned = prefs.pinnedMessageIds
                if (timelineId in pinned) prefs.pinnedMessageIds = pinned - timelineId
                _uiState.value = current.copy(
                    groups = allEvents.toGroups(),
                    seenIds = prefs.getSeenTimelineIds(),
                    readAllThrough = prefs.readAllTimelineId,
                )
                updateUnreadCount()
            } catch (e: Exception) {
                Log.e(TAG, "deleteMessage failed: ${e.message}", e)
            }
        }
    }

    fun likeMessage(timelineId: Int, liked: Boolean) {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            try {
                edupage.likeMessage(timelineId, liked)
                replaceEvent(timelineId) { it.copy(reactionCount = (it.reactionCount + if (liked) 1 else -1).coerceAtLeast(0)) }
            } catch (e: Exception) {
                Log.e(TAG, "likeMessage failed: ${e.message}", e)
            }
        }
    }

    fun toggleMessageDone(timelineId: Int, done: Boolean) {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            try {
                edupage.toggleMessageDone(timelineId, done)
                replaceEvent(timelineId) { it.copy(isDone = done) }
            } catch (e: Exception) {
                Log.e(TAG, "toggleMessageDone failed: ${e.message}", e)
            }
        }
    }

    fun toggleMessageStarred(timelineId: Int, starred: Boolean) {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            try {
                edupage.toggleMessageStarred(timelineId, starred)
                replaceEvent(timelineId) { it.copy(isStarred = starred) }
            } catch (e: Exception) {
                Log.e(TAG, "toggleMessageStarred failed: ${e.message}", e)
            }
        }
    }

    fun voteOnPoll(timelineId: Int, answerIds: List<String>) {
        if (answerIds.isEmpty()) return
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            try {
                edupage.voteOnPoll(timelineId, answerIds)
                replaceEvent(timelineId) { it.copy(myVotes = answerIds) }
                fetchAndUpdate(backgroundUpdate = true)
            } catch (e: Exception) {
                Log.e(TAG, "voteOnPoll failed: ${e.message}", e)
                val afterSend = _uiState.value as? MessagesUiState.Success ?: current
                _uiState.value = afterSend.copy(
                    sendError = if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    private fun replaceEvent(timelineId: Int, transform: (TimelineEvent) -> TimelineEvent) {
        val current = _uiState.value as? MessagesUiState.Success ?: return
        allEvents = allEvents.map { if (it.timelineId == timelineId) transform(it) else it }
        cache.save(allEvents)
        _uiState.value = current.copy(
            groups = allEvents.toGroups(),
            seenIds = prefs.getSeenTimelineIds(),
            readAllThrough = prefs.readAllTimelineId,
        )
    }

    suspend fun uploadFile(file: java.io.File): EduCloudFile = edupage.cloudUpload(file)

    /** Signature appended to outgoing messages, read once when the composer opens. */
    val messageSignature: String get() = prefs.messageSignature

    fun setMessageSignature(value: String) {
        prefs.messageSignature = value
    }

    suspend fun sendPoll(
        recipients: List<EduAccount>,
        question: String,
        answers: List<String>,
        anonymous: Boolean = false,
        singleChoice: Boolean = false,
        includeParents: Boolean = false,
    ) {
        if (recipients.isEmpty() || question.isBlank() || answers.isEmpty()) return
        val current = _uiState.value as? MessagesUiState.Success ?: return
        viewModelScope.launch {
            _uiState.value = current.copy(isSending = true, sendError = null)
            try {
                edupage.createPoll(
                    recipients, question, answers, anonymous, singleChoice,
                    includeParents = includeParents,
                )
                historyMonthsBack = 1
                fetchAndUpdate(backgroundUpdate = true)
            } catch (e: Exception) {
                Log.e(TAG, "sendPoll failed: ${e.message}", e)
                val afterSend = _uiState.value as? MessagesUiState.Success ?: current
                _uiState.value = afterSend.copy(
                    isSending = false,
                    sendError = if (e.isNetworkError())
                        context.getString(R.string.network_error)
                    else
                        e.message ?: context.getString(R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    private fun updateUnreadCount() {
        _unreadCount.value = countUnread(allEvents.toGroups())
    }

    /**
     * Unread conversations, matching what the inbox actually lists: hidden timeline types are
     * dropped by [toGroups], and the default Messages view also hides grade entries. Counting
     * raw events used to badge messages that had no row anywhere in the tab.
     */
    private fun countUnread(groups: List<MessageGroup>): Int {
        val hideGrades = prefs.messagesViewMode == MessagesViewMode.MESSAGES
        return groups.count { group ->
            val hidden = hideGrades && isGradeType(group.main.type)
            !hidden && (
                !prefs.isTimelineSeen(group.main.timelineId) ||
                    group.replies.any { !prefs.isTimelineSeen(it.timelineId) }
                )
        }
    }

    private fun List<TimelineEvent>.toGroups(): List<MessageGroup> {
        val filtered = filter { it.type?.lowercase() !in HIDDEN_TYPES }
        val mains = filtered.filter { it.reactionTo == null || it.reactionTo == 0 }
        // Reactions/read-receipts can arrive as reply events with no body; drop those so
        // they don't render as phantom empty replies.
        val replies = filtered.filter { it.reactionTo != null && it.reactionTo != 0 && it.hasContent() }

        return mains.map { main ->
            MessageGroup(
                main = main,
                replies = replies.filter { it.reactionTo == main.timelineId }
                    .sortedBy { it.timestamp }
            )
        }.sortedByDescending { it.main.timestamp ?: it.replies.maxOfOrNull { r -> r.timestamp ?: java.time.LocalDateTime.MIN } ?: java.time.LocalDateTime.MIN }
    }

    private fun loadInitial() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Reading and parsing the cache is file I/O, so keep it off the main thread.
            val cached = withContext(Dispatchers.IO) { cache.load() }
            if (cached != null) {
                val (events, isStale) = cached
                // Sorting, grouping and the seen-id diff are pure CPU work; do them on a
                // background dispatcher so they cannot stall the first frames.
                val prepared = withContext(Dispatchers.Default) {
                    val sorted = events.sortedByDescending { it.timestamp }
                    val groups = sorted.toGroups()
                    PreparedTimeline(
                        events = sorted,
                        unread = countUnread(groups),
                        groups = groups,
                    )
                }
                allEvents = prepared.events
                _unreadCount.value = prepared.unread
                Log.i(TAG, "cache hit: ${events.size} events, stale=$isStale")
                _uiState.value = MessagesUiState.Success(
                    groups       = prepared.groups,
                    isRefreshing = isStale,
                    canLoadMore  = true,
                    seenIds      = prefs.getSeenTimelineIds(),
                    readAllThrough = prefs.readAllTimelineId,
                )
                // Registering the local read state with the backend is a network call, so let
                // the cached list be usable first.
                launch { syncReadState() }
                if (!isStale) return@launch
            } else {
                _uiState.value = MessagesUiState.Loading
            }
            // Only fetch from the network once the Messages tab is on screen; otherwise the
            // shell's badge would trigger a full timeline download during app startup.
            if (screenVisible) startNetworkLoad()
        }
    }

    private suspend fun fetchAndUpdate(backgroundUpdate: Boolean) {
        if (!com.wiffles.edupage.ui.util.ConnectivityObserver.isOnline.value) {
            val offline = _uiState.value
            if (offline is MessagesUiState.Success) {
                _uiState.value = offline.copy(isRefreshing = false, isLoadingMore = false)
            } else {
                _uiState.value = MessagesUiState.Error(context.getString(R.string.offline_no_cache))
            }
            return
        }
        try {
            syncReadState()
            val events = edupage.getNotifications()
                .sortedByDescending { it.timestamp }
            allEvents = events
            cache.save(events)
            val imported = homeworkStore.importFromMessages(events)
            if (imported > 0) _importedHomework.value = imported
            updateUnreadCount()
            val groups = events.toGroups()
            Log.i(TAG, "fetchAndUpdate: ${events.size} events")
            _uiState.value = MessagesUiState.Success(
                groups       = groups,
                isRefreshing = false,
                canLoadMore  = true,
                seenIds      = prefs.getSeenTimelineIds(),
                readAllThrough = prefs.readAllTimelineId,
            )
        } catch (e: Exception) {
            val current = _uiState.value
            if (backgroundUpdate && current is MessagesUiState.Success) {
                Log.w(TAG, "background fetch failed, keeping cache: ${e.message}")
                _uiState.value = current.copy(isRefreshing = false, isLoadingMore = false)
            } else {
                Log.e(TAG, "fetchAndUpdate failed: ${e.message}", e)
                _uiState.value = MessagesUiState.Error(
                    loadErrorMessage(context, e, R.string.messages_error_failed_to_load)
                )
            }
        }
    }

    private suspend fun syncReadState() {
        val localSeen = prefs.getSeenTimelineIds()
        val result = backendRegistrationManager.syncReadState(localSeen)
        if (result.ok && result.ids.isNotEmpty()) {
            // A stale server row must never silently mark an important message read.
            val importantIds = allEvents.filter { it.isImportant }.mapTo(mutableSetOf()) { it.timelineId }
            val safeIds = result.ids.filter { it !in importantIds }
            if (safeIds.isEmpty()) return
            prefs.markTimelineIdsSeen(safeIds)
            val current = _uiState.value as? MessagesUiState.Success
            if (current != null) {
                _uiState.value = current.copy(
                    seenIds = prefs.getSeenTimelineIds(),
                    readAllThrough = prefs.readAllTimelineId,
                )
            }
            updateUnreadCount()
        }
    }
}

