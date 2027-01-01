package com.example.data.lyrics

import java.util.Locale

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

object LrcParser {
    private val lineTimestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(rawLrc: String?): List<LyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()
        val parsed = mutableListOf<LyricLine>()
        var hasTimestamps = false

        rawLrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = lineTimestampRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                hasTimestamps = true
                val content = trimmed.replace(lineTimestampRegex, "").trim()
                matches.forEach { match ->
                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues[3]
                    val ms = when (fracStr.length) {
                        0 -> 0L
                        1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                        2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                        else -> fracStr.take(3).toLongOrNull() ?: 0L
                    }
                    val totalMs = (min * 60_000L) + (sec * 1_000L) + ms
                    if (content.isNotEmpty()) {
                        parsed.add(LyricLine(totalMs, content))
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                // Plain lyric line fallback
                parsed.add(LyricLine(timestampMs = -1L, text = trimmed))
            }
        }

        return if (hasTimestamps) {
            parsed.filter { it.timestampMs >= 0L }.sortedBy { it.timestampMs }
        } else {
            parsed
        }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || lines.first().timestampMs < 0L) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= positionMs + 120L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun formatTag(positionMs: Long): String {
        val safe = positionMs.coerceAtLeast(0L)
        val minutes = (safe / 60_000L)
        val seconds = (safe % 60_000L) / 1_000L
        val centiseconds = (safe % 1_000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
    }

    fun formatDuration(durationMs: Long): String {
        val safe = durationMs.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun toSyncDrafts(rawLrc: String): List<LrcSyncLine> {
        if (rawLrc.isBlank()) return emptyList()
        val drafts = mutableListOf<LrcSyncLine>()
        rawLrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val firstMatch = lineTimestampRegex.find(trimmed)
            if (firstMatch != null) {
                val content = trimmed.replace(lineTimestampRegex, "").trim()
                if (content.isEmpty()) return@forEach
                val min = firstMatch.groupValues[1].toLongOrNull() ?: 0L
                val sec = firstMatch.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = firstMatch.groupValues[3]
                val ms = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                drafts.add(LrcSyncLine(text = content, timestampMs = (min * 60_000L) + (sec * 1_000L) + ms))
            } else if (!trimmed.startsWith("[")) {
                drafts.add(LrcSyncLine(text = trimmed, timestampMs = null))
            }
        }
        return drafts
    }

    fun serializeSyncDrafts(drafts: List<LrcSyncLine>): String {
        val stamped = drafts.filter { it.timestampMs != null }.sortedBy { it.timestampMs }
        val unstamped = drafts.filter { it.timestampMs == null }
        return buildString {
            stamped.forEachIndexed { idx, line ->
                if (idx > 0) append('\n')
                append(formatTag(line.timestampMs!!))
                append(' ')
                append(line.text.trim())
            }
            unstamped.forEach { line ->
                if (isNotEmpty()) append('\n')
                append(line.text.trim())
            }
        }
    }

    fun formatLrcDocument(
        drafts: List<LrcSyncLine>,
        title: String,
        artist: String,
        album: String
    ): String {
        val body = serializeSyncDrafts(drafts)
        return buildString {
            if (title.isNotBlank()) append("[ti:${title.trim()}]\n")
            if (artist.isNotBlank()) append("[ar:${artist.trim()}]\n")
            if (album.isNotBlank()) append("[al:${album.trim()}]\n")
            append("[by:Beatz LRC Sync Studio]\n")
            if (body.isNotEmpty()) append(body)
        }
    }

    fun shiftTimestamps(drafts: List<LrcSyncLine>, deltaMs: Long): List<LrcSyncLine> {
        return drafts.map { line ->
            val ts = line.timestampMs
            if (ts == null) line else line.copy(timestampMs = (ts + deltaMs).coerceAtLeast(0L))
        }
    }
}

data class LrcSyncLine(
    val text: String,
    val timestampMs: Long? = null
)
