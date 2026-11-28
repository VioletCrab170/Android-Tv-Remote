package com.minimal.tvremote.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** A TV on the network. [fingerprint] is set once the TV has been paired. */
data class TvDevice(
    val name: String,
    val host: String,
    val fingerprint: String? = null,
) {
    val isPaired: Boolean get() = fingerprint != null
}

enum class InputMode { DPAD, TOUCHPAD }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How colourful the generated palette is. */
enum class ColorStyle { TONAL, VIBRANT, MUTED }

/** Shape of the hero keys (D-pad OK and play). Names match Material shapes. */
enum class KeyShape { COOKIE12, COOKIE9, SUNNY, CLOVER, FLOWER, GEM, PUFFY, CIRCLE }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** True = take colours from the wallpaper (Android 12+), ignoring [palette]. */
    val dynamicColor: Boolean = false,
    /** A preset id from Palette.presets, or "custom" to use [customHue]. */
    val palette: String = "blue",
    val customHue: Float = 210f,
    val colorStyle: ColorStyle = ColorStyle.TONAL,
    val keyShape: KeyShape = KeyShape.COOKIE12,
    val pureBlack: Boolean = false,
    val haptics: Boolean = true,
    val keepScreenOn: Boolean = false,
    val volumeKeys: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "remote")

class DeviceStore(context: Context) {
    private val store = context.applicationContext.dataStore

    val devices: Flow<List<TvDevice>> = store.data.map { decode(it[DEVICES]) }
    val lastHost: Flow<String?> = store.data.map { it[LAST_HOST] }
    val inputMode: Flow<InputMode> = store.data.map { prefs ->
        prefs[INPUT_MODE]?.let { runCatching { InputMode.valueOf(it) }.getOrNull() } ?: InputMode.DPAD
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            theme = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = p[DYNAMIC] ?: false,
            palette = p[PALETTE] ?: "blue",
            customHue = p[CUSTOM_HUE] ?: 210f,
            colorStyle = p[COLOR_STYLE]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() } ?: ColorStyle.TONAL,
            keyShape = p[KEY_SHAPE]?.let { runCatching { KeyShape.valueOf(it) }.getOrNull() } ?: KeyShape.COOKIE12,
            pureBlack = p[PURE_BLACK] ?: false,
            haptics = p[HAPTICS] ?: true,
            keepScreenOn = p[KEEP_ON] ?: false,
            volumeKeys = p[VOLUME_KEYS] ?: true,
        )
    }

    suspend fun saveSettings(s: AppSettings) = store.edit { p ->
        p[THEME] = s.theme.name
        p[DYNAMIC] = s.dynamicColor
        p[PALETTE] = s.palette
        p[CUSTOM_HUE] = s.customHue
        p[COLOR_STYLE] = s.colorStyle.name
        p[KEY_SHAPE] = s.keyShape.name
        p[PURE_BLACK] = s.pureBlack
        p[HAPTICS] = s.haptics
        p[KEEP_ON] = s.keepScreenOn
        p[VOLUME_KEYS] = s.volumeKeys
    }

    suspend fun save(device: TvDevice) = store.edit { prefs ->
        val list = decode(prefs[DEVICES]).filterNot { it.host == device.host } + device
        prefs[DEVICES] = encode(list)
        prefs[LAST_HOST] = device.host
    }

    suspend fun forget(host: String) = store.edit { prefs ->
        prefs[DEVICES] = encode(decode(prefs[DEVICES]).filterNot { it.host == host })
        if (prefs[LAST_HOST] == host) prefs.remove(LAST_HOST)
    }

    suspend fun setLastHost(host: String) = store.edit { it[LAST_HOST] = host }

    suspend fun setInputMode(mode: InputMode) = store.edit { it[INPUT_MODE] = mode.name }

    private fun encode(list: List<TvDevice>): String = JSONArray().apply {
        list.forEach { d ->
            put(JSONObject().put("name", d.name).put("host", d.host).put("fingerprint", d.fingerprint))
        }
    }.toString()

    private fun decode(raw: String?): List<TvDevice> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                TvDevice(
                    name = o.getString("name"),
                    host = o.getString("host"),
                    fingerprint = o.optString("fingerprint").takeIf { it.isNotBlank() && it != "null" },
                )
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        val DEVICES = stringPreferencesKey("devices")
        val LAST_HOST = stringPreferencesKey("last_host")
        val INPUT_MODE = stringPreferencesKey("input_mode")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val HAPTICS = booleanPreferencesKey("haptics")
        val KEEP_ON = booleanPreferencesKey("keep_screen_on")
        val VOLUME_KEYS = booleanPreferencesKey("volume_keys")
        val PALETTE = stringPreferencesKey("palette")
        val CUSTOM_HUE = floatPreferencesKey("custom_hue")
        val COLOR_STYLE = stringPreferencesKey("color_style")
        val KEY_SHAPE = stringPreferencesKey("key_shape")
    }
}
