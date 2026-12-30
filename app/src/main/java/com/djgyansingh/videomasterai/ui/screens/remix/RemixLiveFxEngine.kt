
package com.djgyansingh.videomasterai.ui.screens.remix

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer

/**
 * DJ Remix Studio - Live FX Engine
 * Separate effects for Deck A and Deck B.
 */
class RemixLiveFxEngine(
    audioSessionId: Int
) {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null
    private var virtualizer: Virtualizer? = null

    @Volatile
    private var released = false

    val isAvailable: Boolean
        get() = !released && (
            equalizer != null ||
            bassBoost != null ||
            loudnessEnhancer != null ||
            reverb != null ||
            virtualizer != null
        )

    init {
        require(audioSessionId > 0) {
            "Valid ExoPlayer audio session required"
        }

        createEffects(audioSessionId)
    }

    private fun createEffects(sessionId: Int) {
        equalizer = createEffect {
            Equalizer(0, sessionId)
        }

        bassBoost = createEffect {
            BassBoost(0, sessionId)
        }

        loudnessEnhancer = createEffect {
            LoudnessEnhancer(sessionId)
        }

        reverb = createEffect {
            PresetReverb(0, sessionId)
        }

        virtualizer = createEffect {
            Virtualizer(0, sessionId)
        }
    }

    private inline fun <T> createEffect(
        factory: () -> T
    ): T? {
        return try {
            factory()
        } catch (_: Exception) {
            null
        } catch (_: LinkageError) {
            null
        }
    }

    /** Bass: 0..100 */
    fun setBass(level: Int) {
        if (released) return

        safely {
            val effect = bassBoost ?: return@safely

            if (!effect.strengthSupported) return@safely

            val value = level.coerceIn(0, 100)

            effect.setStrength((value * 10).toShort())
            effect.enabled = value > 0
        }
    }

    /** Treble: 0..100 */
    fun setTreble(level: Int) {
        if (released) return

        safely {
            val effect = equalizer ?: return@safely

            val bands = effect.numberOfBands.toInt()
            if (bands <= 0) return@safely

            val range = effect.bandLevelRange

            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()

            val normalized =
                level.coerceIn(0, 100) - 50

            val target = (
                normalized * maxLevel / 50
            ).coerceIn(minLevel, maxLevel)

            val band = (bands - 1).toShort()

            effect.setBandLevel(
                band,
                target.toShort()
            )

            effect.enabled = level != 50
        }
    }

    /** Loudness: 0..100 */
    fun setLoudness(level: Int) {
        if (released) return

        safely {
            val effect = loudnessEnhancer ?: return@safely

            val value = level.coerceIn(0, 100)

            effect.setTargetGain(value * 50)
            effect.enabled = value > 0
        }
    }

    /** Reverb: 0..100 */
    fun setReverb(level: Int) {
        if (released) return

        safely {
            val effect = reverb ?: return@safely

            val value = level.coerceIn(0, 100)

            val preset = when {
                value < 20 -> PresetReverb.PRESET_NONE
                value < 45 -> PresetReverb.PRESET_SMALLROOM
                value < 70 -> PresetReverb.PRESET_MEDIUMROOM
                else -> PresetReverb.PRESET_LARGEHALL
            }

            effect.preset = preset
            effect.enabled = value > 0
        }
    }

    /** Stereo widening: 0..100 */
    fun setVirtualizer(level: Int) {
        if (released) return

        safely {
            val effect = virtualizer ?: return@safely

            if (!effect.strengthSupported) return@safely

            val value = level.coerceIn(0, 100)

            effect.setStrength(
                (value * 10).toShort()
            )

            effect.enabled = value > 0
        }
    }

    /** Enable / Disable all effects */
    fun setEnabled(enabled: Boolean) {
        if (released) return

        safely { equalizer?.enabled = enabled }
        safely { bassBoost?.enabled = enabled }
        safely { loudnessEnhancer?.enabled = enabled }
        safely { reverb?.enabled = enabled }
        safely { virtualizer?.enabled = enabled }
    }

    /** Release all audio effects */
    @Synchronized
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

    private inline fun safely(
        action: () -> Unit
    ) {
        try {
            action()
        } catch (_: Exception) {
            // Device audio effect support varies.
        } catch (_: LinkageError) {
            // Unsupported platform implementation.
        }
    }
}
