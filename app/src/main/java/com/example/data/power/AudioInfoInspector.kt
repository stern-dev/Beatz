package com.example.data.power

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class AudioTechnicalInfo(
    val formatLabel: String,
    val codecLabel: String,
    val bitrateLabel: String,
    val sampleRateLabel: String,
    val channelsLabel: String,
    val fileSizeLabel: String,
    val embeddedCoverLabel: String,
    val locationLabel: String,
    val cueSegmentLabel: String? = null
)

object AudioInfoInspector {

    suspend fun inspect(
        context: Context,
        track: TrackEntity,
        includeEmbeddedCover: Boolean = true
    ): AudioTechnicalInfo =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(track.effectiveSourceUri)
            var mime = ""
            var trackCodecMime = ""
            var bitrateBps = 0L
            var sampleRateHz = 0
            var channels = 0
            var sizeBytes = -1L
            var embeddedCoverLabel = "None"

            // File size via descriptor or direct path
            if (uri.scheme == "file") {
                val f = uri.path?.let { File(it) }
                if (f != null && f.exists()) sizeBytes = f.length()
            } else {
                runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length >= 0L) sizeBytes = afd.length
                    }
                }
            }

            // MetadataRetriever for bitrate, MIME & optional bounds-only embedded cover check
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull() ?: 0L
                val canProbeEmbedded = includeEmbeddedCover &&
                    !track.isDemo &&
                    supportsEmbeddedPicture(mime, track.fileName)
                if (canProbeEmbedded) {
                    val artBytes = runCatching { retriever.embeddedPicture }.getOrNull()
                    if (artBytes != null && artBytes.isNotEmpty()) {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size, opts)
                        embeddedCoverLabel = if (opts.outWidth > 0 && opts.outHeight > 0) {
                            "Embedded (${opts.outWidth}×${opts.outHeight}, ${formatBytes(artBytes.size.toLong())})"
                        } else {
                            "Embedded (${formatBytes(artBytes.size.toLong())})"
                        }
                    } else if (!track.artworkUri.isNullOrBlank()) {
                        embeddedCoverLabel = "External / Custom cover"
                    }
                } else if (!track.artworkUri.isNullOrBlank()) {
                    embeddedCoverLabel = "External / Custom cover"
                }
            } catch (_: Exception) {
                if (!track.artworkUri.isNullOrBlank()) {
                    embeddedCoverLabel = "External / Custom cover"
                }
            } finally {
                runCatching { retriever.release() }
            }

            // MediaExtractor for sample rate, channels & audio codec MIME
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val tm = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (tm.startsWith("audio/")) {
                        trackCodecMime = tm
                        if (mime.isBlank()) mime = tm
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRateHz = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (bitrateBps <= 0L && fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            bitrateBps = fmt.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
                        }
                        break
                    }
                }
            } catch (_: Exception) {
                // Ignore unsupported container probing cleanly
            } finally {
                runCatching { extractor.release() }
            }

            val ext = track.fileName.substringAfterLast('.', "").uppercase(Locale.US)
            val formatLabel = when {
                mime.contains("flac", true) -> "FLAC"
                mime.contains("mpeg", true) || mime.contains("mp3", true) -> "MP3"
                mime.contains("mp4a", true) || mime.contains("aac", true) -> if (ext == "M4A") "M4A / AAC" else "AAC"
                mime.contains("opus", true) -> "OPUS"
                mime.contains("vorbis", true) || mime.contains("ogg", true) -> "OGG Vorbis"
                mime.contains("wav", true) || mime.contains("raw", true) -> "WAV"
                ext.isNotBlank() -> ext
                mime.isNotBlank() -> mime.substringAfter('/').uppercase(Locale.US)
                else -> "Audio"
            }

            val codecLabel = when {
                trackCodecMime.isNotBlank() -> trackCodecMime
                mime.isNotBlank() -> mime
                else -> "Unknown"
            }

            val bitrateLabel = if (bitrateBps > 0L) {
                "${bitrateBps / 1000L} kbps"
            } else {
                "Unknown"
            }
            val sampleRateLabel = if (sampleRateHz > 0) {
                String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
            } else {
                "Unknown"
            }
            val channelsLabel = when (channels) {
                1 -> "Mono (1.0)"
                2 -> "Stereo (2.0)"
                in 3..16 -> "$channels ch"
                else -> "Unknown"
            }
            val fileSizeLabel = formatBytes(sizeBytes)
            val locationLabel = "${track.folderPath}/${track.fileName}".trimStart('/')
            val cueSegmentLabel = if (track.isCueSplit) {
                val startTxt = formatCueMs(track.clipStartMs)
                val endTxt = track.clipEndMs?.let { formatCueMs(it) } ?: "End"
                "$startTxt – $endTxt"
            } else {
                null
            }

            AudioTechnicalInfo(
                formatLabel = formatLabel,
                codecLabel = codecLabel,
                bitrateLabel = bitrateLabel,
                sampleRateLabel = sampleRateLabel,
                channelsLabel = channelsLabel,
                fileSizeLabel = fileSizeLabel,
                embeddedCoverLabel = embeddedCoverLabel,
                locationLabel = locationLabel,
                cueSegmentLabel = cueSegmentLabel
            )
        }

    private fun formatCueMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val hundredths = (safe % 1000L) / 10L
        return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, hundredths)
    }

    internal fun supportsEmbeddedPicture(mime: String, fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val normalizedMime = mime.lowercase(Locale.US)
        if (ext in UNSUPPORTED_ART_EXTENSIONS) return false
        if (
            normalizedMime.contains("wav") ||
            normalizedMime.contains("raw") ||
            normalizedMime.contains("pcm") ||
            normalizedMime.contains("midi") ||
            normalizedMime.contains("amr") ||
            normalizedMime.contains("3gpp") ||
            normalizedMime.contains("aiff")
        ) {
            return false
        }
        return true
    }

    private val UNSUPPORTED_ART_EXTENSIONS = setOf(
        "wav", "wave", "pcm", "raw", "mid", "midi", "amr", "awb", "aiff", "aif", "au", "snd"
    )

    private fun formatBytes(bytes: Long): String = when {
        bytes < 0L -> "Unknown"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
