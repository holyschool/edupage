package com.wiffles.edupage.network

import android.util.Base64
import com.wiffles.edupage.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackendSecurityManager @Inject constructor(
    private val appPreferences: AppPreferences,
    private val backendApi: BackendApi
) {
    private var cachedPublicKey: PublicKey? = null

    /** Call when the backend URL/key changes so the next registration refetches. */
    fun clearCache() {
        cachedPublicKey = null
    }

    suspend fun getPublicKey(): PublicKey? = withContext(Dispatchers.IO) {
        cachedPublicKey?.let { return@withContext it }

        val baseUrl = appPreferences.backendEffectiveUrl
        val apiKey = appPreferences.backendEffectiveKey
        if (baseUrl.isBlank() || apiKey.isBlank()) return@withContext null

        val result = runCatching { backendApi.getPublicKey(baseUrl, apiKey) }.getOrNull()
        if (result == null || !result.ok) return@withContext null

        try {
            val json = JSONObject(result.body)
            val pem = json.getString("publicKey")
            val cleanPem = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replace("\n", "")
                .trim()

            val keyBytes = Base64.decode(cleanPem, Base64.DEFAULT)
            val spec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val key = keyFactory.generatePublic(spec)
            cachedPublicKey = key
            key
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun encryptPassword(password: String): String? = withContext(Dispatchers.IO) {
        val publicKey = getPublicKey() ?: return@withContext null
        try {
            // Spell out SHA-256 for both the OAEP hash and MGF1 so this matches the
            // backend's crypto.privateDecrypt({ oaepHash: "sha256" }). The platform
            // default for "OAEPWithSHA-256AndMGF1Padding" can still use MGF1-SHA1.
            val cipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
            val spec = OAEPParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT,
            )
            cipher.init(Cipher.ENCRYPT_MODE, publicKey, spec)
            val encryptedBytes = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

