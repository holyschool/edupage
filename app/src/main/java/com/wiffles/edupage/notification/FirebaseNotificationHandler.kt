package com.wiffles.edupage.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.wiffles.edupage.R
import com.wiffles.edupage.util.cleanEdupageMentions

object FirebaseNotificationHandler {

    const val EXTRA_TIMELINE_ID = "timeline_id"
    private const val REAUTH_NOTIFICATION_ID = 0x52454155 // "REAU"

    fun showNotification(context: Context, data: Map<String, String>, title: String?, body: String?) {
        val rawType = data["type"]
        val type = NotificationType.normalize(rawType)
        val channel = data["channel"]?.takeIf { it.isNotBlank() }
            ?: NotificationType.channelFor(type)

        // Important messages must be opened and read manually in the app: never preview
        // their content and never auto-mark them as read from the notification.
        val isImportant = data["important"] == "1" || data["important"] == "true" ||
            data["receipt"] == "1" || data["isImportant"] == "1"

        val resolvedTitle = (
            if (isImportant) {
                data["sender"]?.takeIf { it.isNotBlank() }
                    ?.let { context.getString(R.string.notif_important_title_sender, it) }
                    ?: context.getString(R.string.notif_important_title)
            } else {
                title?.takeIf { it.isNotBlank() }
                    ?: data["title"]?.takeIf { it.isNotBlank() }
                    ?: defaultTitle(context, type, data)
            }
            ).cleanEdupageMentions().ifBlank { defaultTitle(context, type, data).cleanEdupageMentions() }
        val resolvedBody = (
            if (isImportant) {
                context.getString(R.string.notif_important_body)
            } else {
                body?.takeIf { it.isNotBlank() }
                    ?: data["body"]?.takeIf { it.isNotBlank() }
                    ?: defaultBody(context, type, data)
            }
            ).cleanEdupageMentions().ifBlank { defaultBody(context, type, data).cleanEdupageMentions() }
        // Keep the real id so a tap can deep-link to the message. The safeguard is
        // that important notifications never get a mark-as-read action or delete
        // intent: a tap only opens the consent sheet in the app.
        val timelineId = data["timelineId"]?.toIntOrNull() ?: -1

        val tapIntent = when (type) {
            "grade" -> DeepLinkHelper.createGradesIntent(context, resolvedTitle, resolvedBody, timelineId)
            "substitution" -> DeepLinkHelper.createTimetableIntent(context, resolvedTitle, resolvedBody, timelineId)
            else -> DeepLinkHelper.createMessagesIntent(context, resolvedTitle, resolvedBody, timelineId)
        }

        // The backend sends one push per event with a namespaced notifKey
        // ("message:123", "grade:45", "chat:9"), so every event gets its own
        // notification slot and different types can never collide. Older
        // payloads fall back to timelineId, then to a time-based id.
        val notifKey = data["notifKey"]?.takeIf { it.isNotBlank() }
        val explicitNotifId = data["notifId"]?.toLongOrNull()?.takeIf { it > 0L }
        val notificationId = when {
            notifKey != null -> notifKey.hashCode()
            explicitNotifId != null ->
                (explicitNotifId % Int.MAX_VALUE).toInt().let { if (it == 0) 1 else it }
            timelineId > 0 -> timelineId
            else -> (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        }
        val markPending = createMarkReadPendingIntent(context, timelineId, notificationId, channel)

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(NotificationType.iconFor(type))
            .setContentTitle(resolvedTitle)
            .setContentText(resolvedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedBody))
            .setAutoCancel(true)
            .setContentIntent(tapIntent)
            .setPriority(if (isImportant) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setGroup(channel)

        // Important messages: no "mark as read" action so opening them is a deliberate act.
        if (!isImportant && timelineId > 0) {
            builder
                .addAction(
                    NotificationType.iconFor(type),
                    context.getString(R.string.notif_mark_read),
                    markPending,
                )
                .setDeleteIntent(markPending)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, builder.build())
    }

    /**
     * Shown only when a silent re-auth push could not be satisfied automatically
     * (offline, 2FA, captcha). The push itself is data-only and never displayed.
     */
    fun showReauthNotification(context: Context) {
        val channel = NotificationType.channelFor("message")
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(NotificationType.iconFor("message"))
            .setContentTitle(context.getString(R.string.notif_reauth_title))
            .setContentText(context.getString(R.string.notif_reauth_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notif_reauth_text)),
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(DeepLinkHelper.createOverviewIntent(context))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(REAUTH_NOTIFICATION_ID, builder.build())
    }

    fun createMarkReadPendingIntent(
        context: Context,
        timelineId: Int,
        notificationId: Int,
        channel: String,
    ): PendingIntent {
        val markIntent = Intent(context, MarkAsReadReceiver::class.java).apply {
            action = MarkAsReadReceiver.ACTION_MARK_AS_READ
            putExtra(EXTRA_TIMELINE_ID, timelineId)
            putExtra(MarkAsReadReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(MarkAsReadReceiver.EXTRA_NOTIFICATION_CHANNEL, channel)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId,
            markIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun getNotificationIcon(type: String?): Int = NotificationType.iconFor(type)

    private fun defaultTitle(context: Context, type: String, data: Map<String, String>): String {
        val sender = data["sender"]?.takeIf { it.isNotBlank() }
        return when (type) {
            "grade" -> context.getString(R.string.notif_grade_title)
            "substitution" -> context.getString(R.string.notif_substitution_title)
            "homework" -> if (sender != null) {
                context.getString(R.string.notif_homework_title_sender, sender)
            } else context.getString(R.string.notif_homework_title)
            "test" -> if (sender != null) {
                context.getString(R.string.notif_test_title_sender, sender)
            } else context.getString(R.string.notif_test_title)
            "absence" -> if (sender != null) {
                context.getString(R.string.notif_absence_title_sender, sender)
            } else context.getString(R.string.notif_absence_title)
            "announcement" -> if (sender != null) {
                context.getString(R.string.notif_announcement_title_sender, sender)
            } else context.getString(R.string.notif_announcement_title)
            "event" -> if (sender != null) {
                context.getString(R.string.notif_event_title_sender, sender)
            } else context.getString(R.string.notif_event_title)
            "message" -> if (sender != null) {
                context.getString(R.string.notif_message_title, sender)
            } else {
                context.getString(R.string.notif_message_title_multiple)
            }
            "payment" -> if (sender != null) {
                context.getString(R.string.notif_payment_title, sender)
            } else context.getString(R.string.notif_payment_title, "")
            "signin" -> if (sender != null) {
                context.getString(R.string.notif_signin_title, sender)
            } else context.getString(R.string.notif_signin_title, "")
            "album" -> if (sender != null) {
                context.getString(R.string.notif_album_title, sender)
            } else context.getString(R.string.notif_album_title, "")
            "behaviour" -> if (sender != null) {
                context.getString(R.string.notif_behaviour_title, sender)
            } else context.getString(R.string.notif_behaviour_title, "")
            "notification" -> if (sender != null) {
                context.getString(R.string.notif_notification_title, sender)
            } else context.getString(R.string.notif_notification_title, "")
            "chat" -> {
                val name = (data["chatName"] ?: sender)
                    ?.cleanEdupageMentions()
                    ?.takeIf { it.isNotBlank() }
                name ?: context.getString(R.string.dms_direct)
            }
            else -> context.getString(R.string.notif_message_title_multiple)
        }
    }

    private fun defaultBody(context: Context, type: String, data: Map<String, String>): String {
        val count = data["count"]?.toIntOrNull() ?: 0
        return when (type) {
            "grade" -> {
                val subject = data["subject"] ?: context.getString(R.string.grades_unknown_subject)
                val grade = data["grade"] ?: "?"
                context.getString(R.string.notif_grade_single, grade, subject)
            }
            "substitution" -> {
                if (count > 1) context.getString(R.string.notif_substitution_multiple, count)
                else context.getString(R.string.notif_substitution_new)
            }
            "chat" -> data["chatName"]?.cleanEdupageMentions()?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.notif_message_no_preview)
            else -> {
                if (count > 1) context.getString(R.string.notif_message_multiple, count)
                else context.getString(R.string.notif_message_no_preview)
            }
        }
    }
}

