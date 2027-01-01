package com.example.data.power

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import com.example.data.local.ReplayGainMode
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.PI

data class ReplayGainResult(
    val trackGainDb: Float,
    val albumGainDb: Float? = null,
    val peak: Float,
    val fromEmbeddedTag: Boolean
)

data class ReplayGainScanState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val currentTitle: String = "",
    val embeddedHits: Int = 0,
    val analyzedHits: Int = 0,
    val errors: Int = 0
)

/**
 * Zero-dependency, 100% offline ReplayGain scanner combining:
 * 1. Fast binary header inspection for embedded REPLAYGAIN_* tags (ID3v2 TXXX, Vorbis/FLAC/OGG, MP4 ---- atoms).
 * 2. Fallback K-weighted BS.1770-inspired RMS loudness analysis via Android MediaExtractor + MediaCodec,
 *    targeting the standard -18.0 LUFS ReplayGain reference and honoring CUE virtual clip ranges.
 */
object ReplayGainScanner {
    private const val TAG = "ReplayGainScanner"
    private const val TARGET_LUFS = -18.0
    private const val MIN_GAIN_DB = -18f
    private const val MAX_GAIN_DB = 12f
    private const val MAX_HEADER_BYTES = 256 * 1024
    private const val CODEC_TIMEOUT_US = 10_000L

    // Skip ultra-quiet frames (silence/lead-in) below -70 dBFS absolute gate
    private const val ABSOLUTE_GATE_POWER = 1e-7
    // Cap decoded PCM window on very long mixes/albums (10 minutes) for fast responsive scanning
    private const val MAX_ANALYZE_DURATION_US = 10 * 60 * 1_000_000L

    private val TRACK_GAIN_KEYS = listOf(
        "REPLAYGAIN_TRACK_GAIN",
        "replaygain_track_gain"
    )
    private val ALBUM_GAIN_KEYS = listOf(
        "REPLAYGAIN_ALBUM_GAIN",
        "replaygain_album_gain"
    )
    private val TRACK_PEAK_KEYS = listOf(
        "REPLAYGAIN_TRACK_PEAK",
        "replaygain_track_peak"
    )

    private val DB_NUMBER_REGEX = Regex("""([+-]?\d+(?:\.\d+)?)""")

    /**
     * Computes effective ReplayGain adjustment (in dB) for a track given current mode and preamp.
     */
    fun resolveGainDb(
        track: TrackEntity?,
        mode: ReplayGainMode,
        rgPreampDb: Float,
        preventClipping: Boolean
    ): Float {
        if (track == null || mode == ReplayGainMode.OFF) return 0f
        val rawGain = when (mode) {
            ReplayGainMode.OFF -> 0f
            ReplayGainMode.TRACK -> track.replayGainTrackDb ?: track.replayGainAlbumDb ?: return 0f
            ReplayGainMode.ALBUM -> track.replayGainAlbumDb ?: track.replayGainTrackDb ?: return 0f
        }
        var totalDb = (rawGain + rgPreampDb.coerceIn(-6f, 6f)).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        if (preventClipping) {
            val peak = (track.replayGainPeak ?: 1.0f).coerceAtLeast(0.05f)
            val maxSafeDb = (-20.0 * log10(peak.toDouble())).toFloat()
            if (totalDb > maxSafeDb) {
                totalDb = maxSafeDb
            }
        }
        return totalDb
    }

    /**
     * Computes energy-averaged album gain (in dB) from a list of per-track gains.
     */
    fun computeAlbumGainDb(trackGainsDb: List<Float>): Float? {
        if (trackGainsDb.isEmpty()) return null
        var sumEnergy = 0.0
        for (gainDb in trackGainsDb) {
            // Convert ReplayGain gain back to track loudness relative to TARGET_LUFS
            val relLoudnessDb = -gainDb.toDouble()
            sumEnergy += 10.0.pow(relLoudnessDb / 10.0)
        }
        val avgEnergy = sumEnergy / trackGainsDb.size.toDouble()
        if (avgEnergy <= 0.0) return null
        val albumRelLoudnessDb = 10.0 * log10(avgEnergy)
        return (-albumRelLoudnessDb).toFloat().coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
    }

