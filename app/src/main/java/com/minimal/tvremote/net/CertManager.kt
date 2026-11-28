package com.minimal.tvremote.net

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * Owns this phone's client identity. The TV remembers the client certificate
 * after pairing, so it is generated once and kept in app-private storage.
 */
class CertManager(context: Context) {
    private val keyFile = File(context.noBackupFilesDir, "client_key.der")
    private val certFile = File(context.noBackupFilesDir, "client_cert.der")

    private val identity: Pair<PrivateKey, X509Certificate> by lazy { loadOrCreate() }

    val certificate: X509Certificate get() = identity.second

    /** Creates an unconnected TLS socket that presents our certificate. */
    fun createSocket(trust: PinningTrustManager): SSLSocket {
        val context = SSLContext.getInstance("TLS")
        context.init(arrayOf(FixedKeyManager()), arrayOf(trust), SecureRandom())
        return context.socketFactory.createSocket() as SSLSocket
    }

    @Synchronized
    private fun loadOrCreate(): Pair<PrivateKey, X509Certificate> {
        if (keyFile.exists() && certFile.exists()) {
            runCatching {
                val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                val cert = CertificateFactory.getInstance("X.509")
                    .generateCertificate(ByteArrayInputStream(certFile.readBytes())) as X509Certificate
                return key to cert
            }
        }
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        val pair = generator.generateKeyPair()
        val der = SelfSignedCert.create(pair.public.encoded, pair.private, "atvremote")
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(der)) as X509Certificate
        keyFile.writeBytes(pair.private.encoded)
        certFile.writeBytes(cert.encoded)
        return pair.private to cert
    }

    private inner class FixedKeyManager : X509ExtendedKeyManager() {
        override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(ALIAS)
        override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = ALIAS
        override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = ALIAS
        override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
        override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
        override fun getCertificateChain(alias: String?): Array<X509Certificate> = arrayOf(identity.second)
        override fun getPrivateKey(alias: String?): PrivateKey = identity.first
    }

    private companion object {
        const val ALIAS = "client"
    }
}

/**
 * TVs use self-signed certificates, so there is no CA to check against.
 * Instead we trust the TV's certificate on first use (during pairing) and pin
 * its fingerprint for every later connection.
 */
class PinningTrustManager(private val expectedFingerprint: String?) : X509TrustManager {
    @Volatile
    var serverCertificate: X509Certificate? = null
        private set

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val leaf = chain?.firstOrNull() ?: throw CertificateException("TV sent no certificate")
        val fingerprint = fingerprintOf(leaf)
        if (expectedFingerprint != null && !expectedFingerprint.equals(fingerprint, ignoreCase = true)) {
            throw CertificateException("TV certificate changed; pair again")
        }
        serverCertificate = leaf
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        throw CertificateException("Client certificates are not accepted")
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

fun fingerprintOf(cert: X509Certificate): String =
    MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }

/** Builds a minimal self-signed X.509 v3 certificate with plain DER encoding. */
private object SelfSignedCert {
    private val SHA256_WITH_RSA = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)
    private val COMMON_NAME = byteArrayOf(0x55, 0x04, 0x03)

    fun create(publicKeyInfo: ByteArray, privateKey: PrivateKey, commonName: String): ByteArray {
        val algorithm = seq(tlv(0x06, SHA256_WITH_RSA), byteArrayOf(0x05, 0x00))
        val name = seq(tlv(0x31, seq(tlv(0x06, COMMON_NAME), tlv(0x0C, commonName.toByteArray()))))
        val now = System.currentTimeMillis()
        val validity = seq(utcTime(Date(now - DAY)), utcTime(Date(now + 3650L * DAY)))
        val serial = BigInteger(64, SecureRandom()).abs().add(BigInteger.ONE)
        val tbs = seq(
            tlv(0xA0, tlv(0x02, byteArrayOf(2))), // version: v3
            tlv(0x02, serial.toByteArray()),
            algorithm,
            name,
            validity,
            name,
            publicKeyInfo,
        )
        val signature = Signature.getInstance("SHA256withRSA").run {
            initSign(privateKey)
            update(tbs)
            sign()
        }
        return seq(tbs, algorithm, tlv(0x03, byteArrayOf(0) + signature))
    }

    private const val DAY = 86_400_000L

    private fun utcTime(date: Date): ByteArray {
        val format = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return tlv(0x17, format.format(date).toByteArray())
    }

    private fun seq(vararg parts: ByteArray): ByteArray = tlv(0x30, parts.fold(ByteArray(0)) { acc, p -> acc + p })

    private fun tlv(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 0x80 -> out.write(len)
            len < 0x100 -> { out.write(0x81); out.write(len) }
            len < 0x10000 -> { out.write(0x82); out.write(len shr 8); out.write(len and 0xFF) }
            else -> { out.write(0x83); out.write(len shr 16); out.write((len shr 8) and 0xFF); out.write(len and 0xFF) }
        }
        out.write(content)
        return out.toByteArray()
    }
}
