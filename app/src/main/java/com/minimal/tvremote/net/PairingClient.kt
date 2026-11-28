package com.minimal.tvremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLSocket

class InvalidCodeException : Exception("That code doesn't match the one on the TV")
class PairingException(message: String) : Exception(message)

/**
 * Pairing over port 6467 ("Polo" protocol). The TV shows a 6-character hex
 * code; its first byte is a checksum of a SHA-256 over both RSA keys and the
 * rest of the code, which is what proves both sides saw the same code.
 */
class PairingClient(private val certs: CertManager) {
    @Volatile
    private var socket: SSLSocket? = null
    private var trust: PinningTrustManager? = null

    /** Connects and asks the TV to display a pairing code. */
    suspend fun begin(host: String, clientName: String) = withContext(Dispatchers.IO) {
        close()
        val tm = PinningTrustManager(expectedFingerprint = null)
        val s = certs.createSocket(tm)
        socket = s
        trust = tm
        s.connect(InetSocketAddress(host, PAIRING_PORT), CONNECT_TIMEOUT_MS)
        s.soTimeout = READ_TIMEOUT_MS
        s.startHandshake()

        exchange(s, F_PAIRING_REQUEST_ACK) {
            message(F_PAIRING_REQUEST) {
                string(1, SERVICE_NAME)
                string(2, clientName)
            }
        }
        exchange(s, F_OPTIONS) {
            message(F_OPTIONS) {
                message(1) { int(1, ENCODING_HEX); int(2, CODE_LENGTH) } // input encodings
                int(3, ROLE_INPUT)
            }
        }
        exchange(s, F_CONFIGURATION_ACK) {
            message(F_CONFIGURATION) {
                message(1) { int(1, ENCODING_HEX); int(2, CODE_LENGTH) }
                int(2, ROLE_INPUT)
            }
        }
    }

    /** Sends the code the user typed. Returns the TV certificate fingerprint to pin. */
    suspend fun finish(code: String): String = withContext(Dispatchers.IO) {
        val s = socket ?: throw PairingException("Pairing was not started")
        val clean = code.trim().uppercase()
        if (clean.length != CODE_LENGTH || clean.any { it !in HEX }) throw InvalidCodeException()

        val serverCert = trust?.serverCertificate ?: throw PairingException("TV certificate missing")
        val serverKey = serverCert.publicKey as RSAPublicKey
        val clientKey = certs.certificate.publicKey as RSAPublicKey

        val digest = MessageDigest.getInstance("SHA-256").run {
            update(unsignedBytes(clientKey.modulus))
            update(unsignedBytes(clientKey.publicExponent))
            update(unsignedBytes(serverKey.modulus))
            update(unsignedBytes(serverKey.publicExponent))
            update(hexToBytes(clean.substring(2)))
            digest()
        }
        if (digest[0] != clean.substring(0, 2).toInt(16).toByte()) throw InvalidCodeException()

        try {
            exchange(s, F_SECRET_ACK) { message(F_SECRET) { bytes(1, digest) } }
        } catch (e: PairingException) {
            throw if (e.message == STATUS_BAD_SECRET.toString()) InvalidCodeException() else e
        }
        close()
        fingerprintOf(serverCert)
    }

    fun close() {
        runCatching { socket?.close() }
        socket = null
        trust = null
    }

    private fun exchange(s: SSLSocket, expectedField: Int, body: ProtoWriter.() -> Unit) {
        val request = proto {
            int(1, PROTOCOL_VERSION)
            int(2, STATUS_OK)
            body()
        }
        Framing.write(s.outputStream, request)
        val reply = ProtoMessage.parse(Framing.read(s.inputStream))
        val status = reply.int(2)
        if (status != STATUS_OK) throw PairingException(status.toString())
        if (!reply.has(expectedField)) throw PairingException("Unexpected reply from TV")
    }

    private fun unsignedBytes(n: BigInteger): ByteArray {
        val hex = n.toString(16).let { if (it.length % 2 == 1) "0$it" else it }
        return hexToBytes(hex)
    }

    private fun hexToBytes(hex: String): ByteArray =
        ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    companion object {
        const val PAIRING_PORT = 6467
        const val CODE_LENGTH = 6
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val HEX = "0123456789ABCDEF"
        private const val SERVICE_NAME = "atvremote"
        private const val PROTOCOL_VERSION = 2
        private const val STATUS_OK = 200
        private const val STATUS_BAD_SECRET = 402
        private const val ENCODING_HEX = 3
        private const val ROLE_INPUT = 1

        private const val F_PAIRING_REQUEST = 10
        private const val F_PAIRING_REQUEST_ACK = 11
        private const val F_OPTIONS = 20
        private const val F_CONFIGURATION = 30
        private const val F_CONFIGURATION_ACK = 31
        private const val F_SECRET = 40
        private const val F_SECRET_ACK = 41
    }
}
