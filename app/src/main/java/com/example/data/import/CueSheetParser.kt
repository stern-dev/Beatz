package com.example.data.import

import android.content.Context
import android.net.Uri
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import kotlin.math.roundToLong

/**
 * A single virtual track parsed from a .cue sheet.
 */
data class CueTrackEntry(
    val fileRef: String,
    val trackNumber: Int,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val year: Int?,
    val clipStartMs: Long,
    val clipEndMs: Long?
)

data class CueSheet(
    val albumTitle: String,
    val albumPerformer: String,
    val genre: String,
    val year: Int?,
    val tracks: List<CueTrackEntry>
)

/**
 * Lightweight, zero-dependency .cue sheet parser for single-file and multi-file album rips.
 * Supports UTF-8 (with or without BOM) and ISO-8859-1 fallback, quoted/unquoted paths,
 * REM GENRE / REM DATE, PERFORMER, TITLE, FILE, TRACK xx AUDIO, and INDEX 01 mm:ss:ff (75 fps).
 */
object CueSheetParser {
    private const val MAX_BYTES = 256 * 1024 // 256 KB guard

    fun readAndParse(context: Context, cueUri: Uri): CueSheet? {
        val bytes = runCatching {
            context.contentResolver.openInputStream(cueUri)?.use { input ->
                val buffer = ByteArray(MAX_BYTES)
                var total = 0
                while (total < MAX_BYTES) {
                    val read = input.read(buffer, total, MAX_BYTES - total)
                    if (read <= 0) break
                    total += read
                }
                buffer.copyOf(total)
            }
        }.getOrNull() ?: return null

        val text = decodeBytes(bytes)
        return parse(text)
    }

    fun parse(rawText: String): CueSheet? {
        if (rawText.isBlank()) return null

        var albumTitle = ""
        var albumPerformer = ""
        var genre = ""
        var year: Int? = null
        var currentFile = ""

        data class DraftTrack(
            val fileRef: String,
            val trackNumber: Int,
            var title: String = "",
            var artist: String = "",
            var index01Ms: Long? = null,
            var index00Ms: Long? = null
        )

        val drafts = mutableListOf<DraftTrack>()
        var currentTrack: DraftTrack? = null

        val cleanedLines = rawText
            .removePrefix("\uFEFF")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (line in cleanedLines) {
            val upper = line.uppercase()
            when {
                upper.startsWith("REM ") -> {
                    val remBody = line.substring(4).trim()
                    val remUpper = remBody.uppercase()
                    when {
                        remUpper.startsWith("GENRE ") && genre.isBlank() -> {
                            genre = unquote(remBody.substring(6).trim())
                        }
                        remUpper.startsWith("DATE ") && year == null -> {
                            val rawDate = unquote(remBody.substring(5).trim())
                            year = Regex("(19|20)\\d{2}").find(rawDate)?.value?.toIntOrNull()
                        }
                    }
                }

                upper.startsWith("FILE ") -> {
                    currentFile = parseCueFileRef(line.substring(5).trim())
                }

                upper.startsWith("TRACK ") -> {
                    val parts = line.split(Regex("\\s+"))
                    val trackNum = parts.getOrNull(1)?.toIntOrNull() ?: (drafts.size + 1)
                    val trackType = parts.getOrNull(2)?.uppercase().orEmpty()
                    if (trackType.isEmpty() || trackType == "AUDIO") {
                        currentTrack = DraftTrack(fileRef = currentFile, trackNumber = trackNum)
                        drafts += currentTrack
                    } else {
                        currentTrack = null
                    }
                }

                upper.startsWith("TITLE ") -> {
                    val value = unquote(line.substring(6).trim())
                    val track = currentTrack
                    if (track != null) {
                        track.title = value
                    } else if (albumTitle.isBlank()) {
                        albumTitle = value
                    }
                }

                upper.startsWith("PERFORMER ") -> {
                    val value = unquote(line.substring(10).trim())
                    val track = currentTrack
                    if (track != null) {
                        track.artist = value
                    } else if (albumPerformer.isBlank()) {
                        albumPerformer = value
                    }
                }

                upper.startsWith("INDEX ") -> {
                    val track = currentTrack ?: continue
                    val parts = line.split(Regex("\\s+"))
                    val idxNum = parts.getOrNull(1)
                    val timeToken = parts.getOrNull(2) ?: continue
                    val ms = parseCueTimeToMs(timeToken) ?: continue
                    when (idxNum) {
                        "01" -> track.index01Ms = ms
                        "00" -> if (track.index00Ms == null) track.index00Ms = ms
                    }
                }
            }
        }

        if (drafts.isEmpty()) return null

        // Group tracks by referenced file so clipEndMs is computed cleanly per underlying audio file
        val endMsByDraftIndex = arrayOfNulls<Long>(drafts.size)
        val indicesByFile = drafts.indices.groupBy { drafts[it].fileRef.lowercase() }
        for ((_, indices) in indicesByFile) {
            val ordered = indices.sortedBy {
                drafts[it].index01Ms ?: drafts[it].index00Ms ?: 0L
            }
            for (i in 0 until ordered.lastIndex) {
                val curIdx = ordered[i]
                val nextIdx = ordered[i + 1]
                val curStart = drafts[curIdx].index01Ms ?: drafts[curIdx].index00Ms ?: 0L
                val nextStart = drafts[nextIdx].index01Ms ?: drafts[nextIdx].index00Ms ?: curStart
                if (nextStart > curStart) {
                    endMsByDraftIndex[curIdx] = nextStart
                }
            }
        }

        val resolvedTracks = drafts.mapIndexedNotNull { idx, draft ->
            val startMs = draft.index01Ms ?: draft.index00Ms ?: return@mapIndexedNotNull null
            if (draft.fileRef.isBlank()) return@mapIndexedNotNull null
            val rawEnd = endMsByDraftIndex[idx]
            val safeEnd = if (rawEnd != null && rawEnd > startMs) rawEnd else null
            CueTrackEntry(
                fileRef = draft.fileRef,
                trackNumber = draft.trackNumber,
                title = draft.title.ifBlank { "Track ${draft.trackNumber.toString().padStart(2, '0')}" },
                artist = draft.artist.ifBlank { albumPerformer.ifBlank { "Unknown Artist" } },
                album = albumTitle.ifBlank { draft.fileRef.substringBeforeLast('.') },
                albumArtist = albumPerformer,
                genre = genre,
                year = year,
                clipStartMs = startMs.coerceAtLeast(0L),
                clipEndMs = safeEnd
            )
        }

        if (resolvedTracks.isEmpty()) return null
        return CueSheet(
            albumTitle = albumTitle,
            albumPerformer = albumPerformer,
            genre = genre,
            year = year,
            tracks = resolvedTracks
        )
    }

