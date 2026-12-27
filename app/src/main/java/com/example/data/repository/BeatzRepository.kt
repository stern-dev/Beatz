package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.BeatzDao
import com.example.data.local.LyricEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueEntity
import com.example.data.local.QueueWithTracks
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class BeatzRepository(private val dao: BeatzDao) {
    companion object {
        const val MAX_QUEUES = 10
    }

    val allTracks: Flow<List<TrackEntity>> = dao.observeAllTracks()

    val lyricsByTrackId: Flow<Map<Long, String>> = dao.observeAllLyrics().map { list ->
        list.associate { it.trackId to it.rawLrc }
    }

    val bookmarksByTrackId: Flow<Map<Long, List<TrackBookmarkEntity>>> = dao.observeAllBookmarks().map { list ->
        list.groupBy { it.trackId }
    }

    val playHistory: Flow<List<PlayHistoryEntity>> = dao.observeAllPlayHistory()

    val queuesWithTracks: Flow<List<QueueWithTracks>> = combine(
        dao.observeAllQueues(),
        dao.observeAllQueueTrackLinks(),
        dao.observeAllTracks()
    ) { queues, links, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val grouped = links.groupBy { it.queueId }
        queues.map { queue ->
            val orderedTracks = grouped[queue.id]
                .orEmpty()
                .sortedBy { it.position }
                .mapNotNull { trackMap[it.trackId] }
            QueueWithTracks(queue = queue, tracks = orderedTracks)
        }
    }

    val playlistsWithTracks: Flow<List<PlaylistWithTracks>> = combine(
        dao.observeAllPlaylists(),
        dao.observeAllPlaylistTrackLinks(),
        dao.observeAllTracks()
    ) { playlists, links, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val grouped = links.groupBy { it.playlistId }
        playlists.map { playlist ->
            val orderedTracks = grouped[playlist.id]
                .orEmpty()
                .sortedBy { it.position }
                .mapNotNull { trackMap[it.trackId] }
            PlaylistWithTracks(playlist = playlist, tracks = orderedTracks)
        }
    }

    suspend fun ensureDefaultQueues(): List<QueueEntity> {
        val existing = dao.getAllQueues()
        if (existing.isNotEmpty()) return existing
        val defaults = listOf("Main", "Focus", "Workout")
        defaults.forEachIndexed { idx, name ->
            dao.insertQueue(
                QueueEntity(
                    name = name,
                    sortOrder = idx,
                    activeTrackIndex = 0,
                    lastPositionMs = 0L,
                    isDefault = idx == 0
                )
            )
        }
        return dao.getAllQueues()
    }

    suspend fun createQueue(name: String): Result<Long> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Queue name cannot be empty."))
        val count = dao.getQueueCount()
        if (count >= MAX_QUEUES) {
            return Result.failure(IllegalStateException("Maximum of $MAX_QUEUES queues reached."))
        }
        val id = dao.insertQueue(
            QueueEntity(
                name = trimmed,
                sortOrder = count,
                activeTrackIndex = 0,
                lastPositionMs = 0L,
                isDefault = false
            )
        )
        return Result.success(id)
    }

    suspend fun renameQueue(queueId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renameQueue(queueId, trimmed)
        }
    }

    suspend fun deleteQueue(queueId: Long): Boolean {
        val count = dao.getQueueCount()
        if (count <= 1) return false
        dao.deleteQueueById(queueId)
        return true
    }

    suspend fun saveQueuePlaybackState(queueId: Long, activeIndex: Int, positionMs: Long) {
        if (queueId <= 0L) return
        dao.updateQueuePlaybackState(
            queueId = queueId,
            index = activeIndex.coerceAtLeast(0),
            positionMs = positionMs.coerceAtLeast(0L)
        )
    }

    suspend fun getQueueById(queueId: Long): QueueEntity? = dao.getQueueById(queueId)

    suspend fun addTracksToQueue(queueId: Long, trackIds: List<Long>, insertNext: Boolean = false) {
        if (trackIds.isEmpty()) return
        val current = dao.getQueueTrackIds(queueId).toMutableList()
        if (insertNext) {
            val queue = dao.getQueueById(queueId)
            val insertAt = ((queue?.activeTrackIndex ?: 0) + 1).coerceIn(0, current.size)
            current.addAll(insertAt, trackIds)
        } else {
            current.addAll(trackIds)
        }
        dao.replaceQueueTracks(queueId, current)
    }

    suspend fun replaceQueueTracks(queueId: Long, trackIds: List<Long>, activeIndex: Int = 0, positionMs: Long = 0L) {
        dao.replaceQueueTracks(queueId, trackIds)
        dao.updateQueuePlaybackState(queueId, activeIndex.coerceAtLeast(0), positionMs.coerceAtLeast(0L))
    }

    suspend fun removeTrackFromQueue(queueId: Long, position: Int) {
        val current = dao.getQueueTrackIds(queueId).toMutableList()
        if (position !in current.indices) return
        current.removeAt(position)
        val queue = dao.getQueueById(queueId)
        val oldIndex = queue?.activeTrackIndex ?: 0
        val newIndex = when {
            current.isEmpty() -> 0
            position < oldIndex -> (oldIndex - 1).coerceAtLeast(0)
            position == oldIndex -> oldIndex.coerceAtMost(current.lastIndex)
            else -> oldIndex
        }
        val newPos = if (position == oldIndex) 0L else (queue?.lastPositionMs ?: 0L)
        dao.replaceQueueTracks(queueId, current)
        dao.updateQueuePlaybackState(queueId, newIndex, newPos)
    }

    suspend fun moveTrackInQueue(queueId: Long, fromIndex: Int, toIndex: Int) {
        val current = dao.getQueueTrackIds(queueId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        val queue = dao.getQueueById(queueId)
        val activeIndex = queue?.activeTrackIndex ?: 0
        val newActiveIndex = when {
            activeIndex == fromIndex -> toIndex
            fromIndex < activeIndex && toIndex >= activeIndex -> activeIndex - 1
            fromIndex > activeIndex && toIndex <= activeIndex -> activeIndex + 1
            else -> activeIndex
        }
        dao.replaceQueueTracks(queueId, current)
        dao.updateQueuePlaybackState(queueId, newActiveIndex, queue?.lastPositionMs ?: 0L)
    }

    suspend fun clearQueue(queueId: Long) {
        dao.clearQueueTracks(queueId)
        dao.updateQueuePlaybackState(queueId, 0, 0L)
    }

    suspend fun upsertImportedTrack(track: TrackEntity, rawLrc: String? = null): Long {
        val insertedId = dao.insertTrack(track)
        val trackId = if (insertedId != -1L) {
            insertedId
        } else {
            dao.getTrackByUri(track.contentUri)?.id ?: return -1L
        }
        if (!rawLrc.isNullOrBlank()) {
            val existingLyric = dao.getLyricsByTrackId(trackId)
            if (existingLyric == null) {
                dao.upsertLyrics(LyricEntity(trackId = trackId, rawLrc = rawLrc))
            }
        }
        return trackId
    }

    suspend fun updateTrackTags(trackId: Long, title: String?, artist: String?, album: String?) {
        dao.updateTrackOverrides(
            trackId = trackId,
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            artist = artist?.trim()?.takeIf { it.isNotEmpty() },
            album = album?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    suspend fun batchUpdateTrackTags(trackIds: List<Long>, artist: String?, album: String?) {
        if (trackIds.isEmpty()) return
        val cleanArtist = artist?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAlbum = album?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanArtist != null) dao.batchUpdateArtist(trackIds, cleanArtist)
        if (cleanAlbum != null) dao.batchUpdateAlbum(trackIds, cleanAlbum)
    }

    suspend fun deleteTracks(trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        dao.deleteTracksByIds(trackIds)
    }

    suspend fun removeMissingTracks(context: Context): Int {
        val tracks = dao.getAllTracksOnce()
        val missingIds = tracks.filter { track ->
            val raw = track.contentUri
            if (raw.isBlank()) return@filter true
            if (raw.startsWith("android.resource://")) return@filter false
            val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return@filter true
            if (uri.scheme == "file") {
                val path = uri.path ?: return@filter true
                return@filter !java.io.File(path).exists()
            }
            val exists = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            !exists
        }.map { it.id }

        if (missingIds.isNotEmpty()) {
            dao.deleteTracksByIds(missingIds)
        }
        return missingIds.size
    }

    suspend fun updateTrackArtwork(trackId: Long, artworkUri: String?) {
        dao.updateTrackArtwork(trackId = trackId, artworkUri = artworkUri)
    }

    suspend fun setTrackFavorite(trackId: Long, isFavorite: Boolean) {
        dao.setTrackFavorite(trackId = trackId, isFavorite = isFavorite)
    }

    suspend fun recordTrackPlay(trackId: Long) {
        val now = System.currentTimeMillis()
        val track = dao.getTrackById(trackId)
        dao.recordTrackPlay(trackId = trackId, timestamp = now)
        if (track != null) {
            dao.insertPlayHistory(
                PlayHistoryEntity(
                    trackId = trackId,
                    playedAt = now,
                    durationMs = track.durationMs.coerceAtLeast(0L)
                )
            )
        }
    }

    suspend fun updateQueueAudioSettings(
        queueId: Long,
        speed: Float?,
        pitch: Float?,
        eqEnabled: Boolean?,
        eqPreset: String?,
        eqBandsDb: String?,
        bassBoost: Int?,
        virtualizer: Int?,
        loudnessMb: Int?
    ) {
        if (queueId <= 0L) return
        dao.updateQueueAudioSettings(
            queueId = queueId,
            speed = speed,
            pitch = pitch,
            eqEnabled = eqEnabled,
            eqPreset = eqPreset,
            eqBandsDb = eqBandsDb,
            bassBoost = bassBoost,
            virtualizer = virtualizer,
            loudnessMb = loudnessMb
        )
    }

    suspend fun addBookmark(trackId: Long, positionMs: Long, note: String): Long {
        val cleanNote = note.trim().ifEmpty { "Bookmark" }
        return dao.insertBookmark(
            TrackBookmarkEntity(
                trackId = trackId,
                positionMs = positionMs.coerceAtLeast(0L),
                note = cleanNote
            )
        )
    }

    suspend fun deleteBookmark(bookmarkId: Long) {
        dao.deleteBookmarkById(bookmarkId)
    }

    suspend fun saveLyrics(trackId: Long, rawLrc: String) {
        if (rawLrc.isBlank()) {
            dao.deleteLyrics(trackId)
        } else {
            dao.upsertLyrics(LyricEntity(trackId = trackId, rawLrc = rawLrc))
        }
    }

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) dao.renamePlaylist(playlistId, trimmed)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        if (trackIds.isEmpty()) return
        val existing = dao.getPlaylistTrackIds(playlistId)
        val merged = existing + trackIds.filterNot { it in existing }
        dao.replacePlaylistTracks(playlistId, merged)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, position: Int) {
        val current = dao.getPlaylistTrackIds(playlistId).toMutableList()
        if (position !in current.indices) return
        current.removeAt(position)
        dao.replacePlaylistTracks(playlistId, current)
    }

    suspend fun getQueueTrackIds(queueId: Long): List<Long> = dao.getQueueTrackIds(queueId)
}
