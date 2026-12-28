package com.example.data.power

import com.example.data.local.TrackEntity
import java.util.Locale

data class M3uEntry(
    val location: String,
    val title: String? = null,
    val artist: String? = null
)

data class M3uMatchResult(
    val playlistName: String,
    val matchedTrackIds: List<Long>,
    val unmatchedCount: Int
)

object M3uPlaylistCodec {
    fun exportToM3u(playlistName: String, tracks: List<TrackEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        sb.appendLine("#PLAYLIST:${playlistName.trim().ifEmpty { "Beatz Playlist" }}")
        tracks.forEach { track ->
            val seconds = (track.durationMs / 1000L).coerceAtLeast(0L)
            sb.appendLine("#EXTINF:$seconds,${track.displayArtist} - ${track.displayTitle}")
            sb.appendLine(track.contentUri.ifBlank { track.fileName })
        }
        return sb.toString()
    }

    fun parseAndMatch(
        rawContent: String,
        fallbackName: String,
        library: List<TrackEntity>
    ): M3uMatchResult {
        var playlistName = fallbackName.substringBeforeLast('.').trim().ifEmpty { "Imported Playlist" }
        var pendingTitle: String? = null
        var pendingArtist: String? = null
        val entries = mutableListOf<M3uEntry>()

        rawContent.lineSequence().forEach { rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) return@forEach
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val name = line.substringAfter(":").trim()
                    if (name.isNotEmpty()) playlistName = name
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val meta = line.substringAfter(",", "").trim()
                    if (meta.contains(" - ")) {
                        pendingArtist = meta.substringBefore(" - ").trim()
                        pendingTitle = meta.substringAfter(" - ").trim()
                    } else if (meta.isNotEmpty()) {
                        pendingTitle = meta
                        pendingArtist = null
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    entries += M3uEntry(location = line, title = pendingTitle, artist = pendingArtist)
                    pendingTitle = null
                    pendingArtist = null
                }
            }
        }

        val byUri = library.associateBy { it.contentUri.lowercase(Locale.ROOT) }
        val byFileName = library.groupBy { it.fileName.lowercase(Locale.ROOT) }
        val byTitleArtist = library.associateBy {
            "${norm(it.displayTitle)}|${norm(it.displayArtist)}"
        }
        val byTitle = library.groupBy { norm(it.displayTitle) }

        val matched = mutableListOf<Long>()
        var unmatched = 0

        entries.forEach { entry ->
            val locLower = entry.location.lowercase(Locale.ROOT)
            val fileNameCandidate = entry.location
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .substringAfterLast("%2F")
                .substringAfterLast("%2f")
                .lowercase(Locale.ROOT)

            val hit = byUri[locLower]
                ?: byFileName[fileNameCandidate]?.firstOrNull()
                ?: if (!entry.title.isNullOrBlank()) {
                    val key = "${norm(entry.title)}|${norm(entry.artist.orEmpty())}"
                    byTitleArtist[key] ?: byTitle[norm(entry.title)]?.firstOrNull()
                } else {
                    null
                }

            if (hit != null) {
                matched += hit.id
            } else {
                unmatched++
            }
        }

        return M3uMatchResult(
            playlistName = playlistName,
            matchedTrackIds = matched.distinct(),
            unmatchedCount = unmatched
        )
    }

    private fun norm(s: String): String =
        s.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()
}
