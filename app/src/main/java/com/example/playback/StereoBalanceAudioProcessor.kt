package com.example.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.local.CrossfeedMode
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Lightweight, allocation-free Media3 PCM processor providing:
 * - ReplayGain track/album loudness normalization gain
 * - Preamp gain (-12 dB to +12 dB)
 * - Bauer Stereophonic-to-Binaural (BS2B) headphone crossfeed (Off/Subtle/Natural/Wide)
 * - Stereo L/R balance (-1.0 full left .. 0.0 center .. +1.0 full right)
 * - Stereo-to-Mono downmix (great for single-earbud listening)
 * - Always-on transparent C1 tanh soft-clip limiter protecting boosted output
 * - Optional real-time 28-band FFT spectrum publishing to [LiveAudioSpectrum]
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    companion object {
        private const val LIMITER_KNEE = 0.80f // -1.94 dBFS linear threshold
        private const val LIMITER_HEADROOM = 0.195f // asymptotic ceiling ~0.995
        private const val PCM16_INV = 1f / 32768f
        private const val PCM16_MAX = 32767f

        private const val FFT_SIZE = 512
        private const val FFT_BITS = 9
        private const val FFT_HALF = FFT_SIZE / 2
        private const val SPECTRUM_BANDS = LiveAudioSpectrum.BAND_COUNT
        private const val PUBLISH_INTERVAL_MS = 24L // ~41 Hz max
        private const val MIN_DB = -50f
        private const val MAX_DB = -2f
    }

    @Volatile
    private var preampLinear: Float = 1.0f

    @Volatile
    private var replayGainLinear: Float = 1.0f

    @Volatile
    private var leftGain: Float = 1.0f

    @Volatile
    private var rightGain: Float = 1.0f

    @Volatile
    private var monoEnabled: Boolean = false

    @Volatile
    private var crossfeedMode: CrossfeedMode = CrossfeedMode.OFF

    // BS2B complementary single-pole crossfeed coefficients (mono-flat across all frequencies)
    @Volatile private var cfLpAlpha: Float = 0f
    @Volatile private var cfLpBeta: Float = 0f
    @Volatile private var cfFeedGain: Float = 0f

    // Crossfeed filter state (audio-thread owned, zero GC)
    private var cfLpL: Float = 0f
    private var cfLpR: Float = 0f

    @Volatile
    private var spectrumEnabled: Boolean = false

    // Pre-allocated FFT & smoothing buffers (audio-thread owned, zero GC)
    private val ringBuffer = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var samplesSinceFft = 0
    private var lastPublishMs = 0L
    private var peakLimiterReductionDb = 0f

    private val hannWindow = FloatArray(FFT_SIZE)
    private val bitReverse = IntArray(FFT_SIZE)
    private val cosTable = FloatArray(FFT_HALF)
    private val sinTable = FloatArray(FFT_HALF)
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val magnitudes = FloatArray(FFT_HALF)
    private val rawBands = FloatArray(SPECTRUM_BANDS)
    private val smoothedBands = FloatArray(SPECTRUM_BANDS)

    // Logarithmic bin mapping recomputed per sample rate in onConfigure()
    private val bandStartBin = FloatArray(SPECTRUM_BANDS)
    private val bandEndBin = FloatArray(SPECTRUM_BANDS)
    private val bandTilt = FloatArray(SPECTRUM_BANDS)
    private var configuredSampleRate = 44100

    init {
        for (i in 0 until FFT_SIZE) {
            hannWindow[i] = (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
            bitReverse[i] = reverseBits(i, FFT_BITS)
        }
        for (k in 0 until FFT_HALF) {
            val angle = -2.0 * PI * k / FFT_SIZE
            cosTable[k] = cos(angle).toFloat()
            sinTable[k] = sin(angle).toFloat()
        }
        rebuildBandMapping(configuredSampleRate)
    }

    private fun reverseBits(value: Int, bits: Int): Int {
        var v = value
        var r = 0
        repeat(bits) {
            r = (r shl 1) or (v and 1)
            v = v ushr 1
        }
        return r
    }

    private fun rebuildBandMapping(sampleRate: Int) {
        val sr = sampleRate.coerceAtLeast(8000)
        configuredSampleRate = sr
        val nyquist = sr * 0.5f
        val binHz = sr.toFloat() / FFT_SIZE.toFloat()
        val minHz = 55f
        val maxHz = 14_000f.coerceAtMost(nyquist * 0.92f)
        val logRatio = ln((maxHz / minHz).toDouble())

        for (i in 0 until SPECTRUM_BANDS) {
            val f0 = (minHz * kotlin.math.exp(logRatio * i / SPECTRUM_BANDS)).toFloat()
            val f1 = (minHz * kotlin.math.exp(logRatio * (i + 1) / SPECTRUM_BANDS)).toFloat()
            val b0 = (f0 / binHz).coerceIn(1f, (FFT_HALF - 2).toFloat())
            val b1 = (f1 / binHz).coerceIn(b0 + 0.5f, (FFT_HALF - 1).toFloat())
            bandStartBin[i] = b0
            bandEndBin[i] = b1
            // Gentle perceptual high-frequency tilt so vocals/cymbals stay balanced beside bass
            val norm = i.toFloat() / (SPECTRUM_BANDS - 1).coerceAtLeast(1)
            bandTilt[i] = 1.0f + norm * 1.45f
        }
    }

    fun configureEffects(preampDb: Float, balance: Float, mono: Boolean) {
        val clampedDb = preampDb.coerceIn(-12f, 12f)
        preampLinear = 10.0.pow((clampedDb / 20.0)).toFloat()
        val bal = balance.coerceIn(-1f, 1f)
        // Constant-power-friendly linear attenuation so neither side clips past unity
        leftGain = if (bal > 0f) (1f - bal) else 1f
        rightGain = if (bal < 0f) (1f + bal) else 1f
        monoEnabled = mono
    }

    fun configureReplayGain(gainDb: Float) {
        val clampedDb = gainDb.coerceIn(-18f, 12f)
        replayGainLinear = 10.0.pow((clampedDb / 20.0)).toFloat()
    }

    fun configureCrossfeed(mode: CrossfeedMode) {
        crossfeedMode = mode
        rebuildCrossfeedCoeffs(configuredSampleRate, mode)
    }

    /**
     * Computes exact complementary single-pole BS2B crossfeed coefficients:
     * low-frequency content below fc gently feeds the opposite ear with gain gLo
     * while subtracting the same amount from the direct ear, keeping mono signals
     * mathematically flat across the entire spectrum with zero clipping.
     */
    private fun rebuildCrossfeedCoeffs(sampleRate: Int, mode: CrossfeedMode) {
        if (mode == CrossfeedMode.OFF) {
            cfLpAlpha = 0f
            cfLpBeta = 0f
            cfFeedGain = 0f
            return
        }
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val fc = mode.cutoffHz.toDouble()
        val beta = exp(-2.0 * PI * fc / sr)
        // Map feedDb (4.5/6.0/9.5 dB attenuation) into balanced crossfeed ratio (clamped <= 0.45)
        val gLo = (10.0.pow(-mode.feedDb.toDouble() / 20.0) * 0.65).coerceIn(0.05, 0.45)
        cfLpAlpha = (1.0 - beta).toFloat()
        cfLpBeta = beta.toFloat()
        cfFeedGain = gLo.toFloat()
    }

    fun setSpectrumEnabled(enabled: Boolean) {
        spectrumEnabled = enabled
        if (!enabled) {
            peakLimiterReductionDb = 0f
        }
    }

    private fun isBypassed(): Boolean {
        return !monoEnabled &&
            crossfeedMode == CrossfeedMode.OFF &&
            abs(preampLinear - 1f) < 0.002f &&
            abs(replayGainLinear - 1f) < 0.002f &&
            abs(leftGain - 1f) < 0.002f &&
            abs(rightGain - 1f) < 0.002f
    }

    /**
     * C1-continuous soft-clip limiter:
     * - Bit-exact passthrough below [LIMITER_KNEE] (-1.94 dBFS)
     * - Smooth hyperbolic tangent saturation above threshold, capping at ~0.995
     */
    private fun softLimit(sample: Float): Float {
        val absSample = abs(sample)
        if (absSample <= LIMITER_KNEE) return sample
        val overshoot = (absSample - LIMITER_KNEE) / LIMITER_HEADROOM
        val shaped = LIMITER_KNEE + LIMITER_HEADROOM * tanh(overshoot.toDouble()).toFloat()
        val grDb = (20.0 * log10((absSample / shaped.coerceAtLeast(0.001f)).toDouble())).toFloat()
        if (grDb > peakLimiterReductionDb) {
            peakLimiterReductionDb = grDb
        }
        return if (sample >= 0f) shaped else -shaped
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        val supportedEnc = enc == C.ENCODING_PCM_16BIT || enc == C.ENCODING_PCM_FLOAT
        if (!supportedEnc || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate != configuredSampleRate && inputAudioFormat.sampleRate > 0) {
            rebuildBandMapping(inputAudioFormat.sampleRate)
            rebuildCrossfeedCoeffs(inputAudioFormat.sampleRate, crossfeedMode)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        ringBuffer.fill(0f)
        ringWritePos = 0
        samplesSinceFft = 0
        peakLimiterReductionDb = 0f
        smoothedBands.fill(0f)
        cfLpL = 0f
        cfLpR = 0f
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount
        val encoding = inputAudioFormat.encoding
        val tapSpectrum = spectrumEnabled

        if (isBypassed()) {
            if (tapSpectrum) {
                val savedPos = inputBuffer.position()
                tapBypassedBuffer(inputBuffer, encoding, channels)
                inputBuffer.position(savedPos)
            }
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val pGain = preampLinear * replayGainLinear
        val lGain = leftGain * pGain
        val rGain = rightGain * pGain
        val mono = monoEnabled
        val applyCrossfeed = !mono && crossfeedMode != CrossfeedMode.OFF && channels == 2
        val lpAlpha = cfLpAlpha
        val lpBeta = cfLpBeta
        val feedGain = cfFeedGain

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                if (channels == 2) {
                    while (inputBuffer.remaining() >= 4) {
                        val rawL = inputBuffer.short.toFloat() * PCM16_INV
                        val rawR = inputBuffer.short.toFloat() * PCM16_INV
                        val outL: Float
                        val outR: Float
                        if (mono) {
                            val mid = (rawL + rawR) * 0.5f
                            outL = softLimit(mid * lGain)
                            outR = softLimit(mid * rGain)
                        } else if (applyCrossfeed) {
                            val lpL = lpAlpha * rawL + lpBeta * cfLpL
                            val lpR = lpAlpha * rawR + lpBeta * cfLpR
                            cfLpL = lpL
                            cfLpR = lpR
                            val crossL = feedGain * lpL
                            val crossR = feedGain * lpR
                            outL = softLimit((rawL - crossL + crossR) * lGain)
                            outR = softLimit((rawR - crossR + crossL) * rGain)
                        } else {
                            outL = softLimit(rawL * lGain)
                            outR = softLimit(rawR * rGain)
                        }
                        if (tapSpectrum) {
                            pushMonoSample((outL + outR) * 0.5f)
                        }
                        outputBuffer.putShort((outL * PCM16_MAX).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                        outputBuffer.putShort((outR * PCM16_MAX).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    }
                } else {
                    while (inputBuffer.remaining() >= 2) {
                        val sample = softLimit(inputBuffer.short.toFloat() * PCM16_INV * pGain)
                        if (tapSpectrum) {
                            pushMonoSample(sample)
                        }
                        outputBuffer.putShort((sample * PCM16_MAX).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    }
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                if (channels == 2) {
                    while (inputBuffer.remaining() >= 8) {
                        val rawL = inputBuffer.float
                        val rawR = inputBuffer.float
                        val outL: Float
                        val outR: Float
                        if (mono) {
                            val mid = (rawL + rawR) * 0.5f
                            outL = softLimit(mid * lGain)
                            outR = softLimit(mid * rGain)
                        } else if (applyCrossfeed) {
                            val lpL = lpAlpha * rawL + lpBeta * cfLpL
                            val lpR = lpAlpha * rawR + lpBeta * cfLpR
                            cfLpL = lpL
                            cfLpR = lpR
                            val crossL = feedGain * lpL
                            val crossR = feedGain * lpR
                            outL = softLimit((rawL - crossL + crossR) * lGain)
                            outR = softLimit((rawR - crossR + crossL) * rGain)
                        } else {
                            outL = softLimit(rawL * lGain)
                            outR = softLimit(rawR * rGain)
                        }
                        if (tapSpectrum) {
                            pushMonoSample((outL + outR) * 0.5f)
                        }
                        outputBuffer.putFloat(outL)
                        outputBuffer.putFloat(outR)
                    }
                } else {
                    while (inputBuffer.remaining() >= 4) {
                        val sample = softLimit(inputBuffer.float * pGain)
                        if (tapSpectrum) {
                            pushMonoSample(sample)
                        }
                        outputBuffer.putFloat(sample)
                    }
                }
            }
        }

        if (tapSpectrum) {
            maybeComputeAndPublishSpectrum()
        }

        // Preserve any trailing odd byte cleanly
        if (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }

    private fun tapBypassedBuffer(buffer: ByteBuffer, encoding: Int, channels: Int) {
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                if (channels == 2) {
                    while (buffer.remaining() >= 4) {
                        val l = buffer.short.toFloat() * PCM16_INV
                        val r = buffer.short.toFloat() * PCM16_INV
                        pushMonoSample((l + r) * 0.5f)
                    }
                } else {
                    while (buffer.remaining() >= 2) {
                        pushMonoSample(buffer.short.toFloat() * PCM16_INV)
                    }
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                if (channels == 2) {
                    while (buffer.remaining() >= 8) {
                        val l = buffer.float
                        val r = buffer.float
                        pushMonoSample((l + r) * 0.5f)
                    }
                } else {
                    while (buffer.remaining() >= 4) {
                        pushMonoSample(buffer.float)
                    }
                }
            }
        }
        maybeComputeAndPublishSpectrum()
    }

    private fun pushMonoSample(sample: Float) {
        ringBuffer[ringWritePos] = sample
        ringWritePos++
        if (ringWritePos >= FFT_SIZE) {
            ringWritePos = 0
        }
        samplesSinceFft++
    }

    private fun maybeComputeAndPublishSpectrum() {
        if (samplesSinceFft < FFT_HALF) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPublishMs < PUBLISH_INTERVAL_MS) return
        samplesSinceFft = 0
        lastPublishMs = now

        // Copy ring buffer in chronological order with Hann window & bit-reversal
        var idx = ringWritePos
        for (i in 0 until FFT_SIZE) {
            val windowed = ringBuffer[idx] * hannWindow[i]
            val rev = bitReverse[i]
            fftReal[rev] = windowed
            fftImag[rev] = 0f
            idx++
            if (idx >= FFT_SIZE) idx = 0
        }

        // In-place radix-2 Cooley-Tukey FFT
        var size = 2
        while (size <= FFT_SIZE) {
            val halfSize = size ushr 1
            val tableStep = FFT_SIZE / size
            var start = 0
            while (start < FFT_SIZE) {
                var k = 0
                for (j in 0 until halfSize) {
                    val twiddleIdx = k * tableStep
                    val c = cosTable[twiddleIdx]
                    val s = sinTable[twiddleIdx]
                    val evenIdx = start + j
                    val oddIdx = evenIdx + halfSize
                    val tRe = c * fftReal[oddIdx] - s * fftImag[oddIdx]
                    val tIm = s * fftReal[oddIdx] + c * fftImag[oddIdx]
                    fftReal[oddIdx] = fftReal[evenIdx] - tRe
                    fftImag[oddIdx] = fftImag[evenIdx] - tIm
                    fftReal[evenIdx] += tRe
                    fftImag[evenIdx] += tIm
                    k++
                }
                start += size
            }
            size = size shl 1
        }

        // Normalized linear magnitudes for positive frequency bins
        val normScale = 2f / FFT_SIZE.toFloat()
        for (k in 1 until FFT_HALF) {
            val re = fftReal[k]
            val im = fftImag[k]
            magnitudes[k] = sqrt(re * re + im * im) * normScale
        }

        // Aggregate into 28 log-spaced perceptual bands with fast attack / smooth decay
        val dbRange = (MAX_DB - MIN_DB).coerceAtLeast(1f)
        for (b in 0 until SPECTRUM_BANDS) {
            val bStart = bandStartBin[b].toInt()
            val bEnd = bandEndBin[b].toInt().coerceAtLeast(bStart)
            var peakMag = 0f
            if (bEnd == bStart) {
                // Linear interpolation for narrow sub-bass bands
                val frac = bandStartBin[b] - bStart
                val m0 = magnitudes[bStart.coerceIn(1, FFT_HALF - 1)]
                val m1 = magnitudes[(bStart + 1).coerceIn(1, FFT_HALF - 1)]
                peakMag = m0 + (m1 - m0) * frac
            } else {
                var sum = 0f
                var count = 0
                for (k in bStart..bEnd) {
                    val m = magnitudes[k.coerceIn(1, FFT_HALF - 1)]
                    if (m > peakMag) peakMag = m
                    sum += m
                    count++
                }
                val avg = if (count > 0) sum / count else 0f
                peakMag = peakMag * 0.65f + avg * 0.35f
            }

            val tilted = peakMag * bandTilt[b]
            val db = if (tilted > 0.00001f) {
                (20.0 * log10(tilted.toDouble())).toFloat()
            } else {
                MIN_DB
            }
            val target = ((db - MIN_DB) / dbRange).coerceIn(0f, 1f)
            rawBands[b] = target

            val prev = smoothedBands[b]
            smoothedBands[b] = if (target > prev) {
                prev + (target - prev) * 0.68f // crisp attack
            } else {
                prev + (target - prev) * 0.28f // musical decay
            }
        }

        val reductionSnapshot = peakLimiterReductionDb
        peakLimiterReductionDb *= 0.72f
        if (peakLimiterReductionDb < 0.05f) peakLimiterReductionDb = 0f

        LiveAudioSpectrum.publishFrame(smoothedBands, reductionSnapshot)
    }
}

