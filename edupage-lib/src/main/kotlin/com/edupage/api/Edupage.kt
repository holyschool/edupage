package com.edupage.api

import com.edupage.api.model.Classroom
import com.edupage.api.model.EduClass
import com.edupage.api.model.EduCloudFile
import com.edupage.api.model.EduEvent
import com.edupage.api.model.Meals
import com.edupage.api.model.NewsArticle
import com.edupage.api.model.NewsItem
import com.edupage.api.model.PhotoAlbum
import com.edupage.api.model.RingingTime
import com.edupage.api.model.Subject
import com.edupage.api.model.TimelineEvent
import com.edupage.api.model.TimetableChange
import com.edupage.api.model.grades.EduGrade
import com.edupage.api.model.grades.Term
import com.edupage.api.model.grades.computeStats
import com.edupage.api.model.people.EduAccount
import com.edupage.api.model.people.EduStudent
import com.edupage.api.model.people.EduStudentSkeleton
import com.edupage.api.model.people.EduTeacher
import com.edupage.api.model.timetable.Timetable
import com.edupage.api.modules.Login
import com.edupage.api.modules.TwoFactorLogin
import com.edupage.api.modules.Timetables
import com.edupage.api.modules.People
import com.edupage.api.modules.Classes
import com.edupage.api.modules.Classrooms
import com.edupage.api.modules.Subjects
import com.edupage.api.modules.Grades
import com.edupage.api.modules.Chats
import com.edupage.api.modules.Messages
import com.edupage.api.modules.Timeline
import com.edupage.api.modules.Substitution
import com.edupage.api.modules.Lunches
import com.edupage.api.modules.Ringing
import com.edupage.api.modules.News
import com.edupage.api.modules.Photos
import com.edupage.api.modules.Cloud
import com.edupage.api.modules.Parent
import com.edupage.api.modules.CustomRequest
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class Edupage(timeoutSeconds: Long = 15L) {

    val session = EdupageSession(timeoutSeconds)

    val isLoggedIn: Boolean get() = session.isLoggedIn

    val subdomain: String? get() = session.subdomain

    val username: String? get() = session.username

    suspend fun login(username: String, password: String, subdomain: String): TwoFactorLogin? =
        Login(session).login(username, password, subdomain)

    suspend fun loginAuto(username: String, password: String): TwoFactorLogin? =
        Login(session).loginAuto(username, password)

    companion object {
        suspend fun fromSessionId(sessionId: String, subdomain: String, username: String): Edupage {
            val instance = Edupage()
            Login(instance.session).reloadData(subdomain, sessionId, username)
            return instance
        }
    }

    fun getUserId(): String? = session.getUserId()

    fun getSchoolYear(): Int? = session.getSchoolYear()

    suspend fun getMyTimetable(date: LocalDate): Timetable? =
        Timetables(session).getMyTimetable(date)

    suspend fun getTimetable(target: Any, date: LocalDate): Timetable? =
        Timetables(session).getTimetable(target, date)

    suspend fun getStudents(): List<EduStudent>? =
        People(session).getStudents()

    suspend fun getAllStudents(): List<EduStudentSkeleton>? =
        People(session).getAllStudents()

    suspend fun getTeachers(): List<EduTeacher>? =
        People(session).getTeachers()

    suspend fun getClasses(): List<EduClass>? =
        Classes(session).getClasses()

    suspend fun getClassrooms(): List<Classroom>? =
        Classrooms(session).getClassrooms()

    suspend fun getSubjects(): List<Subject>? =
        Subjects(session).getSubjects()

    suspend fun getGrades(): List<EduGrade> =
        Grades(session).getGrades()

    suspend fun getGradesForTerm(year: Int, term: Term): List<EduGrade> =
        Grades(session).getGrades(term, year)

    suspend fun computeGradeStats(grades: List<EduGrade>): com.edupage.api.model.grades.GradeStats =
        grades.computeStats()

    suspend fun sendMessage(recipients: List<EduAccount>, body: String, important: Boolean = false, files: List<EduCloudFile> = emptyList(), includeParents: Boolean = false): Int =
        Messages(session).sendMessage(recipients, body, important, files, includeParents)

    suspend fun sendMessage(recipient: EduAccount, body: String, important: Boolean = false, files: List<EduCloudFile> = emptyList(), includeParents: Boolean = false): Int =
        sendMessage(listOf(recipient), body, important, files, includeParents)

    /** Send a message to raw EduPage recipient tokens (groups/batches, e.g. `*`, `Trieda-22`). */
    suspend fun sendMessageToRecipientIds(recipientIds: List<String>, body: String, important: Boolean = false, files: List<EduCloudFile> = emptyList()): Int =
        Messages(session).sendMessageToRecipientIds(recipientIds, body, important, files)

    suspend fun createPoll(
        recipients: List<EduAccount>,
        question: String,
        answers: List<String>,
        anonymous: Boolean = false,
        singleChoice: Boolean = false,
        files: List<EduCloudFile> = emptyList(),
        includeParents: Boolean = false,
    ): Int = Messages(session).createPoll(
        recipients, question, answers, anonymous, singleChoice, files, includeParents,
    )

    suspend fun sendReply(
        recipientUserString: String?,
        body: String,
        replyToTimelineId: Int,
        files: List<EduCloudFile> = emptyList(),
    ): Int = Messages(session).sendReply(recipientUserString, body, replyToTimelineId, files)

    suspend fun deleteMessage(timelineId: Int): Boolean =
        Messages(session).deleteItem(timelineId)

    suspend fun markMessageSeen(timelineId: Int): Boolean =
        Messages(session).markAsSeen(timelineId)

    suspend fun likeMessage(timelineId: Int, liked: Boolean = true): Boolean =
        Messages(session).markAsLiked(timelineId, liked)

    suspend fun toggleMessageDone(timelineId: Int, done: Boolean): Boolean =
        Messages(session).markAsDone(timelineId, done)

    suspend fun toggleMessageStarred(timelineId: Int, starred: Boolean): Boolean =
        Messages(session).markAsStarred(timelineId, starred)

    suspend fun voteOnPoll(timelineId: Int, answerIds: List<String>): Boolean =
        Messages(session).voteOnPoll(timelineId, answerIds)

    suspend fun getNotifications(): List<TimelineEvent> =
        Timeline(session).getNotifications()

    suspend fun getNotificationHistory(dateFrom: LocalDate): List<TimelineEvent> =
        Timeline(session).getNotificationsHistory(dateFrom)

    suspend fun getTimelineHistory(dateFrom: LocalDate): List<TimelineEvent> =
        Timeline(session).getTimelineHistory(dateFrom)

    /**
     * School events ("akcie") — field trips, excursions, cultural events, holidays and
     * parents' evenings — that fall between [dateFrom] and [dateTo] (inclusive).
     */
    suspend fun getEvents(dateFrom: LocalDate, dateTo: LocalDate): List<EduEvent> =
        com.edupage.api.modules.Events(session).getEvents(dateFrom, dateTo)

    /** Events from today over the next [days] days. */
    suspend fun getUpcomingEvents(days: Int = 60): List<EduEvent> =
        getEvents(LocalDate.now().minusDays(1), LocalDate.now().plusDays(days.toLong()))

    /** Direct-message and group-chat conversations. */
    suspend fun getChats(): List<com.edupage.api.model.chats.Chat> =
        Chats(session).getChats()

    /** One conversation with its participants and messages. */
    suspend fun getChat(chatId: Int): com.edupage.api.model.chats.ChatWindow =
        Chats(session).getChat(chatId)

    /**
     * Loads messages older than [before] for [chatId]. EduPage serves chat history in
     * windows; call this with the earliest timestamp currently loaded to prepend one page.
     */
    suspend fun getOlderChatMessages(
        chatId: Int,
        before: java.time.LocalDateTime,
    ): List<com.edupage.api.model.chats.ChatMessage> =
        Chats(session).getOlderMessages(chatId, before)

    suspend fun sendChatMessage(
        chatId: Int,
        text: String,
        attachments: List<com.edupage.api.model.chats.ChatAttachment> = emptyList(),
    ): com.edupage.api.model.chats.ChatSendResult =
        Chats(session).sendMessage(chatId, text, attachments)

    /** Uploads one file so it can be attached to a chat message. */
    suspend fun uploadChatAttachment(
        bytes: ByteArray,
        fileName: String,
        mimeType: String? = null,
    ): com.edupage.api.model.chats.ChatAttachment =
        Chats(session).uploadAttachment(bytes, fileName, mimeType)

    /** Downloads one chat attachment through the logged-in session. */
    suspend fun downloadChatAttachment(src: String): ByteArray? =
        Chats(session).downloadAttachment(src)

    /** Finds or creates a direct/group conversation for the given participant tokens. */
    suspend fun createChat(
        participantIds: List<String>,
        name: String? = null,
    ): com.edupage.api.model.chats.Chat =
        Chats(session).createChat(participantIds, name)

    /** Profile picture URL of a group chat, if it has one. */
    suspend fun getChatGroupPicture(chatId: Int): String? =
        Chats(session).getGroupPicture(chatId)

    /** Group picture bytes, downloaded through the logged-in session. */
    suspend fun downloadChatGroupPicture(chat: com.edupage.api.model.chats.Chat): ByteArray? =
        Chats(session).downloadGroupPicture(chat)

    suspend fun getAssignments(dateFrom: LocalDate): List<com.edupage.api.model.grades.Assignment> =
        Timeline(session).getAssignments(dateFrom)

    suspend fun getAssignmentData(superId: String): com.google.gson.JsonObject? =
        com.edupage.api.modules.Assignments(session).getAssignmentData(superId)

    suspend fun getAssignmentAttachments(superId: String): List<com.edupage.api.model.MessageAttachment> =
        com.edupage.api.modules.Assignments(session).getAssignmentAttachments(superId)

    suspend fun getCurriculum(dateFrom: LocalDate): List<com.edupage.api.model.CurriculumTopic> =
        Timeline(session).getCurriculum(dateFrom)

    /** Real per-lesson curriculum plan (taught/upcoming topics) from EduPage's daily plan. */
    suspend fun getCurriculumPlan(
        dateFrom: LocalDate,
        dateTo: LocalDate,
    ): List<com.edupage.api.model.CurriculumTopic> =
        com.edupage.api.modules.Timetables(session).getCurriculumPlan(dateFrom, dateTo)

    suspend fun getPlans(): List<com.edupage.api.model.SchoolPlan> =
        com.edupage.api.modules.Plans(session).getPlans()

    /** The full topic tree (taught and untaught) of one subject plan. */
    suspend fun getPlan(
        planId: Int,
        includeMaterials: Boolean = false,
    ): com.edupage.api.model.CurriculumPlan? =
        com.edupage.api.modules.Plans(session).getPlan(planId, includeMaterials)

    /** Tests, presentations and other materials linked to a plan's topics. */
    suspend fun getPlanMaterials(
        planId: Int,
    ): List<com.edupage.api.model.PlanMaterial>? =
        com.edupage.api.modules.Plans(session).getPlanMaterials(planId)

    /** Raw `materialData` for a presentation/test, including its card widgets. */
    suspend fun getMaterial(
        testId: String,
    ): com.google.gson.JsonObject? =
        com.edupage.api.modules.Plans(session).getMaterial(testId)

    /** Files embedded in a presentation/test material (usually a `.pptx`). */
    suspend fun getMaterialFiles(
        testId: String,
    ): List<com.edupage.api.model.PlanMaterialFile>? =
        com.edupage.api.modules.Plans(session).getMaterialFiles(testId)

    /** Download a material file returned by [getMaterialFiles] into [destination]. */
    suspend fun downloadMaterialFile(
        src: String,
        destination: java.io.File,
    ): java.io.File =
        com.edupage.api.modules.Plans(session).downloadMaterialFile(src, destination)

    suspend fun getAbsences(dateFrom: java.time.LocalDate): List<com.edupage.api.model.Absence> =
        com.edupage.api.modules.Attendance(session).getAbsences(dateFrom)

    suspend fun getAbsenceNotes(dateFrom: java.time.LocalDate): List<com.edupage.api.model.AbsenceNote> =
        com.edupage.api.modules.Attendance(session).getAbsenceNotes(dateFrom)

    fun extractAbsences(events: List<TimelineEvent>): List<com.edupage.api.model.Absence> =
        com.edupage.api.modules.Attendance(session).fromTimeline(events)

    fun searchHistory(events: List<TimelineEvent>, query: String): List<TimelineEvent> =
        com.edupage.api.modules.Timeline(session).searchHistory(events, query)

    suspend fun getMeals(date: LocalDate): Meals? =
        Lunches(session).getMeals(date)

    suspend fun orderMeal(date: LocalDate, mealTypeIndex: String, choice: String, boarderId: String): Boolean =
        Lunches(session).orderMeal(date, mealTypeIndex, choice, boarderId)

    suspend fun cancelMeal(date: LocalDate, mealTypeIndex: String, boarderId: String): Boolean =
        Lunches(session).cancelMeal(date, mealTypeIndex, boarderId)

    suspend fun rateMeal(
        date: LocalDate,
        mealTypeIndex: String,
        boarderId: String,
        quality: Int,
        quantity: Int,
    ): Boolean =
        Lunches(session).rateMeal(date, mealTypeIndex, boarderId, quality, quantity)

    suspend fun getMissingTeachers(date: LocalDate): List<EduTeacher> =
        Substitution(session).getMissingTeachers(date)

    suspend fun getTimetableChanges(date: LocalDate): List<TimetableChange> =
        Substitution(session).getTimetableChanges(date)

    suspend fun getNextRingingTime(dateTime: LocalDateTime): RingingTime? =
        Ringing(session).getNextRingingTime(dateTime)

    /** Public school news feed (`/rss/news`). */
    suspend fun getNews(limit: Int? = null): List<NewsItem> =
        News(session).getNews(limit)

    /** Full body of one news item, read from the authenticated news page. */
    suspend fun getNewsArticle(newsId: Int): NewsArticle? =
        News(session).getNewsArticle(newsId)

    /** Albums visible to the logged-in account in `/photos/`. */
    suspend fun getPhotoAlbums(): List<PhotoAlbum> =
        Photos(session).getAlbums()

    /** [album] with its photos filled in. */
    suspend fun getAlbumPhotos(album: PhotoAlbum): PhotoAlbum =
        Photos(session).getAlbumPhotos(album)

    /** Raw bytes of a gallery photo; uses the session cookies. */
    suspend fun downloadPhoto(url: String): ByteArray? =
        Photos(session).downloadPhoto(url)

    suspend fun cloudUpload(file: File): EduCloudFile =
        Cloud(session).uploadFile(file)

    suspend fun cloudList(): List<EduCloudFile> =
        Cloud(session).listCloudFiles()

    suspend fun cloudDelete(fileId: String): Boolean =
        Cloud(session).deleteCloudFile(fileId)

    suspend fun cloudDownload(uploadPath: String, destination: File): File =
        Cloud(session).downloadFile(uploadPath, destination)

    fun cloudFileLink(uploadPath: String): String =
        if (uploadPath.startsWith("http")) uploadPath
        else "https://${session.subdomain}.edupage.org$uploadPath"

    val children: List<EduAccount>?
        get() = session.children

    val isParent: Boolean
        get() = session.isParentAccount

    val currentChildId: Int?
        get() = session.activeChildId

    fun getCurrentChild(): EduAccount? {
        val childId = session.activeChildId ?: return null
        return session.children?.find { it.personId == childId }
    }

    suspend fun switchToChild(child: EduAccount) =
        Parent(session).switchToChild(child)

    suspend fun switchToChild(personId: Int) =
        Parent(session).switchToChild(personId)

    suspend fun switchToParent() =
        Parent(session).switchToParent()

    suspend fun customRequest(
        url: String,
        method: String,
        data: String = "",
        headers: Map<String, String> = emptyMap()
    ): String = CustomRequest(session).customRequest(url, method, data, headers)
}

