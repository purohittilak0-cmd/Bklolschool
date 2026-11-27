package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ControlMode
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "school_life_rp_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val SHADOWS_ENABLED = booleanPreferencesKey("shadows_enabled")
        val REDUCED_EFFECTS = booleanPreferencesKey("reduced_effects")
        val LOW_POLY_MODE = booleanPreferencesKey("low_poly_mode")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val MUTED = booleanPreferencesKey("muted")
        val CAMERA_SENSITIVITY = floatPreferencesKey("camera_sensitivity")
        val CAMERA_DISTANCE = floatPreferencesKey("camera_distance")
        val INVERT_CAMERA_Y = booleanPreferencesKey("invert_camera_y")
        val CONTROL_MODE = stringPreferencesKey("control_mode")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val SHOW_CHAT = booleanPreferencesKey("show_chat")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")
        val SERVER_URL = stringPreferencesKey("server_url")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { prefs ->
        GameSettings(
            graphicsQuality = prefs[Keys.GRAPHICS_QUALITY]
                ?.let { runCatching { GraphicsQuality.valueOf(it) }.getOrNull() }
                ?: GraphicsQuality.MEDIUM,
            shadowsEnabled = prefs[Keys.SHADOWS_ENABLED] ?: true,
            reducedEffects = prefs[Keys.REDUCED_EFFECTS] ?: false,
            lowPolyMode = prefs[Keys.LOW_POLY_MODE] ?: false,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.55f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.80f,
            ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.45f,
            muted = prefs[Keys.MUTED] ?: false,
            cameraSensitivity = prefs[Keys.CAMERA_SENSITIVITY] ?: 1.0f,
            cameraDistance = prefs[Keys.CAMERA_DISTANCE] ?: 7.5f,
            invertCameraY = prefs[Keys.INVERT_CAMERA_Y] ?: false,
            controlMode = prefs[Keys.CONTROL_MODE]
                ?.let { runCatching { ControlMode.valueOf(it) }.getOrNull() }
                ?: ControlMode.AUTO,
            hudScale = prefs[Keys.HUD_SCALE] ?: 1.0f,
            showChat = prefs[Keys.SHOW_CHAT] ?: true,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: true,
            serverUrl = prefs[Keys.SERVER_URL] ?: "ws://10.0.2.2:3001"
        )
    }

    suspend fun saveSettings(settings: GameSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GRAPHICS_QUALITY] = settings.graphicsQuality.name
            prefs[Keys.SHADOWS_ENABLED] = settings.shadowsEnabled
            prefs[Keys.REDUCED_EFFECTS] = settings.reducedEffects
            prefs[Keys.LOW_POLY_MODE] = settings.lowPolyMode
            prefs[Keys.MUSIC_VOLUME] = settings.musicVolume
            prefs[Keys.SFX_VOLUME] = settings.sfxVolume
            prefs[Keys.AMBIENT_VOLUME] = settings.ambientVolume
            prefs[Keys.MUTED] = settings.muted
            prefs[Keys.CAMERA_SENSITIVITY] = settings.cameraSensitivity
            prefs[Keys.CAMERA_DISTANCE] = settings.cameraDistance
            prefs[Keys.INVERT_CAMERA_Y] = settings.invertCameraY
            prefs[Keys.CONTROL_MODE] = settings.controlMode.name
            prefs[Keys.HUD_SCALE] = settings.hudScale
            prefs[Keys.SHOW_CHAT] = settings.showChat
            prefs[Keys.SHOW_MINIMAP] = settings.showMinimap
            prefs[Keys.SERVER_URL] = settings.serverUrl
        }
    }
}
