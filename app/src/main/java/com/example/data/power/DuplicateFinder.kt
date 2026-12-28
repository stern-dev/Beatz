package com.example.data.power

import com.example.data.local.TrackEntity
import java.util.Locale
import kotlin.math.roundToLong

data class DuplicateGroup(
    val key: String,
    val label: String,
    val reason: String,
    val tracks: List<TrackEntity>
) {
    val preferredTrack: TrackEntity
        get() = tracks.sortedWith(
            compareByDescending<TrackEntity> { it.isFavorite }
                .thenByDescending { it.playCount }
                .thenByDescending { it.durationMs }
                .thenBy { it.id }
        ).first()

    val extraTracks: List<TrackEntity>
        get() {
            val keepId = preferredTrack.id
            return tracks.filterNot { it.id == keepId }
        }
}

object DuplicateFinder {
    fun findDuplicates(tracks: List<TrackEntity>): List<DuplicateGroup> {
        if (tracks.size < 2) return emptyList()

        val byTitleArtist = tracks.groupBy { track ->
            val t = normalize(track.displayTitle)
            val a = normalize(track.displayArtist)
            "$t|$a"
        }.filter { (k, list) ->
            !k.startsWith("|") && list.size > 1
        }

        val usedTrackIds = byTitleArtist.values.flatten().map { it.id }.toSet()

        val byFileDuration = tracks
            .filterNot { it.id in usedTrackIds }
            .groupBy { track ->
                val fn = normalize(track.fileName.substringBeforeLast('.'))
                val durBucket = (track.durationMs / 2000.0).roundToLong()
                "$fn|$durBucket"
            }.filter { (k, list) ->
                !k.startsWith("|") && list.size > 1
            }

        val groups = mutableListOf<DuplicateGroup>()
        byTitleArtist.forEach { (key, list) ->
            val first = list.first()
            groups += DuplicateGroup(
                key = "ta:$key",
                label = "${first.displayTitle} — ${first.displayArtist}",
                reason = "Matching title & artist",
                tracks = list.sortedBy { it.id }
            )
        }
        byFileDuration.forEach { (key, list) ->
            val first = list.first()
            groups += DuplicateGroup(
                key = "fd:$key",
                label = first.fileName,
                reason = "Matching filename & duration",
                tracks = list.sortedBy { it.id }
            )
        }
        return groups.sortedByDescending { it.tracks.size }
    }

    fun findQueueDuplicatePositions(tracks: List<TrackEntity>): List<Int> {
        val seenIds = mutableSetOf<Long>()
        val seenSignatures = mutableSetOf<String>()
        val dupPositions = mutableListOf<Int>()
        tracks.forEachIndexed { index, track ->
            val sig = "${normalize(track.displayTitle)}|${normalize(track.displayArtist)}"
            val isIdDup = !seenIds.add(track.id)
            val isSigDup = !sig.startsWith("|") && !seenSignatures.add(sig)
            if (isIdDup || isSigDup) {
                dupPositions += index
            }
        }
        return dupPositions
    }

    private fun normalize(raw: String): String {
        return raw
            .lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
