package com.djgyansingh.videomasterai.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.IOException

private val Context.videoMasterDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "video_master_ai_settings")

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.videoMasterDataStore

    private object Keys {
        val AUTO_RIPPLE = booleanPreferencesKey("editor_auto_ripple")
        val SUB_TRACK_EXTENSION = booleanPreferencesKey("editor_sub_track_extension")
        val TRACK_LINKAGE = booleanPreferencesKey("editor_track_linkage")
        val OBJECT_SNAPPING = booleanPreferencesKey("editor_object_snapping")
        val PREVIEW_FPS = intPreferencesKey("editor_preview_fps")
        val OVERLAY_TRACK_HEIGHT = stringPreferencesKey("editor_overlay_track_height")
        val SHOW_AUDIO_TRACK = booleanPreferencesKey("editor_show_audio_track")
        val SHOW_TEXT_TRACK = booleanPreferencesKey("editor_show_text_track")
        val SHOW_OVERLAY_TRACK = booleanPreferencesKey("editor_show_overlay_track")

        val RESOLUTION_WIDTH = intPreferencesKey("export_resolution_width")
        val RESOLUTION_HEIGHT = intPreferencesKey("export_resolution_height")
        val EXPORT_FPS = intPreferencesKey("export_fps")
        val BITRATE_MBPS = intPreferencesKey("export_bitrate_mbps")
        val HDR_ENABLED = booleanPreferencesKey("export_hdr_enabled")
        val AUDIO_SAMPLE_RATE_HZ = intPreferencesKey("export_audio_sample_rate_hz")
        val AUDIO_BITRATE_KBPS = intPreferencesKey("export_audio_bitrate_kbps")
    }

    private val defaultSettings = VideoMasterSettings()

    val settingsFlow: Flow<VideoMasterSettings> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                val height = prefs[Keys.OVERLAY_TRACK_HEIGHT]
                    ?.let {
                        runCatching {
                            OverlayTrackHeight.valueOf(it)
                        }.getOrNull()
                    } ?: defaultSettings.editor.overlayTrackHeight

                VideoMasterSettings(
                    editor = EditorSettings(
                        autoRipple = prefs[Keys.AUTO_RIPPLE]
                            ?: defaultSettings.editor.autoRipple,
                        subTrackExtension = prefs[Keys.SUB_TRACK_EXTENSION]
                            ?: defaultSettings.editor.subTrackExtension,
                        trackLinkage = prefs[Keys.TRACK_LINKAGE]
                            ?: defaultSettings.editor.trackLinkage,
                        objectSnapping = prefs[Keys.OBJECT_SNAPPING]
                            ?: defaultSettings.editor.objectSnapping,
                        previewFps = prefs[Keys.PREVIEW_FPS]
                            ?: defaultSettings.editor.previewFps,
                        overlayTrackHeight = height,
                        showAudioTrack = prefs[Keys.SHOW_AUDIO_TRACK]
                            ?: defaultSettings.editor.showAudioTrack,
                        showTextTrack = prefs[Keys.SHOW_TEXT_TRACK]
                            ?: defaultSettings.editor.showTextTrack,
                        showOverlayTrack = prefs[Keys.SHOW_OVERLAY_TRACK]
                            ?: defaultSettings.editor.showOverlayTrack
                    ),
                    export = ExportSettings(
                        resolutionWidth = prefs[Keys.RESOLUTION_WIDTH]
                            ?: defaultSettings.export.resolutionWidth,
                        resolutionHeight = prefs[Keys.RESOLUTION_HEIGHT]
                            ?: defaultSettings.export.resolutionHeight,
                        fps = prefs[Keys.EXPORT_FPS]
                            ?: defaultSettings.export.fps,
                        bitrateMbps = prefs[Keys.BITRATE_MBPS]
                            ?: defaultSettings.export.bitrateMbps,
                        hdrEnabled = prefs[Keys.HDR_ENABLED]
                            ?: defaultSettings.export.hdrEnabled,
                        audioSampleRateHz = prefs[Keys.AUDIO_SAMPLE_RATE_HZ]
                            ?: defaultSettings.export.audioSampleRateHz,
                        audioBitrateKbps = prefs[Keys.AUDIO_BITRATE_KBPS]
                            ?: defaultSettings.export.audioBitrateKbps
                    )
                )
            }
            .distinctUntilChanged()

    suspend fun setAutoRipple(enabled: Boolean) {
        dataStore.edit {
            it[Keys.AUTO_RIPPLE] = enabled
        }
    }

    suspend fun setSubTrackExtension(enabled: Boolean) {
        dataStore.edit {
            it[Keys.SUB_TRACK_EXTENSION] = enabled
        }
    }

    suspend fun setTrackLinkage(enabled: Boolean) {
        dataStore.edit {
            it[Keys.TRACK_LINKAGE] = enabled
        }
    }

    suspend fun setObjectSnapping(enabled: Boolean) {
        dataStore.edit {
            it[Keys.OBJECT_SNAPPING] = enabled
        }
    }

    suspend fun setPreviewFps(fps: Int) {
        require(fps in 1..120)
        dataStore.edit {
            it[Keys.PREVIEW_FPS] = fps
        }
    }

    suspend fun setOverlayTrackHeight(height: OverlayTrackHeight) {
        dataStore.edit {
            it[Keys.OVERLAY_TRACK_HEIGHT] = height.name
        }
    }

    suspend fun setShowAudioTrack(show: Boolean) {
        dataStore.edit {
            it[Keys.SHOW_AUDIO_TRACK] = show
        }
    }

    suspend fun setShowTextTrack(show: Boolean) {
        dataStore.edit {
            it[Keys.SHOW_TEXT_TRACK] = show
        }
    }

    suspend fun setShowOverlayTrack(show: Boolean) {
        dataStore.edit {
            it[Keys.SHOW_OVERLAY_TRACK] = show
        }
    }

    suspend fun setExportResolution(width: Int, height: Int) {
        require(isSupportedResolution(width, height)) { "Unsupported export resolution: ${width}x${height}" }
        dataStore.edit {
            it[Keys.RESOLUTION_WIDTH] = width
            it[Keys.RESOLUTION_HEIGHT] = height
        }
    }

    suspend fun setExportFps(fps: Int) {
        require(fps in 1..120)
        dataStore.edit {
            it[Keys.EXPORT_FPS] = fps
        }
    }

    suspend fun setExportBitrate(bitrateMbps: Int) {
        require(bitrateMbps in 1..100)
        dataStore.edit {
            it[Keys.BITRATE_MBPS] = bitrateMbps
        }
    }

    suspend fun setHdrEnabled(enabled: Boolean) {
        dataStore.edit {
            it[Keys.HDR_ENABLED] = enabled
        }
    }

    suspend fun setAudioSampleRate(sampleRateHz: Int) {
        require(sampleRateHz in setOf(8000, 16000, 22050, 24000, 32000, 44100, 48000, 88200, 96000, 176400, 192000))
        dataStore.edit {
            it[Keys.AUDIO_SAMPLE_RATE_HZ] = sampleRateHz
        }
    }

    suspend fun setAudioBitrate(bitrateKbps: Int) {
        require(bitrateKbps in setOf(64, 96, 128, 160, 192, 224, 256, 320, 384, 512))
        dataStore.edit {
            it[Keys.AUDIO_BITRATE_KBPS] = bitrateKbps
        }
    }

    /** Saves all editor and export preferences atomically. */
    suspend fun save(settings: VideoMasterSettings) {
        require(settings.editor.previewFps in 1..120)
        require(isSupportedResolution(settings.export.resolutionWidth, settings.export.resolutionHeight))
        require(settings.export.fps in 1..120)
        require(settings.export.bitrateMbps in 1..100)
        require(settings.export.audioSampleRateHz in 8000..192000)
        require(settings.export.audioBitrateKbps in 32..512)
        dataStore.edit { p ->
            p[Keys.AUTO_RIPPLE] = settings.editor.autoRipple
            p[Keys.SUB_TRACK_EXTENSION] = settings.editor.subTrackExtension
            p[Keys.TRACK_LINKAGE] = settings.editor.trackLinkage
            p[Keys.OBJECT_SNAPPING] = settings.editor.objectSnapping
            p[Keys.PREVIEW_FPS] = settings.editor.previewFps
            p[Keys.OVERLAY_TRACK_HEIGHT] = settings.editor.overlayTrackHeight.name
            p[Keys.SHOW_AUDIO_TRACK] = settings.editor.showAudioTrack
            p[Keys.SHOW_TEXT_TRACK] = settings.editor.showTextTrack
            p[Keys.SHOW_OVERLAY_TRACK] = settings.editor.showOverlayTrack
            p[Keys.RESOLUTION_WIDTH] = settings.export.resolutionWidth
            p[Keys.RESOLUTION_HEIGHT] = settings.export.resolutionHeight
            p[Keys.EXPORT_FPS] = settings.export.fps
            p[Keys.BITRATE_MBPS] = settings.export.bitrateMbps
            p[Keys.HDR_ENABLED] = settings.export.hdrEnabled
            p[Keys.AUDIO_SAMPLE_RATE_HZ] = settings.export.audioSampleRateHz
            p[Keys.AUDIO_BITRATE_KBPS] = settings.export.audioBitrateKbps
        }
    }

    private fun isSupportedResolution(width: Int, height: Int): Boolean {
        val pair = minOf(width, height) to maxOf(width, height)
        return pair in setOf(480 to 854, 720 to 1280, 1080 to 1920, 1440 to 2560, 2160 to 3840)
    }

    suspend fun resetToDefaults() {
        dataStore.edit {
            it.clear()
        }
    }
}
