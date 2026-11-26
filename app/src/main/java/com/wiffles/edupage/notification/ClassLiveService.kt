package com.wiffles.edupage.notification

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wiffles.edupage.ui.widgets.readWidgetLessonsWithEvents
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
    private const val TEST_NOTIF_ID = 2002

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

    /**
     * Posts a one-off sample of the live-class card using the current settings.
     *
     * @return false when notifications are disabled for the app or the runtime permission is
     * missing, so the caller can point the user at the system settings.
     */
    fun showTest(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false

        return runCatching {
            val factory = LiveClassNotificationFactory(context)
            factory.ensureChannel()
            context.getSystemService(NotificationManager::class.java)
                .notify(TEST_NOTIF_ID, factory.buildPreview())
            true
        }.onFailure {
            Log.w("ClassLiveController", "could not post test notification: ${it.message}")
        }.getOrDefault(false)
    }
}

class ClassLiveService : Service() {

    companion object {
        const val CHANNEL_LIVE_CLASS = LiveClassNotificationFactory.CHANNEL_LIVE_CLASS
        private const val NOTIF_ID = 2001
        private const val TAG = "ClassLiveService"
        private const val TICK_MS = 30_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val notifier by lazy { LiveClassNotificationFactory(this) }

    override fun onCreate() {
        super.onCreate()
        notifier.ensureChannel()
        startForeground(NOTIF_ID, notifier.buildLoading())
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

    private fun updateNotification(): Boolean {
        val lessons = readWidgetLessonsWithEvents(this, LocalDate.now())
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
            notifier.buildClass(current, lessons)
        } else {
            val next = lessons.firstOrNull { l -> now.isBefore(l.start) }
            if (next != null) {
                val prevEnd = lessons.filter { it.end != null && !it.end.isAfter(now) }
                    .maxOfOrNull { it.end!! }
                notifier.buildBreak(next, prevEnd, now)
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
}