package com.minimal.tvremote.ads

import android.app.Activity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Pro edition: no ads, no ad SDKs and no consent form. Same API as the free
 * edition's version so shared code compiles unchanged.
 */
object AdsConsent {
    val canRequestAds: StateFlow<Boolean> = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = MutableStateFlow(false)

    fun gather(activity: Activity) = Unit

    fun showPrivacyOptions(activity: Activity) = Unit
}

/** No banner: the remote gets the full height, only clearing the navigation bar. */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxWidth().navigationBarsPadding())
}