    /**
     * Parses `mm:ss:ff` (CD audio 75 frames/second) into milliseconds.
     */
    fun parseCueTimeToMs(token: String): Long? {
        val parts = token.trim().split(':')
        if (parts.size != 3) return null
        val minutes = parts[0].toLongOrNull() ?: return null
        val seconds = parts[1].toLongOrNull() ?: return null
        val frames = parts[2].toLongOrNull() ?: return null
        if (minutes < 0 || seconds !in 0..59 || frames !in 0..74) return null
        val frameMs = ((frames * 1000.0) / 75.0).roundToLong()
        return (minutes * 60_000L) + (seconds * 1000L) + frameMs
    }

    private fun parseCueFileRef(rest: String): String {
        if (rest.isEmpty()) return ""
        return if (rest.startsWith('"')) {
            val endQuote = rest.indexOf('"', startIndex = 1)
            if (endQuote > 1) rest.substring(1, endQuote) else rest.trim('"')
        } else {
            // Unquoted: strip trailing WAVE / MP3 / AIFF / BINARY / MOTOROLA marker if present
            val tokens = rest.split(Regex("\\s+"))
            val typeTokens = setOf("WAVE", "MP3", "AIFF", "BINARY", "MOTOROLA")
            if (tokens.size >= 2 && tokens.last().uppercase() in typeTokens) {
                tokens.dropLast(1).joinToString(" ")
            } else {
                rest
            }
        }
    }

    private fun unquote(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            trimmed.substring(1, trimmed.length - 1).trim()
        } else {
            trimmed
        }
    }

    private fun decodeBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // Handle UTF-16 LE/BE BOM or UTF-8 BOM cleanly
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        val utf8 = String(bytes, StandardCharsets.UTF_8)
        // If replacement char appears frequently, fall back to Latin-1 for legacy European CUE sheets
        val badCount = utf8.count { it == '\uFFFD' }
        return if (badCount > 0 && badCount * 20 >= utf8.length) {
            String(bytes, Charset.forName("ISO-8859-1"))
        } else {
            utf8
        }
    }
}
