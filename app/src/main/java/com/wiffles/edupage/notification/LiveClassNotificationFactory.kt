package com.wiffles.edupage.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.wiffles.edupage.MainActivity
import com.wiffles.edupage.R
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.LiveClassField
import com.wiffles.edupage.data.SubjectStyleStore
import com.wiffles.edupage.ui.subjects.SubjectIconCatalog
import com.wiffles.edupage.ui.subjects.defaultSubjectColorArgb
import com.wiffles.edupage.ui.subjects.onColorFor
import com.wiffles.edupage.ui.subjects.rasterizeSubjectIcon
import com.wiffles.edupage.ui.subjects.subjectLetterAvatarBitmap
import com.wiffles.edupage.ui.widgets.WidgetLesson
import java.time.Duration
import java.time.LocalTime

/**
 * Builds the live-class notification from the user's field order and visibility settings.
 *
 * Shared by [ClassLiveService] (the ongoing notification) and the settings test button, so the
 * preview matches the real card exactly.
 */
internal class LiveClassNotificationFactory(private val context: Context) {

    companion object {
        const val CHANNEL_LIVE_CLASS = "live_class"
        private const val TAG = "LiveClassNotification"
    }

    private val prefs = AppPreferences(context)
    private val subjectStyles = SubjectStyleStore(context)

    fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_LIVE_CLASS,
            context.getString(R.string.notif_channel_live_class_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_live_class_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildLoading(): Notification =
        NotificationCompat.Builder(context, CHANNEL_LIVE_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_live_loading))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent())
            .build()

    fun buildClass(
        current: WidgetLesson,
        lessons: List<WidgetLesson>,
        preview: Boolean = false,
    ): Notification {
        val now = LocalTime.now()
        val totalMin = Duration.between(current.start, current.end).toMinutes().coerceAtLeast(1)
        val leftMin = Duration.between(now, current.end).toMinutes().coerceAtLeast(0)
        val elapsed = (totalMin - leftMin).coerceIn(0, totalMin).toInt()
        val showProgress = prefs.liveClassShowProgress
        val next = lessons.firstOrNull { l ->
            l.start != null && current.end != null &&
                l.start.isAfter(current.end.minusSeconds(1)) && l != current
        } ?: lessons.firstOrNull { l -> l.start != null && now.isBefore(l.start) }
        val nextText = next?.let {
            val description = describeLesson(it)
            if (description.isBlank()) null
            else context.getString(R.string.notif_live_next, description)
        }
        val title = describeLesson(current).ifBlank { context.getString(R.string.notif_live_ongoing) }
        val text = orderedFields().mapNotNull { field ->
            when (field) {
                LiveClassField.PROGRESS ->
                    context.getString(R.string.notif_live_ends_in, formatMinutes(leftMin))
                LiveClassField.NEXT -> nextText
                else -> null
            }
        }.joinToString(" · ").ifBlank { title }

        val builder = NotificationCompat.Builder(context, CHANNEL_LIVE_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent())
            .apply {
                if (preview) {
                    setOngoing(false)
                    setAutoCancel(true)
                    setTimeoutAfter(60_000L)
                } else {
                    setOngoing(true)
                    setOnlyAlertOnce(true)
                }
                if (showProgress) setProgress(totalMin.toInt(), elapsed, false)
            }
        applySubjectIcon(builder, current.subject)
        return builder.build()
    }

    fun buildBreak(
        next: WidgetLesson,
        breakStart: LocalTime?,
        now: LocalTime,
    ): Notification {
        val start = next.start!!
        val totalMin = if (breakStart != null) {
            Duration.between(breakStart, start).toMinutes().coerceAtLeast(1)
        } else {
            Duration.between(now, start).toMinutes().coerceAtLeast(1)
        }
        val leftMin = Duration.between(now, start).toMinutes().coerceAtLeast(0)
        val elapsed = (totalMin - leftMin).coerceIn(0, totalMin).toInt()
        val showProgress = prefs.liveClassShowProgress
        val title = context.getString(R.string.notif_live_break_title)
        val text = orderedFields().mapNotNull { field ->
            when (field) {
                LiveClassField.PROGRESS ->
                    context.getString(R.string.notif_live_break_left, formatMinutes(leftMin))
                LiveClassField.NEXT ->
                    context.getString(R.string.notif_live_next, describeLesson(next))
                else -> null
            }
        }.joinToString(" · ")

        val builder = NotificationCompat.Builder(context, CHANNEL_LIVE_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent())
            .apply { if (showProgress) setProgress(totalMin.toInt(), elapsed, false) }
        applySubjectIcon(builder, next.subject)
        return builder.build()
    }

    /** Sample card used by the settings test button. */
    fun buildPreview(): Notification {
        val now = LocalTime.now()
        val current = WidgetLesson(
            period = 3,
            start = now.minusMinutes(15),
            end = now.plusMinutes(30),
            subject = context.getString(R.string.notif_live_test_subject),
            subjectShortName = context.getString(R.string.notif_live_test_subject_short),
            room = context.getString(R.string.notif_live_test_room),
            teacher = context.getString(R.string.notif_live_test_teacher),
            cancelled = false,
        )
        val next = WidgetLesson(
            period = 4,
            start = now.plusMinutes(45),
            end = now.plusMinutes(90),
            subject = context.getString(R.string.notif_live_test_next_subject),
            room = null,
            teacher = null,
            cancelled = false,
        )
        return buildClass(current, listOf(current, next), preview = true)
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeepLinkHelper.EXTRA_DEEP_LINK_TARGET, DeepLinkHelper.TARGET_TIMETABLE)
        }
        return PendingIntent.getActivity(
            context, 3001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun describeLesson(lesson: WidgetLesson): String {
        val subject = lesson.displaySubject(prefs.liveClassShortSubject)
        val parts = orderedFields().mapNotNull { field ->
            when (field) {
                LiveClassField.SUBJECT -> subject
                LiveClassField.ROOM -> lesson.room
                LiveClassField.TEACHER -> lesson.teacher
                else -> null
            }
        }
        return parts.joinToString(" · ")
    }

    /** Fields the user kept enabled, in their configured order. */
    private fun orderedFields(): List<LiveClassField> =
        prefs.liveClassFieldOrder.filter { field ->
            when (field) {
                LiveClassField.SUBJECT -> prefs.liveClassShowSubject
                LiveClassField.ROOM -> prefs.liveClassShowRoom
                LiveClassField.TEACHER -> prefs.liveClassShowTeacher
                LiveClassField.PROGRESS -> prefs.liveClassShowProgress
                LiveClassField.NEXT -> prefs.liveClassShowNext
            }
        }

    private fun applySubjectIcon(builder: NotificationCompat.Builder, subject: String) {
        if (!prefs.subjectIconsEnabled) return
        val style = subjectStyles.get(subject) ?: return
        val background = style.colorArgb ?: defaultSubjectColorArgb(subject)
        val foreground = onColorFor(background)
        runCatching {
            val icon = SubjectIconCatalog.vectorFor(style.iconKey)
            val bitmap = if (icon != null) {
                rasterizeSubjectIcon(icon, 128, background, foreground)
            } else {
                subjectLetterAvatarBitmap(subject, 128, background, foreground)
            }
            builder.setLargeIcon(bitmap)
            style.colorArgb?.let { builder.setColor(it) }
        }.onFailure { Log.w(TAG, "could not build subject icon: ${it.message}") }
    }

    private fun formatMinutes(minutes: Long): String = when {
        minutes < 1 -> "<1 min"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}