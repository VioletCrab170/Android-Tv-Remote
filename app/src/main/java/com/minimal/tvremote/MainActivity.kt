package com.minimal.tvremote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.ads.AdBanner
import com.minimal.tvremote.ads.AdsConsent
import com.minimal.tvremote.ui.screens.DeviceScreen
import com.minimal.tvremote.ui.screens.PairingDialog
import com.minimal.tvremote.ui.screens.RemoteScreen
import com.minimal.tvremote.ui.theme.TvRemoteTheme

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AdsConsent.gather(this)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val view = LocalView.current
            DisposableEffect(settings.keepScreenOn) {
                view.keepScreenOn = settings.keepScreenOn
                onDispose { view.keepScreenOn = false }
            }
            TvRemoteTheme(settings) {
                AppRoot(vm, onPrivacyOptions = { AdsConsent.showPrivacyOptions(this) })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        vm.onBackground()
        super.onStop()
    }

    // The phone's own volume buttons control the TV while connected.
    private val volumeKeysActive get() = vm.isConnected && vm.settings.value.volumeKeys

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (volumeKeysActive && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            vm.press(keyCode)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (volumeKeysActive && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

/**
 * Content and ad live in separate slots of one column: the content gets the
 * remaining height (weight 1) and the banner its own reserved strip, so no
 * control can ever be drawn underneath the ad.
 */
@Composable
private fun AppRoot(vm: RemoteViewModel, onPrivacyOptions: () -> Unit) {
    val ready by vm.ready.collectAsStateWithLifecycle()
    val current by vm.current.collectAsStateWithLifecycle()
    val privacyRequired by AdsConsent.privacyOptionsRequired.collectAsStateWithLifecycle()

    val motion = MaterialTheme.motionScheme
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (ready) {
                    AnimatedContent(
                        targetState = current == null,
                        transitionSpec = {
                            (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.slowSpatialSpec()) { it / 8 } +
                                scaleIn(motion.slowSpatialSpec(), initialScale = 0.94f)) togetherWith fadeOut(motion.fastEffectsSpec())
                        },
                        label = "screen",
                    ) { showDevices ->
                        if (showDevices) {
                            DeviceScreen(vm)
                        } else {
                            RemoteScreen(vm, privacyRequired, onPrivacyOptions)
                        }
                    }
                }
            }
            AdBanner()
        }
        PairingDialog(vm)
    }
}
