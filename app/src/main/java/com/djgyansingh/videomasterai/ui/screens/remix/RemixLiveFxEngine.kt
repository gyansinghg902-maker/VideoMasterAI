
package com.djgyansingh.videomasterai.ui.screens.remix

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer

/**
 * Real-time audio effects for one ExoPlayer deck.
 *
 * Pass the actual audioSessionId from that deck's ExoPlayer.
 * Create a separate instance for Deck A and Deck B.
 */
class RemixLiveFxEngine(
    audioSessionId: Int
) {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null
    private var virtualizer: Virtualizer? = null

    private var released = false

    val isAvailable: Boolean
        get() = !released &&
            (equalizer != null ||
             bassBoost != null ||
             loudnessEnhancer != null ||
             reverb != null ||
             virtualizer != null)

    init {
        require(audioSessionId > 0) {
            "A valid ExoPlayer audioSessionId is required."
        }

        try {
            equalizer = Equalizer(0, audioSessionId)
            bassBoost = BassBoost(0, audioSessionId)
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            reverb = PresetReverb(0, audioSessionId)
            virtualizer = Virtualizer(0, audioSessionId)
        } catch (_: Exception) {
            release()
        }
    }

    /** Bass level: 0..100 */
    fun setBass(level: Int) {
        if (released) return

        safely {
            val effect = bassBoost ?: return@safely
            if (!effect.getStrengthSupported()) return@safely

            effect.setStrength(level.coerceIn(0, 100) * 10)
            effect.enabled = level > 0
        }
    }

    /** Treble level: 0..100 */
    fun setTreble(level: Int) {
        if (released) return

        safely {
            val effect = equalizer ?: return@safely
            val bandCount = effect.numberOfBands.toInt()
            if (bandCount <= 0) return@safely

            val range = effect.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()

            val band = (bandCount - 1).toShort()
            val normalized = level.coerceIn(0, 100) - 50

            val target = (
                normalized * maxLevel / 50
            ).coerceIn(minLevel, maxLevel).toShort()

            effect.setBandLevel(band, target)
            effect.enabled = level != 50
        }
    }

    /** Loudness level: 0..100 */
    fun setLoudness(level: Int) {
        if (released) return

        safely {
            val effect = loudnessEnhancer ?: return@safely
            val value = level.coerceIn(0, 100)

            effect.setTargetGain(value * 50)
            effect.enabled = value > 0
        }
    }

    /** Reverb level: 0..100 */
    fun setReverb(level: Int) {
        if (released) return

        safely {
            val effect = reverb ?: return@safely
            val value = level.coerceIn(0, 100)

            effect.setPreset(
                when {
                    value < 20 -> PresetReverb.PRESET_NONE
                    value < 45 -> PresetReverb.PRESET_SMALLROOM
                    value < 70 -> PresetReverb.PRESET_MEDIUMROOM
                    else -> PresetReverb.PRESET_LARGEHALL
                }
            )

            effect.enabled = value > 0
        }
    }

    /** Stereo widening: 0..100 */
    fun setVirtualizer(level: Int) {
        if (released) return

        safely {
            val effect = virtualizer ?: return@safely
            if (!effect.getStrengthSupported()) return@safely

            val value = level.coerceIn(0, 100)
            effect.setStrength((value * 10).toShort())
            effect.enabled = value > 0
        }
    }

    /** Enable or disable all supported effects. */
    fun setEnabled(enabled: Boolean) {
        if (released) return

        safely { equalizer?.enabled = enabled }
        safely { bassBoost?.enabled = enabled }
        safely { loudnessEnhancer?.enabled = enabled }
        safely { reverb?.enabled = enabled }
        safely { virtualizer?.enabled = enabled }
    }

    /** Release every Android AudioEffect instance. */
    fun release() {
        if (released) return
        released = true

        safely { equalizer?.release() }
        safely { bassBoost?.release() }
        safely { loudnessEnhancer?.release() }
        safely { reverb?.release() }
        safely { virtualizer?.release() }

        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        reverb = null
        virtualizer = null
    }

    private inline fun safely(action: () -> Unit) {
        try {
            action()
        } catch (_: Exception) {
            // AudioEffect support differs between Android devices.
        }
    }
}
