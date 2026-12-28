package com.example.data.power

import android.content.Context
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
    val bitrateLabel: String,
    val sampleRateLabel: String,
    val channelsLabel: String,
    val fileSizeLabel: String,
    val locationLabel: String
)

object AudioInfoInspector {

    suspend fun inspect(context: Context, track: TrackEntity): AudioTechnicalInfo =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(track.contentUri)
            var mime = ""
            var bitrateBps = 0L
            var sampleRateHz = 0
            var channels = 0
            var sizeBytes = -1L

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

            // MetadataRetriever for bitrate & MIME
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                // Keep safe fallbacks for synthetic demo tracks
            } finally {
                runCatching { retriever.release() }
            }

            // MediaExtractor for sample rate & channels
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val trackMime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (trackMime.startsWith("audio/")) {
                        if (mime.isBlank()) mime = trackMime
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

            AudioTechnicalInfo(
                formatLabel = formatLabel,
                bitrateLabel = bitrateLabel,
                sampleRateLabel = sampleRateLabel,
                channelsLabel = channelsLabel,
                fileSizeLabel = fileSizeLabel,
                locationLabel = locationLabel
            )
        }

    private fun formatBytes(bytes: Long): String = when {
        bytes < 0L -> "Unknown"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
