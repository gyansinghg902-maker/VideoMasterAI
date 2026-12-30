
package com.djgyansingh.videomasterai.ui.screens.remix

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer

class RemixLiveFxEngine(
    private val audioSessionId: Int
) {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null

    var isInitialized: Boolean = false
        private set

    init {
        initialize()
    }

    private fun initialize() {
        if (audioSessionId <= 0) return

        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = true
            }

            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = true
            }

            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = true
            }

            reverb = PresetReverb(0, audioSessionId).apply {
                enabled = false
            }

            isInitialized = true

        } catch (e: Exception) {
            release()
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
            virtualizer?.enabled = enabled
        }
    }

    fun setBass(amount: Int) {
        runCatching {
            bassBoost?.let { effect ->
                val value = amount.coerceIn(0, 1000)
                effect.setStrength(value.toShort())
            }
        }
    }

    fun setVirtualizer(amount: Int) {
        runCatching {
            virtualizer?.let { effect ->
                effect.setStrength(
                    amount.coerceIn(0, 1000).toShort()
                )
            }
        }
    }

    fun setReverbEnabled(enabled: Boolean) {
        runCatching {
            reverb?.enabled = enabled
        }
    }

    fun setReverbPreset(preset: Short) {
        runCatching {
            reverb?.let { effect ->
                val safePreset = preset.coerceIn(
                    PresetReverb.PRESET_NONE,
                    PresetReverb.PRESET_PLATE
                )
                effect.preset = safePreset
            }
        }
    }

    fun setEqualizerBand(
        band: Short,
        level: Short
    ) {
        runCatching {
            equalizer?.let { effect ->
                val range = effect.bandLevelRange
                val safeLevel = level.coerceIn(
                    range[0],
                    range[1]
                )

                if (band in 0 until effect.numberOfBands) {
                    effect.setBandLevel(band, safeLevel)
                }
            }
        }
    }

    fun getEqualizerBandCount(): Int {
        return runCatching {
            equalizer?.numberOfBands?.toInt() ?: 0
        }.getOrDefault(0)
    }

    fun getEqualizerBandLevelRange(): Pair<Short, Short> {
        return runCatching {
            val range = equalizer?.bandLevelRange
            if (range != null && range.size >= 2) {
                Pair(range[0], range[1])
            } else {
                Pair(0, 0)
            }
        }.getOrDefault(Pair(0, 0))
    }

    fun getCenterFrequency(band: Short): Int {
        return runCatching {
            equalizer?.getCenterFreq(band)?.div(1000) ?: 0
        }.getOrDefault(0)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { reverb?.release() }

        equalizer = null
        bassBoost = null
        virtualizer = null
        reverb = null

        isInitialized = false
    }
}