    suspend fun scanTrack(context: Context, track: TrackEntity): ReplayGainResult? =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(track.effectiveSourceUri)
            // CUE virtual tracks always measure their own exact clip segment rather than the master file tag
            if (!track.isCueSplit) {
                readEmbeddedReplayGain(context, uri)?.let { return@withContext it }
            }
            analyzeLoudnessPcm(context, uri, track.clipStartMs, track.clipEndMs)
        }

    /**
     * Lightweight binary scan of the first 256 KB of an audio file to capture ASCII
     * ReplayGain keys commonly stored in ID3v2 TXXX, Vorbis Comments (FLAC/OGG/Opus),
     * and MP4 freeform metadata atoms.
     */
    private fun readEmbeddedReplayGain(context: Context, uri: Uri): ReplayGainResult? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(MAX_HEADER_BYTES)
                var total = 0
                while (total < MAX_HEADER_BYTES) {
                    val read = input.read(buffer, total, MAX_HEADER_BYTES - total)
                    if (read <= 0) break
                    total += read
                }
                if (total <= 0) null else buffer.copyOf(total)
            } ?: return null

            val latin = String(bytes, Charsets.ISO_8859_1)
            val trackGain = findTagFloat(latin, TRACK_GAIN_KEYS)?.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
                ?: return null
            val albumGain = findTagFloat(latin, ALBUM_GAIN_KEYS)?.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
            val peak = findTagFloat(latin, TRACK_PEAK_KEYS)?.coerceIn(0.01f, 2.0f) ?: 1.0f

            ReplayGainResult(
                trackGainDb = trackGain,
                albumGainDb = albumGain,
                peak = peak,
                fromEmbeddedTag = true
            )
        } catch (e: Exception) {
            Log.d(TAG, "Embedded ReplayGain read skipped for $uri: ${e.message}")
            null
        }
    }

    private fun findTagFloat(latinText: String, keys: List<String>): Float? {
        for (key in keys) {
            val idx = latinText.indexOf(key, ignoreCase = false)
            if (idx < 0) continue
            val windowEnd = (idx + key.length + 48).coerceAtMost(latinText.length)
            // Skip delimiter bytes (=, \u0000, whitespace, quotes, MP4 data headers)
            val rawSlice = latinText.substring(idx + key.length, windowEnd)
                .replace('\u0000', ' ')
                .replace('=', ' ')
                .trimStart()
            // Avoid matching another tag name if the value is missing
            val cleaned = rawSlice.take(24)
            val match = DB_NUMBER_REGEX.find(cleaned) ?: continue
            val value = match.groupValues[1].toFloatOrNull() ?: continue
            if (value.isFinite()) return value
        }
        return null
    }

    /**
     * Pure-Kotlin K-weighted BS.1770-inspired loudness analyzer using Android MediaExtractor + MediaCodec.
     */
    private suspend fun analyzeLoudnessPcm(
        context: Context,
        uri: Uri,
        clipStartMs: Long,
        clipEndMs: Long?
    ): ReplayGainResult? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(audioTrackIndex)

            val startUs = (clipStartMs.coerceAtLeast(0L)) * 1_000L
            val endUs = clipEndMs?.takeIf { it > clipStartMs }?.times(1_000L)
                ?: (startUs + MAX_ANALYZE_DURATION_US)
            val effectiveEndUs = minOf(endUs, startUs + MAX_ANALYZE_DURATION_US)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            var sampleRate = inputFormat.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channelCount = inputFormat.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, 2).coerceIn(1, 2)
            var kFilter = BiquadPair.createKWeighting(sampleRate)

            var inputDone = false
            var outputDone = false
            val bufferInfo = MediaCodec.BufferInfo()

            var peak = 0f
            // Block-based mean square accumulator (400ms gating blocks approximated by running windows)
            val blockSizeFrames = (sampleRate * 0.4).toInt().coerceAtLeast(1024)
            var blockEnergySum = 0.0
            var blockFrames = 0
            val blockPowers = ArrayList<Double>(256)

            while (!outputDone) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || (sampleTimeUs >= 0L && sampleTimeUs > effectiveEndUs)) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        sampleRate = outFmt.getIntegerSafe(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                        channelCount = outFmt.getIntegerSafe(MediaFormat.KEY_CHANNEL_COUNT, channelCount).coerceIn(1, 2)
                        kFilter = BiquadPair.createKWeighting(sampleRate)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startUs) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val shortCount = bufferInfo.size / 2
                            val frames = shortCount / channelCount
                            for (f in 0 until frames) {
                                val rawL = outBuf.short.toFloat() * (1f / 32768f)
                                val rawR = if (channelCount == 2) outBuf.short.toFloat() * (1f / 32768f) else rawL
                                val absL = abs(rawL)
                                val absR = abs(rawR)
                                if (absL > peak) peak = absL
                                if (absR > peak) peak = absR

                                val wL = kFilter.processLeft(rawL.toDouble())
                                val wR = if (channelCount == 2) kFilter.processRight(rawR.toDouble()) else wL
                                blockEnergySum += (wL * wL + wR * wR) * 0.5
                                blockFrames++
                                if (blockFrames >= blockSizeFrames) {
                                    val power = blockEnergySum / blockFrames.toDouble()
                                    if (power > ABSOLUTE_GATE_POWER) {
                                        blockPowers.add(power)
                                    }
                                    blockEnergySum = 0.0
                                    blockFrames = 0
                                }
                            }
                        }
                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        codec.releaseOutputBuffer(outIdx, false)
                        if (isEos) outputDone = true
                    }
                }
            }

            if (blockFrames > blockSizeFrames / 4) {
                val power = blockEnergySum / blockFrames.toDouble()
                if (power > ABSOLUTE_GATE_POWER) blockPowers.add(power)
            }
            if (blockPowers.isEmpty()) return null

            // BS.1770 relative gate (-10 LU below ungated mean power)
            val ungatedMean = blockPowers.average()
            val relativeGate = ungatedMean * 0.1 // -10 dB
            var gatedSum = 0.0
            var gatedCount = 0
            for (p in blockPowers) {
                if (p >= relativeGate) {
                    gatedSum += p
                    gatedCount++
                }
            }
            val finalMean = if (gatedCount > 0) gatedSum / gatedCount else ungatedMean
            if (finalMean <= 0.0) return null

            val lufs = -0.691 + 10.0 * log10(finalMean)
            val gainDb = (TARGET_LUFS - lufs).toFloat().coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)

            ReplayGainResult(
                trackGainDb = gainDb,
                albumGainDb = null,
                peak = peak.coerceIn(0.01f, 2.0f),
                fromEmbeddedTag = false
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Loudness analysis failed for $uri: ${e.message}")
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun MediaFormat.getIntegerSafe(key: String, defaultValue: Int): Int {
        return if (containsKey(key)) getInteger(key) else defaultValue
    }

    /**
     * Minimal stereo K-weighting filter pair (high-shelf + RLB high-pass biquads)
     * matching ITU-R BS.1770 acoustic head sensitivity weighting.
     */
    private class BiquadPair(
        private val hs: BiquadCoeffs,
        private val hp: BiquadCoeffs
    ) {
        private var l1x1 = 0.0; private var l1x2 = 0.0; private var l1y1 = 0.0; private var l1y2 = 0.0
        private var l2x1 = 0.0; private var l2x2 = 0.0; private var l2y1 = 0.0; private var l2y2 = 0.0
        private var r1x1 = 0.0; private var r1x2 = 0.0; private var r1y1 = 0.0; private var r1y2 = 0.0
        private var r2x1 = 0.0; private var r2x2 = 0.0; private var r2y1 = 0.0; private var r2y2 = 0.0

        fun processLeft(x: Double): Double {
            val y1 = hs.b0 * x + hs.b1 * l1x1 + hs.b2 * l1x2 - hs.a1 * l1y1 - hs.a2 * l1y2
            l1x2 = l1x1; l1x1 = x; l1y2 = l1y1; l1y1 = y1
            val y2 = hp.b0 * y1 + hp.b1 * l2x1 + hp.b2 * l2x2 - hp.a1 * l2y1 - hp.a2 * l2y2
            l2x2 = l2x1; l2x1 = y1; l2y2 = l2y1; l2y1 = y2
            return y2
        }

        fun processRight(x: Double): Double {
            val y1 = hs.b0 * x + hs.b1 * r1x1 + hs.b2 * r1x2 - hs.a1 * r1y1 - hs.a2 * r1y2
            r1x2 = r1x1; r1x1 = x; r1y2 = r1y1; r1y1 = y1
            val y2 = hp.b0 * y1 + hp.b1 * r2x1 + hp.b2 * r2x2 - hp.a1 * r2y1 - hp.a2 * r2y2
            r2x2 = r2x1; r2x1 = y1; r2y2 = r2y1; r2y1 = y2
            return y2
        }

        companion object {
            fun createKWeighting(sampleRate: Int): BiquadPair {
                val sr = sampleRate.coerceAtLeast(8000).toDouble()
                // Stage 1: +4 dB high-shelf at ~1681 Hz
                val hsF0 = 1681.974450955533
                val hsG = 3.999843853973347
                val hsQ = 0.7071752369554196
                val hsA = 10.0.pow(hsG / 40.0)
                val hsW0 = 2.0 * PI * hsF0 / sr
                val hsCos = cos(hsW0)
                val hsAlpha = sin(hsW0) / (2.0 * hsQ)
                val hsSqrtA2Alpha = 2.0 * sqrt(hsA) * hsAlpha
                val hsA0 = (hsA + 1.0) - (hsA - 1.0) * hsCos + hsSqrtA2Alpha
                val hs = BiquadCoeffs(
                    b0 = (hsA * ((hsA + 1.0) + (hsA - 1.0) * hsCos + hsSqrtA2Alpha)) / hsA0,
                    b1 = (-2.0 * hsA * ((hsA - 1.0) + (hsA + 1.0) * hsCos)) / hsA0,
                    b2 = (hsA * ((hsA + 1.0) + (hsA - 1.0) * hsCos - hsSqrtA2Alpha)) / hsA0,
                    a1 = (2.0 * ((hsA - 1.0) - (hsA + 1.0) * hsCos)) / hsA0,
                    a2 = ((hsA + 1.0) - (hsA - 1.0) * hsCos - hsSqrtA2Alpha) / hsA0
                )

                // Stage 2: RLB high-pass at ~38.1 Hz
                val hpF0 = 38.13547087602444
                val hpQ = 0.5003270373238773
                val hpW0 = 2.0 * PI * hpF0 / sr
                val hpCos = cos(hpW0)
                val hpAlpha = sin(hpW0) / (2.0 * hpQ)
                val hpA0 = 1.0 + hpAlpha
                val hp = BiquadCoeffs(
                    b0 = ((1.0 + hpCos) * 0.5) / hpA0,
                    b1 = (-(1.0 + hpCos)) / hpA0,
                    b2 = ((1.0 + hpCos) * 0.5) / hpA0,
                    a1 = (-2.0 * hpCos) / hpA0,
                    a2 = (1.0 - hpAlpha) / hpA0
                )
                return BiquadPair(hs, hp)
            }
        }
    }

    private data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )
}
