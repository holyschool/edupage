package com.wiffles.edupage.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.wiffles.edupage.data.SavedCredentials
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

const val WEAR_PATH_SESSION = "/edupage/phone_session"
const val WEAR_PATH_REFRESH = "/edupage/request_refresh"
const val WEAR_KEY_USERNAME = "username"
const val WEAR_KEY_SUBDOMAIN = "subdomain"
const val WEAR_KEY_SESSION_ID = "session_id"
const val WEAR_KEY_UPDATED_AT = "updated_at"
const val WEAR_KEY_VERSION = "version"
const val WEAR_SESSION_VERSION = 1
const val WEAR_OPEN_PAYLOAD = "open"

/**
 * Mirrors the current EduPage session to paired Wear OS devices through the Data Layer.
 *
 * The watch app shares the application id and signing key with this app, so `com.wiffles.edupage`
 * can read this item without a custom companion APK. Only the PHP session id, username and
 * subdomain are published — never the password. Logging out deletes the item so the watch stops
 * receiving the old session.
 */
object WearSessionSync {
    private const val TAG = "WearSessionSync"
    private const val TIMEOUT_SECONDS = 8L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Fire-and-forget publication for credential changes. Failures never affect phone login. */
    fun publish(context: Context, credentials: SavedCredentials?) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching { publishNow(appContext, credentials) }
                .onFailure { Log.d(TAG, "Wear session publish skipped: ${it.message}") }
        }
    }

    suspend fun publishNow(context: Context, credentials: SavedCredentials?) =
        withContext(Dispatchers.IO) {
            val dataClient = Wearable.getDataClient(context.applicationContext)
            val sessionId = credentials?.sessionId?.takeIf { it.isNotBlank() }
            if (credentials == null ||
                sessionId == null ||
                credentials.username.isBlank() ||
                credentials.subdomain.isBlank()
            ) {
                val uri = PutDataMapRequest.create(WEAR_PATH_SESSION).uri
                Tasks.await(
                    dataClient.deleteDataItems(uri),
                    TIMEOUT_SECONDS,
                    TimeUnit.SECONDS,
                )
                return@withContext
            }

            val request = PutDataMapRequest.create(WEAR_PATH_SESSION).apply {
                dataMap.putString(WEAR_KEY_USERNAME, credentials.username)
                dataMap.putString(WEAR_KEY_SUBDOMAIN, credentials.subdomain)
                dataMap.putString(WEAR_KEY_SESSION_ID, sessionId)
                dataMap.putLong(WEAR_KEY_UPDATED_AT, System.currentTimeMillis())
                dataMap.putInt(WEAR_KEY_VERSION, WEAR_SESSION_VERSION)
            }.setUrgent()
            Tasks.await(
                dataClient.putDataItem(request.asPutDataRequest()),
                TIMEOUT_SECONDS,
                TimeUnit.SECONDS,
            )
        }
}
