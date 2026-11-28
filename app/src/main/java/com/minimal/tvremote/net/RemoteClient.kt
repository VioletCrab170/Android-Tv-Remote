package com.minimal.tvremote.net

import android.os.Build
import android.util.Log
import android.view.KeyEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Connecting : ConnectionState
    data object Connected : ConnectionState
    /** The TV no longer recognises this phone (or its certificate changed). */
    data object NeedsPairing : ConnectionState
    data class Failed(val reason: String) : ConnectionState
}

data class VolumeInfo(val level: Int, val max: Int, val muted: Boolean)

enum class KeyDirection(val wire: Int) { START_LONG(1), END_LONG(2), SHORT(3) }

/**
 * The control channel on port 6466. After TLS, the TV sends a configure
 * message and pings every few seconds; we answer and then inject key events.
 */
class RemoteClient(private val certs: CertManager, private val packageName: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionId = AtomicInteger(0)

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _volume = MutableStateFlow<VolumeInfo?>(null)
    val volume: StateFlow<VolumeInfo?> = _volume.asStateFlow()

    private val _tvOn = MutableStateFlow<Boolean?>(null)
    val tvOn: StateFlow<Boolean?> = _tvOn.asStateFlow()

    private val _currentApp = MutableStateFlow<String?>(null)
    val currentApp: StateFlow<String?> = _currentApp.asStateFlow()

    private val _keyboardRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Emits when a text field gets focus on the TV. */
    val keyboardRequests: SharedFlow<Unit> = _keyboardRequests.asSharedFlow()

    private val _supportsVoice = MutableStateFlow(true)
    /** Whether the TV advertised voice support in its configure message. */
    val supportsVoice: StateFlow<Boolean> = _supportsVoice.asStateFlow()

    @Volatile private var voiceBegin: CompletableDeferred<Int>? = null
    @Volatile private var activeFeatures = FEATURES

    @Volatile private var socket: SSLSocket? = null
    @Volatile private var outbox: Channel<ByteArray>? = null
    private var session: Job? = null

    @Volatile private var imeCounter = 0
    @Volatile private var fieldCounter = 0
    @Volatile private var imeKnown = false
    private var lastSentText = ""

    fun connect(host: String, fingerprint: String) {
        disconnect()
        val id = sessionId.incrementAndGet()
        _state.value = ConnectionState.Connecting
        session = scope.launch {
            val box = Channel<ByteArray>(Channel.UNLIMITED)
            outbox = box
            var handshakeDone = false
            var configured = false
            val s = certs.createSocket(PinningTrustManager(fingerprint))
            socket = s
            try {
                s.tcpNoDelay = true
                s.connect(InetSocketAddress(host, REMOTE_PORT), CONNECT_TIMEOUT_MS)
                s.soTimeout = IDLE_TIMEOUT_MS
                s.startHandshake()
                handshakeDone = true

                val output = s.outputStream
                launch {
                    try {
                        for (msg in box) Framing.write(output, msg)
                    } catch (_: IOException) {
                        runCatching { s.close() }
                    }
                }

                val input = s.inputStream.buffered()
                while (isActive) {
                    val msg = ProtoMessage.parse(Framing.read(input))
                    if (msg.has(F_SET_ACTIVE) || msg.has(F_CONFIGURE)) configured = true
                    handle(msg, box, id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (sessionId.get() == id) {
                    _state.value = when {
                        e is SSLException && !configured -> ConnectionState.NeedsPairing
                        handshakeDone && !configured && (e is EOFException || e is SSLException) -> ConnectionState.NeedsPairing
                        handshakeDone -> ConnectionState.Failed("Lost connection to the TV")
                        else -> ConnectionState.Failed("Can't reach the TV")
                    }
                }
            } finally {
                box.close()
                if (outbox === box) outbox = null
                runCatching { s.close() }
            }
        }
    }

    fun disconnect() {
        sessionId.incrementAndGet()
        session?.cancel()
        session = null
        runCatching { socket?.close() } // unblocks the blocking read
        socket = null
        outbox = null
        imeKnown = false
        lastSentText = ""
        _state.value = ConnectionState.Idle
    }

    private fun handle(msg: ProtoMessage, box: Channel<ByteArray>, id: Int) {
        when {
            msg.has(F_CONFIGURE) -> {
                val tvFeatures = msg.message(F_CONFIGURE)?.int(1) ?: 0
                // Only claim features the TV also supports, as Google's own remote does.
                activeFeatures = if (tvFeatures != 0) FEATURES and tvFeatures else FEATURES
                _supportsVoice.value = activeFeatures and FEATURE_VOICE != 0
                Log.i(TAG, "TV features=$tvFeatures active=$activeFeatures voice=${_supportsVoice.value}")
                box.trySend(proto {
                message(F_CONFIGURE) {
                    int(1, activeFeatures)
                    message(2) {
                        string(1, Build.MODEL)
                        string(2, Build.MANUFACTURER)
                        int(3, 1)
                        string(4, "1")
                        string(5, SERVICE_PACKAGE)
                        string(6, "1.0.0")
                    }
                }
            })
            }
            msg.has(F_VOICE_BEGIN) -> {
                val sid = msg.message(F_VOICE_BEGIN)?.int(1) ?: 0
                Log.i(TAG, "TV voice begin session=$sid (waiting=${voiceBegin != null})")
                voiceBegin?.complete(sid)
            }
            msg.has(F_VOICE_END) -> Log.i(TAG, "TV ended voice session")
            msg.has(F_ERROR) -> Log.w(TAG, "TV reported an error: ${msg.bytes(F_ERROR)?.size ?: 0} bytes")
            msg.has(F_SET_ACTIVE) -> {
                box.trySend(proto { message(F_SET_ACTIVE) { int(1, activeFeatures) } })
                if (sessionId.get() == id) _state.value = ConnectionState.Connected
            }
            msg.has(F_PING_REQUEST) -> {
                val value = msg.message(F_PING_REQUEST)?.int(1) ?: 0
                box.trySend(proto { message(F_PING_RESPONSE) { int(1, value) } })
            }
            msg.has(F_IME_KEY_INJECT) -> msg.message(F_IME_KEY_INJECT)?.let { m ->
                m.message(1)?.string(12)?.let { _currentApp.value = it }
                m.message(2)?.let { fieldCounter = it.int(1); imeKnown = true }
            }
            msg.has(F_IME_BATCH_EDIT) -> msg.message(F_IME_BATCH_EDIT)?.let { m ->
                imeCounter = m.int(1)
                fieldCounter = m.int(2)
                imeKnown = true
            }
            msg.has(F_IME_SHOW_REQUEST) -> {
                msg.message(F_IME_SHOW_REQUEST)?.message(2)?.let { fieldCounter = it.int(1); imeKnown = true }
                lastSentText = ""
                _keyboardRequests.tryEmit(Unit)
            }
            msg.has(F_START) -> _tvOn.value = msg.message(F_START)?.bool(1) ?: false
            msg.has(F_SET_VOLUME) -> msg.message(F_SET_VOLUME)?.let { v ->
                _volume.value = VolumeInfo(level = v.int(7), max = v.int(6), muted = v.bool(8))
            }
        }
    }

    private fun send(message: ByteArray) {
        if (_state.value == ConnectionState.Connected) outbox?.trySend(message)
    }

    fun sendKey(keyCode: Int, direction: KeyDirection = KeyDirection.SHORT) = send(proto {
        message(F_KEY_INJECT) {
            int(1, keyCode)
            int(2, direction.wire)
        }
    })

    /** Opens an app on the TV through a deep link, e.g. https://www.youtube.com */
    fun launchApp(link: String) = send(proto { message(F_APP_LINK) { string(1, link) } })

    /**
     * Mirrors the whole text of the phone's field into the focused TV field.
     * Falls back to typing key events when the TV hasn't shared its IME state.
     */
    fun sendText(text: String) {
        if (imeKnown) {
            send(proto {
                message(F_IME_BATCH_EDIT) {
                    int(1, imeCounter)
                    int(2, fieldCounter)
                    message(3) {
                        int(1, 1)
                        message(2) {
                            int(1, text.length - 1)
                            int(2, text.length - 1)
                            string(3, text)
                        }
                    }
                }
            })
        } else {
            val previous = lastSentText
            val common = previous.commonPrefixWith(text).length
            repeat(previous.length - common) { sendKey(KeyEvent.KEYCODE_DEL) }
            text.substring(common).forEach { ch -> keyCodeFor(ch)?.let { sendKey(it) } }
        }
        lastSentText = text
    }

    /**
     * Asks the TV to open a voice session (it answers KEYCODE_SEARCH with a
     * voice-begin carrying a session id). Returns null if the TV doesn't.
     */
    suspend fun startVoice(): Int? {
        if (_state.value != ConnectionState.Connected) return null
        val pending = CompletableDeferred<Int>()
        voiceBegin = pending
        sendKey(KeyEvent.KEYCODE_SEARCH)
        val id = withTimeoutOrNull(VOICE_BEGIN_TIMEOUT_MS) { pending.await() }
        voiceBegin = null
        Log.i(TAG, "Voice start -> session=$id")
        if (id != null) send(proto { message(F_VOICE_BEGIN) { int(1, id) } })
        return id
    }

    /** 16-bit mono 8 kHz PCM, 8–20 KB per message. */
    fun sendVoice(sessionId: Int, samples: ByteArray) = send(proto {
        message(F_VOICE_PAYLOAD) {
            int(1, sessionId)
            bytes(2, samples)
        }
    })

    fun endVoice(sessionId: Int) {
        Log.i(TAG, "Voice end session=$sessionId")
        send(proto { message(F_VOICE_END) { int(1, sessionId) } })
    }

    fun close() {
        disconnect()
        scope.coroutineContext[Job]?.cancel()
    }

    private fun keyCodeFor(ch: Char): Int? = when (ch.lowercaseChar()) {
        in 'a'..'z' -> KeyEvent.KEYCODE_A + (ch.lowercaseChar() - 'a')
        in '0'..'9' -> KeyEvent.KEYCODE_0 + (ch - '0')
        ' ' -> KeyEvent.KEYCODE_SPACE
        '.' -> KeyEvent.KEYCODE_PERIOD
        ',' -> KeyEvent.KEYCODE_COMMA
        '@' -> KeyEvent.KEYCODE_AT
        '-' -> KeyEvent.KEYCODE_MINUS
        '/' -> KeyEvent.KEYCODE_SLASH
        '\n' -> KeyEvent.KEYCODE_ENTER
        else -> null
    }

    companion object {
        const val REMOTE_PORT = 6466
        private const val CONNECT_TIMEOUT_MS = 5_000
        /** The TV pings every ~5 s, so silence this long means the link is dead. */
        private const val IDLE_TIMEOUT_MS = 20_000
        /** Feature bitmask: ping, key, IME, voice, power, volume and app links. */
        private const val FEATURES = 1 or 2 or 4 or 8 or 32 or 64 or 512
        private const val FEATURE_VOICE = 8
        private const val VOICE_BEGIN_TIMEOUT_MS = 2_000L

        private const val F_CONFIGURE = 1
        private const val F_SET_ACTIVE = 2
        private const val F_PING_REQUEST = 8
        private const val F_PING_RESPONSE = 9
        private const val F_KEY_INJECT = 10
        private const val F_IME_KEY_INJECT = 20
        private const val F_IME_BATCH_EDIT = 21
        private const val F_IME_SHOW_REQUEST = 22
        private const val F_VOICE_BEGIN = 30
        private const val F_VOICE_PAYLOAD = 31
        private const val F_VOICE_END = 32
        private const val TAG = "TvRemote"
        private const val SERVICE_PACKAGE = "atvremote"
        private const val F_ERROR = 3
        private const val F_START = 40
        private const val F_SET_VOLUME = 50
        private const val F_APP_LINK = 90
    }
}
