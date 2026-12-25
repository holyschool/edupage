package com.wiffles.edupage.network

import android.util.Log
import com.edupage.api.Edupage
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.Gson
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.CredentialStore
import com.wiffles.edupage.data.SavedCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/**
 * Owns the device's relationship with the notify backend.
 *
 * The password never leaves the phone: registration and session refreshes send
 * only the EduPage session cookie the app already holds. Everything else
 * authenticates with the opaque per-device token returned by the backend.
 */
@Singleton
class BackendRegistrationManager @Inject constructor(
    private val backendApi: BackendApi,
    private val credentialStore: CredentialStore,
    private val appPreferences: AppPreferences,
    private val edupage: Edupage,
    private val gson: Gson,
) {
    data class ReadSyncResult(val ok: Boolean, val ids: Set<Int>)

    data class AppAnnouncement(
        val id: Long,
        val title: String,
        val body: String,
        val level: String,
        val createdAt: Long,
        val expiresAt: Long?,
        /** Absolute app-key-gated URL of the optional banner image, if any. */
        val bannerUrl: String? = null,
    )

    private data class SessionInfo(val sessionId: String, val gsecHash: String?)

    companion object {
        private const val TAG = "BackendRegistration"
        private val ANNOUNCEMENT_LEVELS = setOf("info", "warning", "critical")
        private val ANNOUNCEMENT_BANNER_PATH = Regex("^/api/announcements/\\d+/banner$")
    }

    private fun configured(): Boolean =
        appPreferences.backendEffectiveUrl.isNotBlank() &&
            appPreferences.backendEffectiveKey.isNotBlank()

    private fun deviceSettings(fcmToken: String?): Map<String, Any?> = buildMap {
        if (!fcmToken.isNullOrBlank()) put("fcmToken", fcmToken)
        put("platform", "android")
        put("appVersion", appPreferences.appVersionName)
        put("notifyGrades", appPreferences.notifGradesEnabled)
        put("notifyMessages", appPreferences.notifMessagesEnabled)
        put("notifySubstitutions", appPreferences.notifSubstitutionsEnabled)
        put("notifyChats", appPreferences.notifChatsEnabled)
        // Enables silent "re-auth" pushes instead of a visible notification.
        put("supportsReauth", true)
    }

    /** The live EduPage session, falling back to the last persisted cookie. */
    private fun currentSession(credentials: SavedCredentials): SessionInfo? {
        val host = "${credentials.subdomain}.edupage.org"
        val sessionId = edupage.session.cookieJar.getSessionId(host)
            ?: credentials.sessionId
            ?: return null
        if (sessionId.isBlank()) return null
        return SessionInfo(sessionId, edupage.session.gsecHash)
    }

    /**
     * Registers this device, or refreshes its settings when a token already
     * exists. Returns false (without touching the network) when notifications
     * are disabled, unless [force] is set from an explicit user action.
     */
    suspend fun registerIfPossible(fcmToken: String, force: Boolean = false): Boolean =
        withContext(Dispatchers.IO) {
            if (!force && !appPreferences.notificationsEnabled) return@withContext false
            if (!configured()) return@withContext false

            val baseUrl = appPreferences.backendEffectiveUrl.trim()
            val appKey = appPreferences.backendEffectiveKey.trim()
            val credentials = credentialStore.load() ?: return@withContext false
            val session = currentSession(credentials)

            // Fast path: an existing device token refreshes settings without a login.
            val existingToken = credentialStore.loadBackendDeviceToken()
            if (existingToken != null) {
                val payload = gson.toJson(deviceSettings(fcmToken))
                val result = runCatching { backendApi.updateDevice(baseUrl, existingToken, payload) }
                    .getOrNull()
                when {
                    result?.ok == true -> {
                        // Keep the server's session copy fresh when we have one.
                        session?.let { uploadSessionInternal(baseUrl, existingToken, it) }
                        return@withContext true
                    }
                    result != null && result.code != 401 && result.code != 404 -> {
                        Log.w(TAG, "Backend device update failed (${result.code})")
                        return@withContext false
                    }
                    // Token was rotated or the backend changed: fall through to register.
                    else -> credentialStore.clearBackendDeviceToken()
                }
            }

            if (session == null) {
                Log.w(TAG, "Backend registration skipped: no EduPage session available")
                return@withContext false
            }

            val payload = gson.toJson(
                buildMap {
                    put("subdomain", credentials.subdomain)
                    put("username", credentials.username)
                    put("sessionId", session.sessionId)
                    session.gsecHash?.let { put("gsecHash", it) }
                    putAll(deviceSettings(fcmToken))
                }
            )
            val result = runCatching { backendApi.registerDevice(baseUrl, appKey, payload) }
                .getOrElse {
                    Log.w(TAG, "Backend registration failed: ${it.message}")
                    return@withContext false
                }
            if (!result.ok) {
                Log.w(TAG, "Backend registration failed (${result.code}): ${result.body}")
                return@withContext false
            }

            val deviceToken = parseDeviceToken(result.body)
            if (deviceToken == null) {
                Log.w(TAG, "Backend registration returned no device token")
                return@withContext false
            }
            credentialStore.saveBackendDeviceToken(deviceToken)
            credentialStore.updateSessionId(session.sessionId)
            Log.i(TAG, "Backend registration ok")
            true
        }

    /**
     * Called right after a login or silent session restore so the backend gets a
     * fresh session without waiting for the next app start.
     */
    suspend fun syncAfterSession() = withContext(Dispatchers.IO) {
        if (!appPreferences.notificationsEnabled) return@withContext
        if (!configured()) return@withContext
        if (credentialStore.loadBackendDeviceToken() != null) {
            uploadSession()
            return@withContext
        }
        val token = runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext
        registerIfPossible(token)
    }

    /** Uploads the current session for an already-registered device. */
    suspend fun uploadSession(): Boolean = withContext(Dispatchers.IO) {
        val credentials = credentialStore.load() ?: return@withContext false
        val session = currentSession(credentials) ?: return@withContext false
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext false
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext false
        uploadSessionInternal(baseUrl, deviceToken, session)
    }

    /**
     * Handles a silent "re-auth" push: logs in on the device (the password stays
     * local) and uploads the fresh session. Returns false when 2FA/captcha/offline
     * prevent an automatic refresh, so the caller can prompt the user.
     */
    suspend fun refreshSessionFromDevice(): Boolean = withContext(Dispatchers.IO) {
        if (!appPreferences.notificationsEnabled) return@withContext false
        val credentials = credentialStore.load() ?: return@withContext false
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext false
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext false

        val twoFactor = runCatching {
            edupage.login(credentials.username, credentials.password, credentials.subdomain)
        }.getOrElse {
            Log.w(TAG, "Re-auth login failed: ${it.message}")
            return@withContext false
        }
        if (twoFactor != null) {
            Log.w(TAG, "Re-auth requires two-factor; deferring to the user")
            return@withContext false
        }

        val session = currentSession(credentials) ?: return@withContext false
        credentialStore.updateSessionId(session.sessionId)
        uploadSessionInternal(baseUrl, deviceToken, session)
    }

    private fun uploadSessionInternal(
        baseUrl: String,
        deviceToken: String,
        session: SessionInfo,
    ): Boolean {
        val payload = gson.toJson(
            buildMap {
                put("sessionId", session.sessionId)
                session.gsecHash?.let { put("gsecHash", it) }
            }
        )
        val result = runCatching { backendApi.uploadSession(baseUrl, deviceToken, payload) }
            .getOrNull()
        if (result == null || !result.ok) {
            Log.w(TAG, "Session upload failed (${result?.code ?: "network"})")
            return false
        }
        return true
    }

    /**
     * Stops this device from receiving pushes. The token is kept so the device can
     * still authenticate a later "delete all data"; it is wiped by logout/delete.
     */
    suspend fun unregisterIfPossible(): Boolean = withContext(Dispatchers.IO) {
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext true
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) {
            credentialStore.clearBackendDeviceToken()
            return@withContext true
        }
        val result = runCatching { backendApi.unregister(baseUrl, deviceToken) }.getOrNull()
            ?: return@withContext false
        if (result.ok) {
            true
        } else if (result.code == 401 || result.code == 404) {
            credentialStore.clearBackendDeviceToken()
            true
        } else {
            Log.w(TAG, "Backend unregister failed (${result.code})")
            false
        }
    }

    suspend fun fetchReadMessageIds(limit: Int = 1000): ReadSyncResult = withContext(Dispatchers.IO) {
        val deviceToken = credentialStore.loadBackendDeviceToken()
            ?: return@withContext ReadSyncResult(false, emptySet())
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext ReadSyncResult(false, emptySet())

        val payload = gson.toJson(mapOf("limit" to limit))
        val result = runCatching { backendApi.fetchReadMessages(baseUrl, deviceToken, payload) }
            .getOrElse { return@withContext ReadSyncResult(false, emptySet()) }
        if (!result.ok) return@withContext ReadSyncResult(false, emptySet())
        return@withContext parseIds(result.body)
    }

    suspend fun markMessagesRead(ids: Collection<Int>): Boolean = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext true
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext false
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext false

        val payload = gson.toJson(mapOf("ids" to ids))
        val result = runCatching { backendApi.markMessagesRead(baseUrl, deviceToken, payload) }
            .getOrElse { return@withContext false }
        result.ok
    }

    suspend fun syncReadState(ids: Collection<Int>, limit: Int = 1000): ReadSyncResult =
        withContext(Dispatchers.IO) {
            val deviceToken = credentialStore.loadBackendDeviceToken()
                ?: return@withContext ReadSyncResult(false, emptySet())
            val baseUrl = appPreferences.backendEffectiveUrl.trim()
            if (baseUrl.isBlank()) return@withContext ReadSyncResult(false, emptySet())

            val payload = gson.toJson(mapOf("limit" to limit, "ids" to ids))
            val result = runCatching { backendApi.syncReadMessages(baseUrl, deviceToken, payload) }
                .getOrElse { return@withContext ReadSyncResult(false, emptySet()) }
            if (!result.ok) return@withContext ReadSyncResult(false, emptySet())
            return@withContext parseIds(result.body)
        }

    suspend fun deleteAllData(): Boolean = withContext(Dispatchers.IO) {
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext false
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext false

        val result = runCatching { backendApi.deleteAllData(baseUrl, deviceToken, "{}") }
            .getOrElse { return@withContext false }
        if (result.ok) {
            credentialStore.clearBackendDeviceToken()
            appPreferences.clearAnnouncementState()
        }
        result.ok
    }

    suspend fun fetchAnnouncements(): List<AppAnnouncement> = withContext(Dispatchers.IO) {
        if (!configured()) return@withContext emptyList()
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        val appKey = appPreferences.backendEffectiveKey.trim()
        val deviceToken = credentialStore.loadBackendDeviceToken()
        val result = runCatching { backendApi.fetchAnnouncements(baseUrl, appKey, deviceToken) }
            .getOrElse { return@withContext emptyList() }
        if (!result.ok) return@withContext emptyList()
        parseAnnouncements(result.body, baseUrl)
    }

    suspend fun ackAnnouncement(id: Long): Boolean = withContext(Dispatchers.IO) {
        val deviceToken = credentialStore.loadBackendDeviceToken() ?: return@withContext false
        val baseUrl = appPreferences.backendEffectiveUrl.trim()
        if (baseUrl.isBlank()) return@withContext false
        val payload = gson.toJson(mapOf("id" to id))
        runCatching { backendApi.ackAnnouncement(baseUrl, deviceToken, payload) }
            .getOrNull()?.ok == true
    }

    private fun parseAnnouncements(body: String, baseUrl: String): List<AppAnnouncement> = runCatching {
        val array = JSONObject(body).optJSONArray("announcements") ?: JSONArray()
        val root = baseUrl.trim().trimEnd('/')
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optLong("id", -1L)
                val title = obj.optString("title").trim()
                val text = obj.optString("body").trim()
                // Defensive parsing: the server validates these, but never let a
                // malformed row render an empty or oversized sheet.
                if (id <= 0L || title.isEmpty() || text.isEmpty()) continue
                val rawLevel = obj.optString("level").lowercase()
                val relativeBanner = obj.optString("bannerUrl").trim()
                    .takeIf { ANNOUNCEMENT_BANNER_PATH.matches(it) }
                add(
                    AppAnnouncement(
                        id = id,
                        title = title.take(200),
                        body = text.take(8000),
                        level = rawLevel.takeIf { it in ANNOUNCEMENT_LEVELS } ?: "info",
                        createdAt = obj.optLong("createdAt", 0L),
                        expiresAt = if (obj.isNull("expiresAt")) null
                        else obj.optLong("expiresAt").takeIf { it > 0L },
                        // Only the server's fixed relative path is accepted, so a
                        // compromised response can never point Coil at another host.
                        bannerUrl = relativeBanner?.let { root + it },
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun parseDeviceToken(body: String): String? = runCatching {
        JSONObject(body).optString("deviceToken").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun parseIds(body: String): ReadSyncResult = runCatching {
        val ids = JSONObject(body).optJSONArray("ids") ?: JSONArray()
        val out = mutableSetOf<Int>()
        for (i in 0 until ids.length()) {
            val value = ids.optInt(i, -1)
            if (value >= 0) out.add(value)
        }
        ReadSyncResult(true, out)
    }.getOrDefault(ReadSyncResult(false, emptySet()))
}