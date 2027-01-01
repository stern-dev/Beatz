package com.example.playback

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.util.Log
import com.example.data.local.EqPreset
import java.util.UUID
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
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var attachedSessionId: Int = 0
    private var lastEnabled: Boolean = false
    private var lastGainsDb: List<Float> = EqPreset.FLAT.gainsDb
    private var lastBassStrength: Int = 0
    private var lastVirtualizerStrength: Int = 0
    private var lastLoudnessGainMb: Int = 0
    private var lastNormalizationEnabled: Boolean = false

    var isHardwareAvailable: Boolean = false
        private set

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId

        // Lazily instantiate hardware effects only when enabled with non-zero strength
        // so devices/emulators whose AudioFlinger rejects unused effects don't log errors on launch.
        applyBands(
            enabled = lastEnabled,
            gainsDb = lastGainsDb,
            bassStrength = lastBassStrength,
            virtualizerStrength = lastVirtualizerStrength,
            loudnessGainMb = lastLoudnessGainMb
        )
        applyNormalization(lastNormalizationEnabled)
    }

    private fun ensureEqualizer(): Equalizer? {
        equalizer?.let { return it }
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !isEffectSupported(AudioEffect.EFFECT_TYPE_EQUALIZER)) {
            isHardwareAvailable = false
            return null
        }
        return try {
            Equalizer(0, sessionId).apply {
                enabled = lastEnabled
            }.also {
                equalizer = it
                isHardwareAvailable = true
            }
        } catch (e: Exception) {
            markEffectFailed(AudioEffect.EFFECT_TYPE_EQUALIZER)
            Log.w("BeatzEQ", "Hardware equalizer unavailable on session $sessionId: ${e.message}")
            isHardwareAvailable = false
            null
        }
    }

    private fun ensureBassBoost(): BassBoost? {
        bassBoost?.let { return it }
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !isEffectSupported(AudioEffect.EFFECT_TYPE_BASS_BOOST)) return null
        return try {
            BassBoost(0, sessionId).also { bassBoost = it }
        } catch (e: Exception) {
            markEffectFailed(AudioEffect.EFFECT_TYPE_BASS_BOOST)
            Log.w("BeatzEQ", "BassBoost unavailable on session $sessionId: ${e.message}")
            null
        }
    }

    private fun ensureVirtualizer(): Virtualizer? {
        virtualizer?.let { return it }
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !isEffectSupported(AudioEffect.EFFECT_TYPE_VIRTUALIZER)) return null
        return try {
            Virtualizer(0, sessionId).also { virtualizer = it }
        } catch (e: Exception) {
            markEffectFailed(AudioEffect.EFFECT_TYPE_VIRTUALIZER)
            Log.w("BeatzEQ", "Virtualizer unavailable on session $sessionId: ${e.message}")
            null
        }
    }

    private fun ensureLoudnessEnhancer(): LoudnessEnhancer? {
        loudnessEnhancer?.let { return it }
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !isEffectSupported(AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER)) return null
        return try {
            LoudnessEnhancer(sessionId).also { loudnessEnhancer = it }
        } catch (e: Exception) {
            markEffectFailed(AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER)
            Log.w("BeatzEQ", "LoudnessEnhancer unavailable on session $sessionId: ${e.message}")
            null
        }
    }

    private fun ensureDynamicsProcessing(): DynamicsProcessing? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        dynamicsProcessing?.let { return it }
        val sessionId = attachedSessionId
        if (sessionId <= 0 || !isEffectSupported(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING)) return null
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                false, 0,
                true, 2,
                false, 0,
                true
            ).build()
            DynamicsProcessing(0, sessionId, config).apply {
                val mbc = DynamicsProcessing.Mbc(true, true, 2)
                // Gentle low/mid-bass leveling
                mbc.getBand(0).apply {
                    isEnabled = true
                    cutoffFrequency = 250f
                    attackTime = 8f
                    releaseTime = 140f
                    ratio = 3.2f
                    threshold = -20f
                    kneeWidth = 6f
                    noiseGateThreshold = -75f
                    expanderRatio = 1f
                    preGain = 2.0f
                    postGain = 1.5f
                }
                // Vocal & high-end leveling
                mbc.getBand(1).apply {
                    isEnabled = true
                    cutoffFrequency = 20_000f
                    attackTime = 5f
                    releaseTime = 110f
                    ratio = 3.5f
                    threshold = -18f
                    kneeWidth = 6f
                    noiseGateThreshold = -75f
                    expanderRatio = 1f
                    preGain = 2.0f
                    postGain = 1.5f
                }
                setMbcAllChannelsTo(mbc)
                val limiter = DynamicsProcessing.Limiter(
                    true, true, 0, 2f, 60f, 10f, -1.5f, 0f
                )
                setLimiterAllChannelsTo(limiter)
            }.also { dynamicsProcessing = it }
        } catch (e: Exception) {
            markEffectFailed(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING)
            Log.w("BeatzEQ", "DynamicsProcessing unavailable on session $sessionId: ${e.message}")
            null
        }
    }

    fun applyNormalization(enabled: Boolean) {
        lastNormalizationEnabled = enabled
        val dp = if (enabled) ensureDynamicsProcessing() else dynamicsProcessing
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dp != null) {
            try {
                dp.enabled = enabled
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to toggle DynamicsProcessing: ${e.message}")
            }
        }
        // Refresh LoudnessEnhancer fallback gain when DynamicsProcessing is absent
        val baseGain = if (lastEnabled) lastLoudnessGainMb else 0
        val target = if (enabled && dp == null) (baseGain + 250).coerceAtMost(1000) else baseGain
        val loud = if (target > 0) ensureLoudnessEnhancer() else loudnessEnhancer
        if (loud != null && dp == null) {
            try {
                loud.setTargetGain(target)
                loud.enabled = target > 0
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply normalization fallback: ${e.message}")
            }
        }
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

        val eq = if (enabled) ensureEqualizer() else equalizer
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

        val wantBass = enabled && lastBassStrength > 0
        val bb = if (wantBass) ensureBassBoost() else bassBoost
        if (bb != null) {
            try {
                bb.enabled = wantBass
                if (wantBass && bb.strengthSupported) {
                    bb.setStrength(lastBassStrength.toShort())
                }
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply BassBoost: ${e.message}")
            }
        }

        val wantVirt = enabled && lastVirtualizerStrength > 0
        val virt = if (wantVirt) ensureVirtualizer() else virtualizer
        if (virt != null) {
            try {
                virt.enabled = wantVirt
                if (wantVirt && virt.strengthSupported) {
                    virt.setStrength(lastVirtualizerStrength.toShort())
                }
            } catch (e: Exception) {
                Log.w("BeatzEQ", "Failed to apply Virtualizer: ${e.message}")
            }
        }

        val dpActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dynamicsProcessing != null
        val eqGain = if (enabled) lastLoudnessGainMb else 0
        val target = if (!dpActive && lastNormalizationEnabled) (eqGain + 250).coerceAtMost(1000) else eqGain
        val loud = if (target > 0) ensureLoudnessEnhancer() else loudnessEnhancer
        if (loud != null) {
            try {
                loud.setTargetGain(target)
                loud.enabled = target > 0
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        attachedSessionId = 0
        isHardwareAvailable = false
    }

    companion object {
        private val failedEffectTypes: MutableSet<UUID> =
            java.util.concurrent.ConcurrentHashMap.newKeySet()

        private val supportedEffectTypes: Set<UUID>? by lazy {
            runCatching {
                AudioEffect.queryEffects()?.mapNotNull { it.type }?.toSet()
            }.getOrNull()
        }

        private fun isEffectSupported(type: UUID): Boolean {
            if (type in failedEffectTypes) return false
            val supported = supportedEffectTypes ?: return true
            return type in supported
        }

        private fun markEffectFailed(type: UUID) {
            failedEffectTypes.add(type)
        }
    }
}
