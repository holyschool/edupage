package com.wiffles.edupage.ui.messages

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.ui.graphics.vector.ImageVector
import com.wiffles.edupage.R

/**
 * One place that turns an EduPage timeline/chat type into the icon and label the app
 * shows for it. The Messages inbox and the Overview recent-message card both use this
 * table, so a direct-message digest can never be labelled "Notification" on one screen
 * and "Direct message" on the other.
 */
internal data class MessageTypeInfo(val icon: ImageVector, val labelRes: Int)

internal fun messageTypeInfoFor(type: String?): MessageTypeInfo = when (type?.lowercase()) {
    "sprava"                                    -> MessageTypeInfo(Icons.Default.Email,                  R.string.messages_type_message)
    "hw", "homework", "h_homework"              -> MessageTypeInfo(Icons.AutoMirrored.Filled.Assignment, R.string.messages_type_homework)
    "test", "bexam", "oexam", "sexam",
    "rexam", "pexam", "testing",
    "testpridelenie"                            -> MessageTypeInfo(Icons.Default.Quiz,                   R.string.messages_type_test)
    "oznam", "news"                             -> MessageTypeInfo(Icons.Default.Campaign,               R.string.messages_type_announcement)
    "znamka", "znamkydoc", "h_znamky",
    "settings"                                  -> MessageTypeInfo(Icons.Default.Star,                   R.string.messages_type_grade)
    "absent", "student_absent",
    "ospravedlnenka"                            -> MessageTypeInfo(Icons.Default.EventBusy,              R.string.messages_type_absence)
    "event", "schoolevent", "culture",
    "excursion", "trip", "parentsevening",
    "meeting", "bmeeting",
    "signin", "confirmation"                    -> MessageTypeInfo(Icons.Default.Event,                  R.string.messages_type_event)
    "payments", "h_financie"                    -> MessageTypeInfo(Icons.Default.AccountBalanceWallet,   R.string.messages_type_payment)
    "h_album"                                   -> MessageTypeInfo(Icons.Default.Photo,                  R.string.messages_type_album)
    "vcelicka"                                  -> MessageTypeInfo(Icons.Default.HowToReg,               R.string.messages_type_behaviour)
    // Chat activity is mirrored into the timeline with `typ=chat`. It is a direct
    // message, not a generic notification.
    "chat"                                      -> MessageTypeInfo(Icons.Rounded.Forum,                  R.string.dms_direct)
    else                                        -> MessageTypeInfo(Icons.Default.Notifications,          R.string.messages_type_notification)
}

/** One entry in the Messages filter strip and the source of expressive icon shapes. */
internal data class MessageFilterCategory(val labelRes: Int, val icon: ImageVector)

internal val messageFilterCategories: List<MessageFilterCategory> = listOf(
    MessageFilterCategory(R.string.messages_type_message,      Icons.Default.Email),
    MessageFilterCategory(R.string.messages_type_homework,     Icons.AutoMirrored.Filled.Assignment),
    MessageFilterCategory(R.string.messages_type_test,         Icons.Default.Quiz),
    MessageFilterCategory(R.string.messages_type_announcement, Icons.Default.Campaign),
    MessageFilterCategory(R.string.messages_type_grade,        Icons.Default.Star),
    MessageFilterCategory(R.string.messages_type_absence,      Icons.Default.EventBusy),
    MessageFilterCategory(R.string.messages_type_event,        Icons.Default.Event),
    MessageFilterCategory(R.string.messages_type_payment,      Icons.Default.AccountBalanceWallet),
    MessageFilterCategory(R.string.messages_type_behaviour,    Icons.Default.HowToReg),
    MessageFilterCategory(R.string.messages_type_album,        Icons.Default.Photo),
    MessageFilterCategory(R.string.messages_type_notification, Icons.Default.Notifications),
    // Appended last so the existing expressive shapes keep their current indices.
    MessageFilterCategory(R.string.dms_direct,                 Icons.Rounded.Forum),
)

internal val MESSAGE_CATEGORY_ORDER: List<Int> = listOf(
    R.string.messages_type_grade,
    R.string.messages_type_test,
    R.string.messages_type_homework,
    R.string.messages_type_message,
    R.string.dms_direct,
    R.string.messages_type_absence,
    R.string.messages_type_payment,
    R.string.messages_type_announcement,
    R.string.messages_type_event,
    R.string.messages_type_behaviour,
    R.string.messages_type_album,
    R.string.messages_type_notification,
)

internal fun messageCategoryInfo(labelRes: Int): MessageFilterCategory =
    messageFilterCategories.find { it.labelRes == labelRes }
        ?: MessageFilterCategory(R.string.messages_type_notification, Icons.Default.Notifications)

internal fun messageCategoryShapeIndex(labelRes: Int): Int =
    messageFilterCategories.indexOfFirst { it.labelRes == labelRes }.let { if (it < 0) 0 else it }