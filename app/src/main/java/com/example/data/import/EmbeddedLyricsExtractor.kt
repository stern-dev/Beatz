package com.example.data.import

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Zero-dependency, bounded-memory extractor for embedded lyrics across common
 * offline audio containers:
 * - MP3 (ID3v2.3 / ID3v2.4 SYLT synced and USLT unsynced frames)
 * - FLAC (VORBIS_COMMENT LYRICS / UNSYNCEDLYRICS)
 * - OGG Vorbis / Opus (Vorbis comment header LYRICS / UNSYNCEDLYRICS)
 * - M4A / MP4 (moov.udta.meta.ilst.©lyr atom)
 */
object EmbeddedLyricsExtractor {

    private const val MAX_ID3_BYTES = 4 * 1024 * 1024 // 4 MB cap
    private const val MAX_BLOCK_BYTES = 512 * 1024 // 512 KB cap for text blocks
    private const val MAX_OGG_SCAN_BYTES = 256 * 1024 // 256 KB header scan
    private const val MAX_MP4_META_BYTES = 2 * 1024 * 1024 // 2 MB moov cap

    fun extractLyrics(context: Context, uri: Uri, extension: String): String? {
        val ext = extension.lowercase()
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { raw ->
                val stream = BufferedInputStream(raw, 16 * 1024)
                stream.mark(16)
                val header = ByteArray(12)
                val read = readFully(stream, header, 0, header.size)
                if (read < 4) return@use null
                stream.reset()

                when {
                    header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() ->
                        parseId3v2Lyrics(stream)
                    header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() &&
                        header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() ->
                        parseFlacLyrics(stream)
                    header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                        header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() ->
                        parseOggLyrics(stream)
                    read >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                        header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() ->
                        parseMp4Lyrics(stream)
                    ext == "mp3" -> parseId3v2Lyrics(stream)
                    ext == "flac" -> parseFlacLyrics(stream)
                    ext == "ogg" || ext == "opus" -> parseOggLyrics(stream)
                    ext == "m4a" || ext == "mp4" || ext == "aac" -> parseMp4Lyrics(stream)
                    else -> null
                }
            }
        }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
    }

    // --- MP3 ID3v2 (SYLT / USLT) ---
    private fun parseId3v2Lyrics(stream: InputStream): String? {
        val header = ByteArray(10)
        if (readFully(stream, header, 0, 10) < 10) return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
            return null
        }
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return null
        val flags = header[5].toInt() and 0xFF
        val tagSize = readSynchsafeInt(header, 6)
        if (tagSize <= 0 || tagSize > 64 * 1024 * 1024) return null

        var bytesRead = 0
        if ((flags and 0x40) != 0) {
            // Skip extended header
            val extHeader = ByteArray(4)
            if (readFully(stream, extHeader, 0, 4) < 4) return null
            val extSize = if (majorVersion == 4) readSynchsafeInt(extHeader, 0) - 4 else readBigEndianInt(extHeader, 0)
            bytesRead += 4
            if (extSize > 0) {
                skipBytes(stream, extSize.toLong())
                bytesRead += extSize
            }
        }

        val scanLimit = tagSize.coerceAtMost(MAX_ID3_BYTES)
        var bestSylt: String? = null
        var bestUslt: String? = null
        val frameHeader = ByteArray(10)

        while (bytesRead + 10 <= scanLimit) {
            if (readFully(stream, frameHeader, 0, 10) < 10) break
            bytesRead += 10
            if (frameHeader[0] == 0.toByte()) break // padding reached

            val frameId = String(frameHeader, 0, 4, StandardCharsets.US_ASCII)
            val frameSize = if (majorVersion == 4) {
                readSynchsafeInt(frameHeader, 4)
            } else {
                readBigEndianInt(frameHeader, 4)
            }
            if (frameSize <= 0 || bytesRead + frameSize > tagSize + 16) break

            if ((frameId == "USLT" || frameId == "SYLT") && frameSize <= MAX_BLOCK_BYTES) {
                val payload = ByteArray(frameSize)
                if (readFully(stream, payload, 0, frameSize) < frameSize) break
                bytesRead += frameSize
                if (frameId == "SYLT" && bestSylt == null) {
                    bestSylt = decodeSyltFrame(payload)
                } else if (frameId == "USLT" && bestUslt == null) {
                    bestUslt = decodeUsltFrame(payload)
                }
                if (bestSylt != null) return bestSylt
            } else {
                skipBytes(stream, frameSize.toLong())
                bytesRead += frameSize
            }
        }

        return bestSylt ?: bestUslt
    }

    private fun decodeUsltFrame(data: ByteArray): String? {
        if (data.size < 5) return null
        val encoding = data[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val terminatorLen = if (encoding == 1 || encoding == 2) 2 else 1
        // Skip encoding (1) + language (3)
        var offset = 4
        val descEnd = findNullTerminator(data, offset, terminatorLen)
        if (descEnd < 0) return null
        offset = descEnd + terminatorLen
        if (offset >= data.size) return null
        return String(data, offset, data.size - offset, charset)
            .replace("\u0000", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun decodeSyltFrame(data: ByteArray): String? {
        if (data.size < 7) return null
        val encoding = data[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val terminatorLen = if (encoding == 1 || encoding == 2) 2 else 1
        val timestampFormat = data[4].toInt() and 0xFF
        if (timestampFormat != 2) return null // 2 = milliseconds

        var offset = 6 // encoding(1) + lang(3) + format(1) + contentType(1)
        val descEnd = findNullTerminator(data, offset, terminatorLen)
        if (descEnd < 0) return null
        offset = descEnd + terminatorLen

        val sb = StringBuilder()
        while (offset < data.size) {
            val textEnd = findNullTerminator(data, offset, terminatorLen)
            if (textEnd < 0) break
            val lineText = String(data, offset, textEnd - offset, charset)
                .replace("\u0000", "")
                .replace('\n', ' ')
                .trim()
            val tsOffset = textEnd + terminatorLen
            if (tsOffset + 4 > data.size) break
            val ms = readBigEndianInt(data, tsOffset).toLong() and 0xFFFFFFFFL
            offset = tsOffset + 4
            if (lineText.isNotEmpty()) {
                sb.append(formatLrcTimestamp(ms)).append(' ').append(lineText).append('\n')
            }
        }
        return sb.toString().trim().takeIf { it.isNotBlank() }
    }

    // --- FLAC (VORBIS_COMMENT metadata block 4) ---
    private fun parseFlacLyrics(stream: InputStream): String? {
        val sig = ByteArray(4)
        if (readFully(stream, sig, 0, 4) < 4) return null
        if (sig[0] != 'f'.code.toByte() || sig[1] != 'L'.code.toByte() ||
            sig[2] != 'a'.code.toByte() || sig[3] != 'C'.code.toByte()
        ) return null

        val header = ByteArray(4)
        var blocks = 0
        while (blocks++ < 64) {
            if (readFully(stream, header, 0, 4) < 4) break
            val isLast = (header[0].toInt() and 0x80) != 0
            val type = header[0].toInt() and 0x7F
            val length = ((header[1].toInt() and 0xFF) shl 16) or
                ((header[2].toInt() and 0xFF) shl 8) or
                (header[3].toInt() and 0xFF)

            if (type == 4 && length in 8..MAX_BLOCK_BYTES) {
                val payload = ByteArray(length)
                if (readFully(stream, payload, 0, length) < length) return null
                return parseVorbisComments(payload, 0)
            } else {
                skipBytes(stream, length.toLong())
            }
            if (isLast) break
        }
        return null
    }

    // --- OGG (Vorbis / Opus comment block) ---
    private fun parseOggLyrics(stream: InputStream): String? {
        val buf = ByteArray(MAX_OGG_SCAN_BYTES)
        val total = readFully(stream, buf, 0, buf.size)
        if (total < 32) return null

        val vorbisMarker = byteArrayOf(0x03, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte())
        val opusMarker = "OpusTags".toByteArray(StandardCharsets.US_ASCII)

        val vorbisIdx = indexOfBytes(buf, total, vorbisMarker)
        if (vorbisIdx >= 0) {
            return parseVorbisComments(buf, vorbisIdx + vorbisMarker.size, total)
        }
        val opusIdx = indexOfBytes(buf, total, opusMarker)
        if (opusIdx >= 0) {
            return parseVorbisComments(buf, opusIdx + opusMarker.size, total)
        }
        return null
    }

    private fun parseVorbisComments(data: ByteArray, startOffset: Int, limit: Int = data.size): String? {
        var pos = startOffset
        if (pos + 4 > limit) return null
        val vendorLen = readLittleEndianInt(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > limit) return null
        pos += vendorLen

        val count = readLittleEndianInt(data, pos).coerceIn(0, 512)
        pos += 4

        var synced: String? = null
        var plain: String? = null
        for (i in 0 until count) {
            if (pos + 4 > limit) break
            val entryLen = readLittleEndianInt(data, pos)
            pos += 4
            if (entryLen <= 0 || pos + entryLen > limit) break
            val entry = String(data, pos, entryLen, StandardCharsets.UTF_8)
            pos += entryLen
            val eqIdx = entry.indexOf('=')
            if (eqIdx <= 0) continue
            val key = entry.substring(0, eqIdx).uppercase()
            if (key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "SYNCEDLYRICS") {
                val value = entry.substring(eqIdx + 1)
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .trim()
                if (value.isNotEmpty()) {
                    if (value.contains(Regex("\\[\\d{1,2}:\\d{2}"))) {
                        synced = value
                    } else if (plain == null) {
                        plain = value
                    }
                }
            }
        }
        return synced ?: plain
    }

    // --- MP4 / M4A (moov -> udta -> meta -> ilst -> ©lyr -> data) ---
    private fun parseMp4Lyrics(stream: InputStream): String? {
        val dis = DataInputStream(stream)
        val header = ByteArray(8)
        while (readFully(dis, header, 0, 8) == 8) {
            val rawSize = readBigEndianInt(header, 0).toLong() and 0xFFFFFFFFL
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
            val payloadSize = when (rawSize) {
                0L -> return null // box extends to EOF
                1L -> {
                    val ext = ByteArray(8)
                    if (readFully(dis, ext, 0, 8) < 8) return null
                    readBigEndianLong(ext, 0) - 16L
                }
                else -> rawSize - 8L
            }
            if (payloadSize < 0L) return null

            if (type == "moov" && payloadSize <= MAX_MP4_META_BYTES) {
                val moov = ByteArray(payloadSize.toInt())
                if (readFully(dis, moov, 0, moov.size) < moov.size) return null
                return searchMp4ContainerForLyrics(moov, 0, moov.size)
            } else {
                skipBytes(dis, payloadSize)
            }
        }
        return null
    }

    private fun searchMp4ContainerForLyrics(buf: ByteArray, start: Int, end: Int): String? {
        var pos = start
        val lyrType = "\u00A9lyr"
        while (pos + 8 <= end) {
            val size = readBigEndianInt(buf, pos).toLong() and 0xFFFFFFFFL
            val type = String(buf, pos + 4, 4, StandardCharsets.ISO_8859_1)
            if (size < 8L || pos + size > end) break
            val contentStart = pos + 8
            val contentEnd = (pos + size).toInt()
            when (type) {
                "udta", "ilst" -> {
                    searchMp4ContainerForLyrics(buf, contentStart, contentEnd)?.let { return it }
                }
                "meta" -> {
                    // MP4 meta box has 4-byte fullbox version/flags before children
                    if (contentStart + 4 <= contentEnd) {
                        searchMp4ContainerForLyrics(buf, contentStart + 4, contentEnd)?.let { return it }
                    }
                }
                lyrType -> {
                    var inner = contentStart
                    while (inner + 8 <= contentEnd) {
                        val dSize = readBigEndianInt(buf, inner).toLong() and 0xFFFFFFFFL
                        val dType = String(buf, inner + 4, 4, StandardCharsets.ISO_8859_1)
                        if (dSize < 8L || inner + dSize > contentEnd) break
                        if (dType == "data" && dSize > 16L) {
                            val textStart = inner + 16 // 8 box hdr + 4 type indicator + 4 locale
                            val textLen = (inner + dSize).toInt() - textStart
                            if (textLen > 0) {
                                return String(buf, textStart, textLen, StandardCharsets.UTF_8)
                                    .replace("\r\n", "\n")
                                    .replace('\r', '\n')
                                    .trim()
                                    .takeIf { it.isNotBlank() }
                            }
                        }
                        inner += dSize.toInt()
                    }
                }
            }
            pos = contentEnd
        }
        return null
    }

    // --- Helpers ---
    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        0 -> StandardCharsets.ISO_8859_1
        1 -> StandardCharsets.UTF_16
        2 -> StandardCharsets.UTF_16BE
        else -> StandardCharsets.UTF_8
    }

    private fun findNullTerminator(data: ByteArray, start: Int, width: Int): Int {
        if (width == 1) {
            for (i in start until data.size) {
                if (data[i] == 0.toByte()) return i
            }
            return -1
        }
        var i = start
        while (i + 1 < data.size) {
            if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i
            i += 2
        }
        return -1
    }

    private fun formatLrcTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centis = (safe % 1000L) / 10L
        return "[%02d:%02d.%02d]".format(minutes, seconds, centis)
    }

    private fun readSynchsafeInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0x7F) shl 21) or
            ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or
            (b[o + 3].toInt() and 0x7F)

    private fun readBigEndianInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or
            ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or
            (b[o + 3].toInt() and 0xFF)

    private fun readBigEndianLong(b: ByteArray, o: Int): Long =
        ((b[o].toLong() and 0xFF) shl 56) or
            ((b[o + 1].toLong() and 0xFF) shl 48) or
            ((b[o + 2].toLong() and 0xFF) shl 40) or
            ((b[o + 3].toLong() and 0xFF) shl 32) or
            ((b[o + 4].toLong() and 0xFF) shl 24) or
            ((b[o + 5].toLong() and 0xFF) shl 16) or
            ((b[o + 6].toLong() and 0xFF) shl 8) or
            (b[o + 7].toLong() and 0xFF)

    private fun readLittleEndianInt(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or
            ((b[o + 3].toInt() and 0xFF) shl 24)

    private fun indexOfBytes(haystack: ByteArray, limit: Int, needle: ByteArray): Int {
        outer@ for (i in 0..(limit - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun readFully(stream: InputStream, buffer: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = stream.read(buffer, offset + total, length - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun skipBytes(stream: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (stream.read() < 0) break
                remaining--
            }
        }
    }
}
