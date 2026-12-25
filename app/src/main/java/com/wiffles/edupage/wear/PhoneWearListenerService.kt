package com.wiffles.edupage.wear

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.wiffles.edupage.MainActivity
import com.wiffles.edupage.data.CredentialStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Answers a watch asking for the latest session (for example after the watch app was offline
 * when the phone refreshed its cookies) and brings EduPage2 to the front when the user taps
 * "Continue on phone" or the phone has no session to share yet.
 */
class PhoneWearListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != WEAR_PATH_REFRESH) return
        val wantsOpen = runCatching { messageEvent.data.decodeToString() }
            .getOrDefault("") == WEAR_OPEN_PAYLOAD
        scope.launch {
            val credentials = runCatching {
                CredentialStore(applicationContext).load()
            }.onFailure {
                Log.d(TAG, "Could not read credentials for watch refresh: ${it.message}")
            }.getOrNull()
            runCatching { WearSessionSync.publishNow(applicationContext, credentials) }
                .onFailure { Log.d(TAG, "Watch refresh publish failed: ${it.message}") }
            if (wantsOpen || credentials?.sessionId.isNullOrBlank()) {
                withContext(Dispatchers.Main.immediate) { openEdupage() }
            }
        }
    }

    private fun openEdupage() {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(intent) }
            .onFailure { Log.d(TAG, "Could not open EduPage2 for the watch: ${it.message}") }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "PhoneWearListener"
    }
}
