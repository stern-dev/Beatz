package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.example.data.local.EqPreset
import kotlin.math.abs
import kotlin.math.ln

/**
 * Wraps Android AudioEffect [Equalizer], [BassBoost], [Virtualizer], and [LoudnessEnhancer]
 * attached to ExoPlayer's audio session.
 * Maps the 5 UI bands (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz) logarithmically
 * onto whichever hardware bands the device exposes.
 */
@Suppress("DEPRECATION")
class BeatzEqualizerManager {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0
    private var lastEnabled: Boolean = false
    private var lastGainsDb: List<Float> = EqPreset.FLAT.gainsDb
    private var lastBassStrength: Int = 0
    private var lastVirtualizerStrength: Int = 0
    private var lastLoudnessGainMb: Int = 0

    var isHardwareAvailable: Boolean = false
        private set

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId
        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = lastEnabled
            }
            isHardwareAvailable = true
        } catch (e: Exception) {
            Log.w("BeatzEQ", "Hardware equalizer unavailable on session $audioSessionId: ${e.message}")
            isHardwareAvailable = false
            equalizer = null
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = lastEnabled && lastBassStrength > 0
            }
        } catch (e: Exception) {
            Log.w("BeatzEQ", "BassBoost unavailable on session $audioSessionId: ${e.message}")
            bassBoost = null
        }

        try {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = lastEnabled && lastVirtualizerStrength > 0
            }
        } catch (e: Exception) {
            Log.w("BeatzEQ", "Virtualizer unavailable on session $audioSessionId: ${e.message}")
            virtualizer = null
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                enabled = lastEnabled && lastLoudnessGainMb > 0
            }
        } catch (e: Exception) {
            Log.w("BeatzEQ", "LoudnessEnhancer unavailable on session $audioSessionId: ${e.message}")
            loudnessEnhancer = null
        }

        applyBands(
            enabled = lastEnabled,
            gainsDb = lastGainsDb,
            bassStrength = lastBassStrength,
            virtualizerStrength = lastVirtualizerStrength,
            loudnessGainMb = lastLoudnessGainMb
        )
    }

    fun applyBands(
        enabled: Boolean,
        gainsDb: List<Float>,
        bassStrength: Int = lastBassStrength,
        virtualizerStrength: Int = lastVirtualizerStrength,
        loudnessGainMb: Int = lastLoudnessGainMb
    ) {
        lastEnabled = enabled
        lastGainsDb = if (gainsDb.size == 5) gainsDb else EqPreset.FLAT.gainsDb
        lastBassStrength = bassStrength.coerceIn(0, 1000)
        lastVirtualizerStrength = virtualizerStrength.coerceIn(0, 1000)
        lastLoudnessGainMb = loudnessGainMb.coerceIn(0, 1000)

        val eq = equalizer
        if (eq != null) {
            try {
                eq.enabled = enabled
                val numBands = eq.numberOfBands.toInt()
                if (numBands > 0) {
                    val range = eq.bandLevelRange // [minMb, maxMb]
                    val minMb = range.getOrElse(0) { -1500 }.toInt()
                    val maxMb = range.getOrElse(1) { 1500 }.toInt()

                    val targetLogHz = EqPreset.BAND_CENTER_HZ.map { ln(it.toDouble()) }

                    for (bandIdx in 0 until numBands) {
                        val centerHz = (eq.getCenterFreq(bandIdx.toShort()) / 1000.0).coerceAtLeast(20.0)
                        val logCenter = ln(centerHz)
                        var bestUiIdx = 0
                        var bestDist = Double.MAX_VALUE
                        for (i in targetLogHz.indices) {
                            val dist = abs(targetLogHz[i] - logCenter)
                            if (dist < bestDist) {
                                bestDist = dist
                                bestUiIdx = i
                            }
                        }
                        val gainDb = lastGainsDb[bestUiIdx].coerceIn(-12f, 12f)
                        val targetMb = (gainDb * 100f).toInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(bandIdx.toShort(), targetMb.toShort())
                    }
                }
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply EQ levels: ${e.message}")
            }
        }

        val bb = bassBoost
        if (bb != null) {
            try {
                bb.enabled = enabled && lastBassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(lastBassStrength.toShort())
                }
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply BassBoost: ${e.message}")
            }
        }

        val virt = virtualizer
        if (virt != null) {
            try {
                virt.enabled = enabled && lastVirtualizerStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(lastVirtualizerStrength.toShort())
                }
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply Virtualizer: ${e.message}")
            }
        }

        val loud = loudnessEnhancer
        if (loud != null) {
            try {
                loud.setTargetGain(lastLoudnessGainMb)
                loud.enabled = enabled && lastLoudnessGainMb > 0
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply LoudnessEnhancer: ${e.message}")
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        attachedSessionId = 0
        isHardwareAvailable = false
    }
}
