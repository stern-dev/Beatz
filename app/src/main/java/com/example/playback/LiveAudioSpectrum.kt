package com.example.playback

import android.os.SystemClock

/**
 * Lock-minimal, allocation-free in-process bridge carrying live 28-band PCM
 * frequency magnitudes from the active playback AudioProcessor to the Compose
 * Now Playing visualizer without requiring RECORD_AUDIO permission.
 */
object LiveAudioSpectrum {
    const val BAND_COUNT: Int = 28

    private val lock = Any()
    private val bands = FloatArray(BAND_COUNT)

    @Volatile
    private var lastUpdateElapsedMs: Long = 0L

    @Volatile
    private var lastLimiterReductionDb: Float = 0f

    fun publishFrame(frame: FloatArray, limiterReductionDb: Float) {
        val count = frame.size.coerceAtMost(BAND_COUNT)
        synchronized(lock) {
            for (i in 0 until count) {
                bands[i] = frame[i].coerceIn(0f, 1f)
            }
            for (i in count until BAND_COUNT) {
                bands[i] = 0f
            }
            lastUpdateElapsedMs = SystemClock.elapsedRealtime()
            lastLimiterReductionDb = limiterReductionDb.coerceAtLeast(0f)
        }
    }

    /**
     * Copies the latest normalized frequency magnitudes (0f..1f) into [out].
     * Returns true if the snapshot is fresher than [maxAgeMs].
     */
    fun readLatest(out: FloatArray, maxAgeMs: Long = 600L): Boolean {
        val now = SystemClock.elapsedRealtime()
        val age = now - lastUpdateElapsedMs
        val isFresh = lastUpdateElapsedMs > 0L && age in 0L..maxAgeMs
        val count = out.size.coerceAtMost(BAND_COUNT)
        synchronized(lock) {
            for (i in 0 until count) {
                out[i] = if (isFresh) bands[i] else 0f
            }
        }
        return isFresh
    }

    fun limiterReductionDb(): Float = lastLimiterReductionDb

    /**
     * Returns the latest soft-limiter gain reduction in dB if fresher than
     * [maxAgeMs], or 0f when playback is paused or stale.
     */
    fun readFreshLimiterReductionDb(maxAgeMs: Long = 500L): Float {
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            val age = now - lastUpdateElapsedMs
            return if (lastUpdateElapsedMs > 0L && age in 0L..maxAgeMs) {
                lastLimiterReductionDb
            } else {
                0f
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            bands.fill(0f)
            lastUpdateElapsedMs = 0L
            lastLimiterReductionDb = 0f
        }
    }
}
