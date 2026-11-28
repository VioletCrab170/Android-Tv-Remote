package com.minimal.tvremote

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minimal.tvremote.data.AppSettings
import com.minimal.tvremote.data.DeviceStore
import com.minimal.tvremote.data.InputMode
import com.minimal.tvremote.data.TvDevice
import com.minimal.tvremote.net.CertManager
import com.minimal.tvremote.net.ConnectionState
import com.minimal.tvremote.net.InvalidCodeException
import com.minimal.tvremote.net.KeyDirection
import com.minimal.tvremote.net.PairingClient
import com.minimal.tvremote.net.RemoteClient
import com.minimal.tvremote.net.TvDiscovery
import com.minimal.tvremote.voice.VoiceResult
import com.minimal.tvremote.voice.VoiceSession
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PairingUi {
    data object Idle : PairingUi
    data class Connecting(val device: TvDevice) : PairingUi
    data class AwaitingCode(
        val device: TvDevice,
        val verifying: Boolean = false,
        val error: String? = null,
        val errorCount: Int = 0,
    ) : PairingUi
    data class Failed(val device: TvDevice, val message: String) : PairingUi
}

enum class VoiceState { IDLE, STARTING, LISTENING }

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    private val certs = CertManager(app)
    private val remote = RemoteClient(certs, app.packageName)
    private val pairing = PairingClient(certs)
    private val discovery = TvDiscovery(app)
    private val store = DeviceStore(app)

    val connection: StateFlow<ConnectionState> = remote.state
    val volume = remote.volume
    val tvOn = remote.tvOn
    val keyboardRequests = remote.keyboardRequests
    val discovered = discovery.devices
    val searching = discovery.searching

    val savedDevices: StateFlow<List<TvDevice>> =
        store.devices.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<AppSettings> =
        store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val supportsVoice = remote.supportsVoice
    /** Friendly name of the app in front on the TV, when the TV shares it. */
    val currentApp: StateFlow<String?> = remote.currentApp
        .map { it?.let(::friendlyAppName) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()
    private val _voiceLevel = MutableStateFlow(0f)
    val voiceLevel: StateFlow<Float> = _voiceLevel.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** One-off messages for a snackbar. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()
    private var voiceSession: VoiceSession? = null
    private var voiceJob: Job? = null

    val inputMode: StateFlow<InputMode> =
        store.inputMode.stateIn(viewModelScope, SharingStarted.Eagerly, InputMode.DPAD)

    private val _current = MutableStateFlow<TvDevice?>(null)
    val current: StateFlow<TvDevice?> = _current.asStateFlow()

    private val _pairing = MutableStateFlow<PairingUi>(PairingUi.Idle)
    val pairingUi: StateFlow<PairingUi> = _pairing.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private var foreground = false
    private var retryJob: Job? = null
    private var retries = 0

    private val clientName = "TV Remote (${Build.MODEL})"

    init {
        viewModelScope.launch {
            val saved = store.devices.first()
            val last = store.lastHost.first()
            _current.value = saved.firstOrNull { it.host == last } ?: saved.firstOrNull()
            _ready.value = true
            if (foreground) _current.value?.let(::connectTo)
        }
        viewModelScope.launch {
            remote.state.collect { state ->
                when (state) {
                    ConnectionState.Connected -> retries = 0
                    ConnectionState.NeedsPairing -> _current.value?.let { startPairing(it) }
                    is ConnectionState.Failed -> scheduleRetry()
                    else -> Unit
                }
            }
        }
    }

    // --- lifecycle -----------------------------------------------------------

    fun onForeground() {
        foreground = true
        if (!_ready.value) return
        val device = _current.value ?: return
        if (connection.value is ConnectionState.Idle || connection.value is ConnectionState.Failed) {
            retries = 0
            connectTo(device)
        }
    }

    fun onBackground() {
        foreground = false
        stopVoice()
        retryJob?.cancel()
        if (_pairing.value is PairingUi.Idle) remote.disconnect()
    }

    // --- devices -------------------------------------------------------------

    fun startDiscovery() = discovery.start()
    fun stopDiscovery() = discovery.stop()

    fun selectDevice(device: TvDevice) {
        val saved = savedDevices.value.firstOrNull { it.host == device.host }
        if (saved?.isPaired == true) {
            _current.value = saved
            viewModelScope.launch { store.setLastHost(saved.host) }
            retries = 0
            connectTo(saved)
        } else {
            startPairing(device)
        }
    }

    fun addManual(host: String, name: String) =
        selectDevice(TvDevice(name = name.ifBlank { host }, host = host.trim()))

    fun forget(device: TvDevice) {
        viewModelScope.launch { store.forget(device.host) }
        if (_current.value?.host == device.host) {
            remote.disconnect()
            _current.value = null
        }
    }

    fun retry() {
        retries = 0
        _current.value?.let(::connectTo)
    }

    fun repair() {
        _current.value?.let(::startPairing)
    }

    private fun connectTo(device: TvDevice) {
        retryJob?.cancel()
        val fingerprint = device.fingerprint ?: return startPairing(device)
        remote.connect(device.host, fingerprint)
    }

    private fun scheduleRetry() {
        if (!foreground || retries >= MAX_RETRIES) return
        val device = _current.value ?: return
        retryJob?.cancel()
        retryJob = viewModelScope.launch {
            delay(1_000L * (1 shl retries).coerceAtMost(8))
            retries++
            connectTo(device)
        }
    }

    // --- pairing -------------------------------------------------------------

    fun startPairing(device: TvDevice) {
        retryJob?.cancel()
        remote.disconnect()
        _pairing.value = PairingUi.Connecting(device)
        viewModelScope.launch {
            try {
                pairing.begin(device.host, clientName)
                _pairing.value = PairingUi.AwaitingCode(device)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_pairing.value != PairingUi.Connecting(device)) return@launch // cancelled
                _pairing.value = PairingUi.Failed(device, "Couldn't reach ${device.name}. Check that it's on and on the same Wi-Fi.")
            }
        }
    }

    fun submitCode(code: String) {
        val state = _pairing.value as? PairingUi.AwaitingCode ?: return
        if (state.verifying) return
        _pairing.value = state.copy(verifying = true, error = null)
        viewModelScope.launch {
            try {
                val fingerprint = pairing.finish(code)
                val device = state.device.copy(fingerprint = fingerprint)
                store.save(device)
                _current.value = device
                _pairing.value = PairingUi.Idle
                retries = 0
                connectTo(device)
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidCodeException) {
                if (_pairing.value !is PairingUi.AwaitingCode) return@launch
                _pairing.value = state.copy(
                    verifying = false,
                    error = "That code doesn't match. Check the TV and try again.",
                    errorCount = state.errorCount + 1,
                )
            } catch (e: Exception) {
                if (_pairing.value !is PairingUi.AwaitingCode) return@launch
                _pairing.value = PairingUi.Failed(state.device, "Pairing was interrupted. Try again.")
            }
        }
    }

    fun cancelPairing() {
        pairing.close()
        _pairing.value = PairingUi.Idle
    }

    // --- control ---------------------------------------------------------------

    fun press(keyCode: Int) = remote.sendKey(keyCode, KeyDirection.SHORT)
    fun longPress(keyCode: Int, start: Boolean) =
        remote.sendKey(keyCode, if (start) KeyDirection.START_LONG else KeyDirection.END_LONG)
    fun sendText(text: String) = remote.sendText(text)
    fun launchApp(link: String) = remote.launchApp(link)
    val isConnected: Boolean get() = connection.value == ConnectionState.Connected

    // --- voice ---------------------------------------------------------------

    fun startVoice() {
        if (voiceJob?.isActive == true) return
        if (!isConnected) {
            _messages.tryEmit("Connect to your TV first")
            return
        }
        _voiceState.value = VoiceState.STARTING
        val dump = if (BuildConfig.DEBUG) java.io.File(getApplication<Application>().cacheDir, "last_voice.wav") else null
        val session = VoiceSession(remote, dump) { level ->
            _voiceLevel.value = level
            if (_voiceState.value == VoiceState.STARTING && level >= 0f) _voiceState.value = VoiceState.LISTENING
        }
        voiceSession = session
        voiceJob = viewModelScope.launch {
            val result = try {
                session.run()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                VoiceResult.MicUnavailable
            }
            when (result) {
                VoiceResult.Unsupported -> _messages.tryEmit("This TV didn't accept voice from the app, so search is open. Use the keyboard to type.")
                VoiceResult.MicUnavailable -> _messages.tryEmit("Couldn't use the microphone")
                VoiceResult.Sent -> Unit
            }
            _voiceState.value = VoiceState.IDLE
            _voiceLevel.value = 0f
            voiceSession = null
        }
    }

    fun stopVoice() {
        voiceSession?.stop()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(settings.value)
        viewModelScope.launch(Dispatchers.IO) { store.saveSettings(next) }
    }

    fun setInputMode(mode: InputMode) {
        viewModelScope.launch(Dispatchers.IO) { store.setInputMode(mode) }
    }

    override fun onCleared() {
        discovery.stop()
        pairing.close()
        remote.close()
    }

    private companion object {
        const val MAX_RETRIES = 5

        val knownApps = mapOf(
            "com.google.android.youtube.tv" to "YouTube",
            "com.google.android.youtube.tvmusic" to "YouTube Music",
            "com.google.android.youtube.tvkids" to "YouTube Kids",
            "com.netflix.ninja" to "Netflix",
            "com.amazon.amazonvideo.livingroom" to "Prime Video",
            "com.disney.disneyplus" to "Disney+",
            "com.spotify.tv.android" to "Spotify",
            "com.google.android.apps.tv.launcherx" to "Home",
            "com.google.android.tvlauncher" to "Home",
            "com.google.android.leanbacklauncher" to "Home",
            "com.android.tv.settings" to "Settings",
            "com.google.android.katniss" to "Search",
            "com.plexapp.android" to "Plex",
            "com.hulu.livingroomplus" to "Hulu",
            "com.wbd.stream" to "Max",
            "tv.twitch.android.app" to "Twitch",
        )

        fun friendlyAppName(pkg: String): String =
            knownApps[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
