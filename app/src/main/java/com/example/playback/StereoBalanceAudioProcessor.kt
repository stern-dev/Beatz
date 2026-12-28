package com.example.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.pow

/**
 * Lightweight, allocation-free Media3 PCM processor providing:
 * - Preamp gain (-12 dB to +12 dB)
 * - Stereo L/R balance (-1.0 full left .. 0.0 center .. +1.0 full right)
 * - Stereo-to-Mono downmix (great for single-earbud listening)
 */
@UnstableApi
class StereoBalanceAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var preampLinear: Float = 1.0f

    @Volatile
    private var leftGain: Float = 1.0f

    @Volatile
    private var rightGain: Float = 1.0f

    @Volatile
    private var monoEnabled: Boolean = false

    fun configureEffects(preampDb: Float, balance: Float, mono: Boolean) {
        val clampedDb = preampDb.coerceIn(-12f, 12f)
        preampLinear = 10.0.pow((clampedDb / 20.0)).toFloat()
        val bal = balance.coerceIn(-1f, 1f)
        // Constant-power-friendly linear attenuation so neither side clips past unity
        leftGain = if (bal > 0f) (1f - bal) else 1f
        rightGain = if (bal < 0f) (1f + bal) else 1f
        monoEnabled = mono
    }

    private fun isBypassed(): Boolean {
        return !monoEnabled &&
            kotlin.math.abs(preampLinear - 1f) < 0.002f &&
            kotlin.math.abs(leftGain - 1f) < 0.002f &&
            kotlin.math.abs(rightGain - 1f) < 0.002f
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        val supportedEnc = enc == C.ENCODING_PCM_16BIT || enc == C.ENCODING_PCM_FLOAT
        if (!supportedEnc || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        if (isBypassed()) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val channels = inputAudioFormat.channelCount
        val pGain = preampLinear
        val lGain = leftGain * pGain
        val rGain = rightGain * pGain
        val mono = monoEnabled

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                if (channels == 2) {
                    while (inputBuffer.remaining() >= 4) {
                        val rawL = inputBuffer.short.toFloat()
                        val rawR = inputBuffer.short.toFloat()
                        val outL: Float
                        val outR: Float
                        if (mono) {
                            val mid = (rawL + rawR) * 0.5f
                            outL = mid * lGain
                            outR = mid * rGain
                        } else {
                            outL = rawL * lGain
                            outR = rawR * rGain
                        }
                        outputBuffer.putShort(outL.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                        outputBuffer.putShort(outR.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    }
                } else {
                    while (inputBuffer.remaining() >= 2) {
                        val sample = inputBuffer.short.toFloat() * pGain
                        outputBuffer.putShort(sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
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
                            outL = mid * lGain
                            outR = mid * rGain
                        } else {
                            outL = rawL * lGain
                            outR = rawR * rGain
                        }
                        outputBuffer.putFloat(outL.coerceIn(-1f, 1f))
                        outputBuffer.putFloat(outR.coerceIn(-1f, 1f))
                    }
                } else {
                    while (inputBuffer.remaining() >= 4) {
                        outputBuffer.putFloat((inputBuffer.float * pGain).coerceIn(-1f, 1f))
                    }
                }
            }
        }

        // Preserve any trailing odd byte cleanly
        if (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }
}
