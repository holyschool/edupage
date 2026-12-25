package com.wiffles.edupage.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin HTTP client for the notify backend.
 *
 * Only [registerDevice] and [getPublicKey] use the app key; everything that
 * touches user data authenticates with the opaque per-device token returned by
 * registration. The user's EduPage password is never sent on those calls.
 */
@Singleton
class BackendApi @Inject constructor(
    private val httpClient: OkHttpClient,
) {
    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }

    data class ApiResult(val ok: Boolean, val code: Int, val body: String)

    fun getPublicKey(
        baseUrl: String,
        appKey: String,
    ): ApiResult = get(baseUrl, "/api/public-key", appKey)

    fun registerDevice(
        baseUrl: String,
        appKey: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/register", appKey = appKey, payload = payload)

    fun updateDevice(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/device", deviceToken = deviceToken, payload = payload)

    fun uploadSession(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/session", deviceToken = deviceToken, payload = payload)

    fun unregister(
        baseUrl: String,
        deviceToken: String,
    ): ApiResult = post(baseUrl, "/api/unregister", deviceToken = deviceToken)

    fun fetchReadMessages(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/messages/read", deviceToken = deviceToken, payload = payload)

    fun markMessagesRead(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/messages/mark-read", deviceToken = deviceToken, payload = payload)

    fun syncReadMessages(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/messages/sync", deviceToken = deviceToken, payload = payload)

    fun fetchAnnouncements(
        baseUrl: String,
        appKey: String,
        deviceToken: String? = null,
    ): ApiResult = get(
        baseUrl,
        "/api/announcements",
        appKey = appKey,
        deviceToken = deviceToken,
    )

    fun ackAnnouncement(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/announcements/ack", deviceToken = deviceToken, payload = payload)

    fun deleteAllData(
        baseUrl: String,
        deviceToken: String,
        payload: String,
    ): ApiResult = post(baseUrl, "/api/delete-all-data", deviceToken = deviceToken, payload = payload)

    private fun get(
        baseUrl: String,
        path: String,
        appKey: String? = null,
        deviceToken: String? = null,
    ): ApiResult {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .applyAuth(appKey, deviceToken)
            .get()
            .build()
        return execute(request)
    }

    private fun post(
        baseUrl: String,
        path: String,
        appKey: String? = null,
        deviceToken: String? = null,
        payload: String = "{}",
    ): ApiResult {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .applyAuth(appKey, deviceToken)
            .post(payload.toRequestBody(JSON))
            .build()
        return execute(request)
    }

    private fun Request.Builder.applyAuth(appKey: String?, deviceToken: String?): Request.Builder {
        if (!appKey.isNullOrBlank()) addHeader("Authorization", "Bearer $appKey")
        if (!deviceToken.isNullOrBlank()) addHeader("X-Device-Token", deviceToken)
        return this
    }

    private fun execute(request: Request): ApiResult =
        httpClient.newCall(request).execute().use { response ->
            ApiResult(response.isSuccessful, response.code, response.body?.string().orEmpty())
        }
}
