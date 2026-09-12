package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import com.example.data.model.SimpleEqualizerPreset

class PlayerAudioEffects {
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null
    private var equalizer: Equalizer? = null
    private var currentSessionId: Int = 0

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        release()
        currentSessionId = audioSessionId

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                enabled = true
            }
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "LoudnessEnhancer not supported on this device/session: ${e.message}")
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = true
            }
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "BassBoost not supported: ${e.message}")
        }

        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = true
            }
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "Equalizer not supported: ${e.message}")
        }
    }

    /**
     * Boost volume above 100%.
     * boostPercent: 0 to 100, where 100 means +100% boost (total 200% volume).
     * Maps to 0 mB - 2000 mB gain.
     */
    fun setVolumeBoost(boostPercent: Int) {
        val clamped = boostPercent.coerceIn(0, 100)
        val targetGainMB = (clamped * 20) // up to +2000 mB (~20dB boost)
        try {
            loudnessEnhancer?.setTargetGain(targetGainMB)
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "Error setting volume boost: ${e.message}")
        }
    }

    /**
     * Bass boost strength: 0 to 100 percent.
     * Maps to 0 - 1000 strength.
     */
    fun setBassBoost(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        try {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength((clamped * 10).toShort())
                }
            }
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "Error setting bass boost: ${e.message}")
        }
    }

    /**
     * Applies simple equalizer preset.
     */
    fun setPreset(preset: SimpleEqualizerPreset) {
        val eq = equalizer ?: return
        try {
            val numBands = eq.numberOfBands
            if (numBands <= 0) return

            val minLevel = eq.bandLevelRange[0]
            val maxLevel = eq.bandLevelRange[1]
            val midLevel = 0.toShort()

            when (preset) {
                SimpleEqualizerPreset.NORMAL -> {
                    for (i in 0 until numBands) {
                        eq.setBandLevel(i.toShort(), midLevel)
                    }
                }
                SimpleEqualizerPreset.CINEMA -> {
                    // Enhanced bass and treble for cinematic sound
                    for (i in 0 until numBands) {
                        val level = when (i) {
                            0 -> (maxLevel * 0.6f).toInt().toShort()
                            numBands - 1 -> (maxLevel * 0.5f).toInt().toShort()
                            else -> (maxLevel * 0.15f).toInt().toShort()
                        }
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
                SimpleEqualizerPreset.BASS_BOOST -> {
                    for (i in 0 until numBands) {
                        val level = if (i <= 1) (maxLevel * 0.8f).toInt().toShort() else midLevel
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
                SimpleEqualizerPreset.VOCAL -> {
                    // Focus on dialogue / human speech (mid frequencies)
                    val midBand = (numBands / 2).toShort()
                    for (i in 0 until numBands) {
                        val level = if (i == midBand.toInt() || i == midBand.toInt() - 1) {
                            (maxLevel * 0.7f).toInt().toShort()
                        } else {
                            (minLevel * 0.2f).toInt().toShort()
                        }
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
                SimpleEqualizerPreset.POP -> {
                    for (i in 0 until numBands) {
                        val level = if (i in 1..2) (maxLevel * 0.4f).toInt().toShort() else midLevel
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
                SimpleEqualizerPreset.ROCK -> {
                    for (i in 0 until numBands) {
                        val level = if (i == 0 || i == numBands - 1) {
                            (maxLevel * 0.7f).toInt().toShort()
                        } else {
                            (minLevel * 0.1f).toInt().toShort()
                        }
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
            }
        } catch (e: Throwable) {
            Log.w("PlayerAudioEffects", "Error setting equalizer preset: ${e.message}")
        }
    }

    fun release() {
        try {
            loudnessEnhancer?.release()
        } catch (_: Throwable) {}
        try {
            bassBoost?.release()
        } catch (_: Throwable) {}
        try {
            equalizer?.release()
        } catch (_: Throwable) {}
        loudnessEnhancer = null
        bassBoost = null
        equalizer = null
        currentSessionId = 0
    }
}
