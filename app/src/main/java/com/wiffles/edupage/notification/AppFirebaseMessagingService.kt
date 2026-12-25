package com.wiffles.edupage.notification

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.wiffles.edupage.applicationScope
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.network.BackendRegistrationManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AppFirebaseMessagingService : FirebaseMessagingService() {

    @Inject lateinit var backendRegistrationManager: BackendRegistrationManager

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        applicationScope.launch {
            backendRegistrationManager.registerIfPossible(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        // Server-side filtering is authoritative, but honour the local toggles too
        // so a delayed unregister can never surface a muted notification.
        val prefs = AppPreferences(this)
        if (!prefs.notificationsEnabled) return

        // Silent data push: the backend's session expired. Re-authenticate on the
        // device (password stays local) and upload a fresh session. Only prompt the
        // user if that is impossible (offline, 2FA, captcha).
        if (message.data["type"] == "reauth") {
            applicationScope.launch {
                val refreshed = runCatching {
                    backendRegistrationManager.refreshSessionFromDevice()
                }.getOrDefault(false)
                if (!refreshed) {
                    FirebaseNotificationHandler.showReauthNotification(this@AppFirebaseMessagingService)
                }
            }
            return
        }

        val type = NotificationType.normalize(message.data["type"])
        when {
            type == "grade" && !prefs.notifGradesEnabled -> return
            type == "substitution" && !prefs.notifSubstitutionsEnabled -> return
            type == "chat" && !prefs.notifChatsEnabled -> return
            type != "grade" && type != "substitution" && type != "chat" && !prefs.notifMessagesEnabled -> return
        }

        FirebaseNotificationHandler.showNotification(
            context = this,
            data = message.data,
            title = message.notification?.title ?: message.data["title"],
            body = message.notification?.body ?: message.data["body"],
        )

    }
}

