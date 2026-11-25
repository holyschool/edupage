package com.edupage.api.tls

import java.security.KeyStore
import java.security.cert.CertPathValidator
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * TLS trust manager that verifies chains against the platform trust store but skips
 * revocation (OCSP/CRL) checks.
 *
 * EduPage's current certificate is issued by Sectigo, whose OCSP responder answers
 * `trylater`. Android turns that into a hard handshake failure
 * (`CertificateException: Chain validation failed`), which makes login and every API call
 * impossible. Browsers treat an unavailable revocation responder as a soft failure; this
 * manager does the same. Full path validation (signatures, validity, trust anchor) still
 * happens, and OkHttp still verifies the hostname, so an untrusted certificate is never
 * accepted — only the optional revocation lookup is skipped.
 */
object SystemTrust {

    val trustManager: X509TrustManager by lazy { createTrustManager() }

    val socketFactory: SSLSocketFactory by lazy {
        SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(trustManager), null)
        }.socketFactory
    }

    private fun createTrustManager(): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        val system = factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        val anchors = system.acceptedIssuers.map { TrustAnchor(it, null) }.toSet()
        return RevocationLenientTrustManager(system, anchors)
    }
}

/**
 * Validates a TLS chain with [PKIXParameters.isRevocationEnabled] turned off.
 *
 * Public so the app's R8 rules can keep the reflectively discovered three-argument
 * `checkServerTrusted` overload; see `app/proguard-rules.pro`.
 */
class RevocationLenientTrustManager(
    private val system: X509TrustManager,
    private val anchors: Set<TrustAnchor>,
) : X509TrustManager {

    private val certificates = CertificateFactory.getInstance("X.509")

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        system.checkClientTrusted(chain, authType)

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
        validate(chain)

    /**
     * OkHttp's `AndroidCertificateChainCleaner` discovers this overload reflectively; it is
     * the one actually used for TLS connections on Android. Keep the name and signature.
     */
    fun checkServerTrusted(
        chain: Array<X509Certificate>,
        authType: String,
        host: String,
    ): List<X509Certificate> {
        validate(chain)
        return chain.toList()
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers

    private fun validate(chain: Array<X509Certificate>) {
        // EduPage's server currently sends its leaf certificate twice; PKIX rejects the
        // duplicate with "CA key usage check failed", so drop repeated certificates first.
        val unique = ArrayList<X509Certificate>(chain.size)
        for (certificate in chain) {
            if (!unique.contains(certificate)) unique.add(certificate)
        }
        val parameters = PKIXParameters(anchors).apply { isRevocationEnabled = false }
        val path = certificates.generateCertPath(unique)
        CertPathValidator.getInstance("PKIX").validate(path, parameters)
    }
}