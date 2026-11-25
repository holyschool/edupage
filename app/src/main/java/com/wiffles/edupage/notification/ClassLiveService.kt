package com.wiffles.edupage.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.wiffles.edupage.MainActivity
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.subjects.SubjectIconCatalog
import com.wiffles.edupage.ui.subjects.defaultSubjectColorArgb
import com.wiffles.edupage.ui.subjects.onColorFor
import com.wiffles.edupage.ui.subjects.rasterizeSubjectIcon
import com.wiffles.edupage.ui.subjects.subjectLetterAvatarBitmap
import com.wiffles.edupage.ui.widgets.readWidgetLessons
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object ClassLiveController {
    fun start(context: Context) {
        runCatching {
            context.startForegroundService(Intent(context, ClassLiveService::class.java))
        }.onFailure {
            Log.w("ClassLiveController", "could not start live service: ${it.message}")
        }
    }

    fun stop(context: Context) {
        runCatching {
            context.stopService(Intent(context, ClassLiveService::class.java))
        }
    }
}

class ClassLiveService : Service() {

    companion object {
        const val CHANNEL_LIVE_CLASS = "live_class"
        private const val NOTIF_ID = 2001
        private const val TAG = "ClassLiveService"
        private const val TICK_MS = 30_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val prefs by lazy { com.wiffles.edupage.data.AppPreferences(this) }
    private val subjectStyles by lazy {
        com.wiffles.edupage.data.SubjectStyleStore(this)
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildLoadingNotification())
        scope.launch {
            while (isActive) {
                if (!updateNotification()) {
                    stopSelf()
                    return@launch
                }
                delay(TICK_MS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_LIVE_CLASS,
            getString(R.string.notif_channel_live_class_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_channel_live_class_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeepLinkHelper.EXTRA_DEEP_LINK_TARGET, DeepLinkHelper.TARGET_TIMETABLE)
        }
        return PendingIntent.getActivity(
            this, 3001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildLoadingNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_LIVE_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notif_live_loading))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent())
            .build()
    }

    private fun updateNotification(): Boolean {
        val lessons = readWidgetLessons(this, LocalDate.now())
            .filter { !it.cancelled && it.start != null && it.end != null }
        if (lessons.isEmpty()) {
            Log.i(TAG, "no lessons today, stopping")
            stopSelf()
            return false
        }
        val now = LocalTime.now()
        val lastEnd = lessons.mapNotNull { it.end }.maxOrNull()
        if (lastEnd != null && !now.isBefore(lastEnd.plusMinutes(5))) {
            Log.i(TAG, "school day over, stopping")
            stopSelf()
            return false
        }

        val current = lessons.firstOrNull { l ->
            !now.isBefore(l.start) && now.isBefore(l.end)
        }
        val notif = if (current != null) {
            buildClassNotification(current, lessons)
        } else {
            val next = lessons.firstOrNull { l -> now.isBefore(l.start) }
            if (next != null) {
                val prevEnd = lessons.filter { it.end != null && !it.end.isAfter(now) }
                    .maxOfOrNull { it.end!! }
                buildBreakNotification(next, prevEnd, now)
            } else {
                Log.i(TAG, "no current or upcoming lesson, stopping")
                stopSelf()
                return false
            }
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIF_ID, notif)
        return true
    }

    private fun buildClassNotification(
        current: com.wiffles.edupage.ui.widgets.WidgetLesson,
        lessons: List<com.wiffles.edupage.ui.widgets.WidgetLesson>,
    ): Notification {
        val now = LocalTime.now()
        val totalMin = Duration.between(current.start, current.end).toMinutes().coerceAtLeast(1)
        val leftMin = Duration.between(now, current.end).toMinutes().coerceAtLeast(0)
        val elapsed = (totalMin - leftMin).coerceIn(0, totalMin).toInt()
        val showProgress = prefs.liveClassShowProgress
        val next = lessons.firstOrNull { l -> l.start != null && current.end != null && l.start.isAfter(current.end.minusSeconds(1)) && l != current }
            ?: lessons.firstOrNull { l -> l.start != null && now.isBefore(l.start) }
        val nextText = next?.let {
            val description = describeLesson(it)
            if (description.isBlank()) null
            else getString(R.string.notif_live_next, description)
        }
        val title = describeLesson(current).ifBlank { getString(R.string.notif_live_ongoing) }
        val text = orderedFields().mapNotNull { field ->
            when (field) {
                com.wiffles.edupage.data.LiveClassField.PROGRESS ->
                    getString(R.string.notif_live_ends_in, formatMinutes(leftMin))
                com.wiffles.edupage.data.LiveClassField.NEXT -> nextText
                else -> null
            }
        }.joinToString(" · ").ifBlank { title }

        val builder = NotificationCompat.Builder(this, CHANNEL_LIVE_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent())
            .apply { if (showProgress) setProgress(totalMin.toInt(), elapsed, false) }
        applySubjectIcon(builder, current.subject)
        return builder.build()
    }

    private fun describeLesson(lesson: com.wiffles.edupage.ui.widgets.WidgetLesson): String {
        val subject = lesson.displaySubject(prefs.liveClassShortSubject)
        val parts = orderedFields().mapNotNull { field ->
            when (field) {
                com.wiffles.edupage.data.LiveClassField.SUBJECT -> subject
                com.wiffles.edupage.data.LiveClassField.ROOM -> lesson.room
                com.wiffles.edupage.data.LiveClassField.TEACHER -> lesson.teacher
                else -> null
            }
        }
        return parts.joinToString(" · ")
    }

    /** Fields the user kept enabled, in their configured order. */
    private fun orderedFields(): List<com.wiffles.edupage.data.LiveClassField> =
        prefs.liveClassFieldOrder.filter { field ->
            when (field) {
                com.wiffles.edupage.data.LiveClassField.SUBJECT -> prefs.liveClassShowSubject
                com.wiffles.edupage.data.LiveClassField.ROOM -> prefs.liveClassShowRoom
                com.wiffles.edupage.data.LiveClassField.TEACHER -> prefs.liveClassShowTeacher
                com.wiffles.edupage.data.LiveClassField.PROGRESS -> prefs.liveClassShowProgress
                com.wiffles.edupage.data.LiveClassField.NEXT -> prefs.liveClassShowNext
            }
        }

    private fun buildBreakNotification(
        next: com.wiffles.edupage.ui.widgets.WidgetLesson,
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
        val title = getString(R.string.notif_live_break_title)
        val text = orderedFields().mapNotNull { field ->
            when (field) {
                com.wiffles.edupage.data.LiveClassField.PROGRESS ->
                    getString(R.string.notif_live_break_left, formatMinutes(leftMin))
                com.wiffles.edupage.data.LiveClassField.NEXT ->
                    getString(R.string.notif_live_next, describeLesson(next))
                else -> null
            }
        }.joinToString(" · ")

        val builder = NotificationCompat.Builder(this, CHANNEL_LIVE_CLASS)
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

