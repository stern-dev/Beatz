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
        const val MAX_QUEUES = 20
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

    suspend fun removeTracksFromQueueAtIndices(queueId: Long, positions: Set<Int>) {
        if (positions.isEmpty()) return
        val current = dao.getQueueTrackIds(queueId)
        if (current.isEmpty()) return
        val queue = dao.getQueueById(queueId)
        val oldActiveIndex = (queue?.activeTrackIndex ?: 0).coerceIn(0, current.lastIndex)
        val activeTrackRemoved = oldActiveIndex in positions
        val remaining = current.filterIndexed { idx, _ -> idx !in positions }
        val newActiveIndex = when {
            remaining.isEmpty() -> 0
            activeTrackRemoved -> {
                val removedBefore = positions.count { it < oldActiveIndex }
                (oldActiveIndex - removedBefore).coerceIn(0, remaining.lastIndex)
            }
            else -> {
                val removedBefore = positions.count { it < oldActiveIndex }
                (oldActiveIndex - removedBefore).coerceIn(0, remaining.lastIndex)
            }
        }
        val newPos = if (activeTrackRemoved) 0L else (queue?.lastPositionMs ?: 0L)
        dao.replaceQueueTracks(queueId, remaining)
        dao.updateQueuePlaybackState(queueId, newActiveIndex, newPos)
    }

    suspend fun moveTracksInQueueToEdge(queueId: Long, positions: Set<Int>, toTop: Boolean) {
        if (positions.isEmpty()) return
        val current = dao.getQueueTrackIds(queueId)
        if (current.size <= 1) return
        val queue = dao.getQueueById(queueId)
        val oldActiveIndex = (queue?.activeTrackIndex ?: 0).coerceIn(0, current.lastIndex)

        val indexed = current.mapIndexed { idx, id -> idx to id }
        val selected = indexed.filter { it.first in positions }
        val unselected = indexed.filter { it.first !in positions }
        val reordered = if (toTop) selected + unselected else unselected + selected

        val newActiveIndex = reordered.indexOfFirst { it.first == oldActiveIndex }.coerceAtLeast(0)
        dao.replaceQueueTracks(queueId, reordered.map { it.second })
        dao.updateQueuePlaybackState(queueId, newActiveIndex, queue?.lastPositionMs ?: 0L)
    }

    suspend fun setRatingForTracks(trackIds: List<Long>, rating: Int) {
        val safe = rating.coerceIn(0, 5)
        trackIds.distinct().forEach { id -> dao.setTrackRating(id, safe) }
    }

    suspend fun upsertImportedTrack(
        track: TrackEntity,
        rawLrc: String? = null,
        lyricSource: String = LyricEntity.SOURCE_SIDECAR
    ): Long {
        val insertedId = dao.insertTrack(track)
        val trackId = if (insertedId != -1L) {
            insertedId
        } else {
            dao.getTrackByUri(track.contentUri)?.id ?: return -1L
        }
        if (!rawLrc.isNullOrBlank()) {
            val existingLyric = dao.getLyricsByTrackId(trackId)
            val shouldWrite = existingLyric == null ||
                LyricEntity.priorityOf(lyricSource) > LyricEntity.priorityOf(existingLyric.source) ||
                (existingLyric.source == lyricSource && existingLyric.rawLrc.isBlank())
            if (shouldWrite) {
                dao.upsertLyrics(
                    LyricEntity(
                        trackId = trackId,
                        rawLrc = rawLrc,
                        source = lyricSource
                    )
                )
            }
        }
        return trackId
    }

    suspend fun maybeUpsertScannedLyrics(
        trackId: Long,
        rawLrc: String,
        lyricSource: String
    ): Boolean {
        if (trackId <= 0L || rawLrc.isBlank()) return false
        val existingLyric = dao.getLyricsByTrackId(trackId)
        val shouldWrite = existingLyric == null ||
            LyricEntity.priorityOf(lyricSource) > LyricEntity.priorityOf(existingLyric.source)
        if (!shouldWrite) return false
        dao.upsertLyrics(
            LyricEntity(
                trackId = trackId,
                rawLrc = rawLrc,
                source = lyricSource
            )
        )
        return true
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

    suspend fun setTrackRating(trackId: Long, rating: Int) {
        dao.setTrackRating(trackId = trackId, rating = rating.coerceIn(0, 5))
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
            dao.upsertLyrics(
                LyricEntity(
                    trackId = trackId,
                    rawLrc = rawLrc,
                    source = LyricEntity.SOURCE_MANUAL
                )
            )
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

    suspend fun getTrackById(trackId: Long): TrackEntity? = dao.getTrackById(trackId)

    // --- Smart Playlists ---
    val smartPlaylists: Flow<List<com.example.data.local.SmartPlaylistEntity>> = dao.observeAllSmartPlaylists()

    suspend fun createSmartPlaylist(name: String, rulesJson: String, matchAll: Boolean): Long {
        return dao.insertSmartPlaylist(
            com.example.data.local.SmartPlaylistEntity(
                name = name.trim().ifEmpty { "Smart List" },
                rulesJson = rulesJson,
                matchAll = matchAll
            )
        )
    }

    suspend fun updateSmartPlaylist(id: Long, name: String, rulesJson: String, matchAll: Boolean) {
        dao.updateSmartPlaylist(id, name.trim().ifEmpty { "Smart List" }, rulesJson, matchAll)
    }

    suspend fun deleteSmartPlaylist(id: Long) {
        dao.deleteSmartPlaylistById(id)
    }

    // --- Queue Undo Snapshots ---
    val queueSnapshots: Flow<List<com.example.data.local.QueueSnapshotEntity>> = dao.observeQueueSnapshots()

    suspend fun captureQueueSnapshot(queueId: Long, reason: String): Long? {
        val queue = dao.getQueueById(queueId) ?: return null
        val ids = dao.getQueueTrackIds(queueId)
        if (ids.isEmpty()) return null
        val snapId = dao.insertQueueSnapshot(
            com.example.data.local.QueueSnapshotEntity(
                queueId = queueId,
                queueName = queue.name,
                reason = reason,
                trackIdsCsv = ids.joinToString(","),
                activeTrackIndex = queue.activeTrackIndex.coerceIn(0, (ids.size - 1).coerceAtLeast(0))
            )
        )
        dao.pruneQueueSnapshots()
        return snapId
    }

    suspend fun restoreQueueSnapshot(snapshot: com.example.data.local.QueueSnapshotEntity): Boolean {
        val targetQueue = dao.getQueueById(snapshot.queueId) ?: return false
        val allIds = dao.getAllTracksOnce().map { it.id }.toSet()
        val restoredIds = snapshot.trackIdsCsv
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in allIds }
        val safeIdx = if (restoredIds.isEmpty()) 0 else snapshot.activeTrackIndex.coerceIn(0, restoredIds.lastIndex)
        dao.replaceQueueTracks(targetQueue.id, restoredIds)
        dao.updateQueuePlaybackState(targetQueue.id, safeIdx, 0L)
        return true
    }

    suspend fun deleteQueueSnapshot(id: Long) {
        dao.deleteQueueSnapshotById(id)
    }

    // --- Queue Clone / Merge / Save as Playlist ---
    suspend fun cloneQueue(sourceQueueId: Long, newName: String): Result<Long> {
        val ids = dao.getQueueTrackIds(sourceQueueId)
        val createRes = createQueue(newName)
        val newId = createRes.getOrElse { return createRes }
        if (ids.isNotEmpty()) {
            dao.replaceQueueTracks(newId, ids)
        }
        return Result.success(newId)
    }

    suspend fun mergeQueueInto(sourceQueueId: Long, targetQueueId: Long): Int {
        if (sourceQueueId == targetQueueId) return 0
        val sourceIds = dao.getQueueTrackIds(sourceQueueId)
        if (sourceIds.isEmpty()) return 0
        val targetIds = dao.getQueueTrackIds(targetQueueId)
        val toAdd = sourceIds.filterNot { it in targetIds }
        if (toAdd.isNotEmpty()) {
            dao.replaceQueueTracks(targetQueueId, targetIds + toAdd)
        }
        return toAdd.size
    }

    suspend fun saveQueueAsPlaylist(queueId: Long, playlistName: String): Long {
        val ids = dao.getQueueTrackIds(queueId)
        val playlistId = createPlaylist(playlistName.trim().ifEmpty { "Queue Playlist" })
        if (ids.isNotEmpty()) {
            dao.replacePlaylistTracks(playlistId, ids)
        }
        return playlistId
    }

    // --- Playlist Reorder & Sort ---
    suspend fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val current = dao.getPlaylistTrackIds(playlistId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        dao.replacePlaylistTracks(playlistId, current)
    }

    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        dao.replacePlaylistTracks(playlistId, trackIds)
    }

    // --- Extended Tags & Position Memory ---
    suspend fun updateTrackExtendedTags(
        trackId: Long,
        title: String?,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        trackNumber: Int?,
        albumArtist: String?
    ) {
        dao.updateTrackExtendedOverrides(
            trackId = trackId,
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            artist = artist?.trim()?.takeIf { it.isNotEmpty() },
            album = album?.trim()?.takeIf { it.isNotEmpty() },
            genre = genre?.trim()?.takeIf { it.isNotEmpty() },
            year = year?.takeIf { it in 1000..2100 },
            trackNumber = trackNumber?.takeIf { it > 0 },
            albumArtist = albumArtist?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    suspend fun batchUpdateExtendedTags(
        trackIds: List<Long>,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        albumArtist: String?
    ) {
        if (trackIds.isEmpty()) return
        artist?.trim()?.takeIf { it.isNotEmpty() }?.let { dao.batchUpdateArtist(trackIds, it) }
        album?.trim()?.takeIf { it.isNotEmpty() }?.let { dao.batchUpdateAlbum(trackIds, it) }
        genre?.trim()?.takeIf { it.isNotEmpty() }?.let { dao.batchUpdateGenre(trackIds, it) }
        year?.takeIf { it in 1000..2100 }?.let { dao.batchUpdateYear(trackIds, it) }
        albumArtist?.trim()?.takeIf { it.isNotEmpty() }?.let { dao.batchUpdateAlbumArtist(trackIds, it) }
    }

    suspend fun saveTrackPosition(trackId: Long, positionMs: Long, durationMs: Long) {
        val safePos = if (durationMs > 0L && positionMs >= (durationMs * 0.97f).toLong()) 0L
        else positionMs.coerceAtLeast(0L)
        dao.updateTrackSavedPosition(trackId, safePos)
    }

    suspend fun setTrackRememberPositionOverride(trackId: Long, override: Boolean?) {
        dao.setTrackRememberPositionOverride(trackId, override)
    }

    // --- Full Local Backup & Restore ---
    suspend fun exportBackupJson(prefs: com.example.data.preferences.PlayerPreferences): String {
        val tracks = dao.getAllTracksOnce()
        val trackMap = tracks.associateBy { it.id }
        val queues = dao.getAllQueues().map { q ->
            val ids = dao.getQueueTrackIds(q.id)
            QueueWithTracks(q, ids.mapNotNull { trackMap[it] })
        }
        val playlists = dao.getAllPlaylistsOnce().map { p ->
            val ids = dao.getPlaylistTrackIds(p.id)
            PlaylistWithTracks(p, ids.mapNotNull { trackMap[it] })
        }
        val smartPlaylists = dao.getAllSmartPlaylistsOnce()
        val lyrics = dao.getAllLyricsOnce()
        val bookmarks = dao.getAllBookmarksOnce()
        val history = dao.getAllPlayHistoryOnce()
        return com.example.data.power.BeatzBackupManager.exportToJson(
            tracks = tracks,
            queues = queues,
            playlists = playlists,
            smartPlaylists = smartPlaylists,
            lyrics = lyrics,
            bookmarks = bookmarks,
            history = history,
            prefs = prefs
        )
    }

    suspend fun restoreBackup(
        payload: com.example.data.power.BeatzBackupPayload,
        replaceExisting: Boolean
    ): String {
        val existingTracks = dao.getAllTracksOnce()
        val idByUri = existingTracks.associate { it.contentUri to it.id }.toMutableMap()

        var restoredTracks = 0
        payload.tracks.forEach { rec ->
            val id = idByUri[rec.contentUri] ?: return@forEach
            dao.updateTrackExtendedOverrides(
                trackId = id,
                title = rec.overrideTitle,
                artist = rec.overrideArtist,
                album = rec.overrideAlbum,
                genre = rec.overrideGenre,
                year = rec.overrideYear,
                trackNumber = rec.overrideTrackNumber,
                albumArtist = rec.overrideAlbumArtist
            )
            dao.restoreTrackState(
                trackId = id,
                isFavorite = rec.isFavorite,
                playCount = rec.playCount,
                lastPlayedAt = rec.lastPlayedAt,
                savedPositionMs = rec.savedPositionMs,
                rememberOverride = rec.rememberPositionOverride
            )
            dao.setTrackRating(trackId = id, rating = rec.rating.coerceIn(0, 5))
            restoredTracks++
        }

        if (replaceExisting) {
            dao.clearAllQueues()
            dao.clearAllPlaylists()
            dao.clearAllSmartPlaylists()
            dao.clearAllLyrics()
            dao.clearAllBookmarks()
            dao.clearAllPlayHistory()
        }

        val currentQueues = dao.getAllQueues()
        var queueOrder = currentQueues.size
        payload.queues.take((MAX_QUEUES - if (replaceExisting) 0 else currentQueues.size).coerceAtLeast(0)).forEach { q ->
            val qId = dao.insertQueue(
                QueueEntity(
                    name = q.name.ifBlank { "Queue" },
                    sortOrder = if (replaceExisting) q.sortOrder else queueOrder++,
                    activeTrackIndex = q.activeTrackIndex,
                    lastPositionMs = q.lastPositionMs,
                    isDefault = replaceExisting && q.isDefault
                )
            )
            val ids = q.trackUris.mapNotNull { idByUri[it] }
            if (ids.isNotEmpty()) {
                dao.replaceQueueTracks(qId, ids)
            }
        }
        ensureDefaultQueues()

        payload.playlists.forEach { p ->
            val pId = dao.insertPlaylist(PlaylistEntity(name = p.name.ifBlank { "Playlist" }, createdAt = p.createdAt))
            val ids = p.trackUris.mapNotNull { idByUri[it] }
            if (ids.isNotEmpty()) dao.replacePlaylistTracks(pId, ids)
        }

        payload.smartPlaylists.forEach { sp ->
            dao.insertSmartPlaylist(sp.copy(id = 0L))
        }

        payload.lyrics.forEach { l ->
            val id = idByUri[l.trackUri] ?: return@forEach
            dao.upsertLyrics(
                LyricEntity(
                    trackId = id,
                    rawLrc = l.rawLrc,
                    updatedAt = l.updatedAt,
                    source = l.source
                )
            )
        }

        payload.bookmarks.forEach { b ->
            val id = idByUri[b.trackUri] ?: return@forEach
            dao.insertBookmark(
                TrackBookmarkEntity(trackId = id, positionMs = b.positionMs, note = b.note, createdAt = b.createdAt)
            )
        }

        payload.history.forEach { h ->
            val id = idByUri[h.trackUri] ?: return@forEach
            dao.insertPlayHistory(PlayHistoryEntity(trackId = id, playedAt = h.playedAt, durationMs = h.durationMs))
        }

        return "Restored $restoredTracks track profiles, ${payload.playlists.size} playlists & ${payload.lyrics.size} lyrics"
    }

    suspend fun getAllTracksOnce(): List<TrackEntity> = dao.getAllTracksOnce()

    suspend fun updateTrackReplayGain(
        trackId: Long,
        trackGainDb: Float?,
        albumGainDb: Float?,
        peak: Float?,
        analyzedAt: Long?
    ) {
        dao.updateTrackReplayGain(trackId, trackGainDb, albumGainDb, peak, analyzedAt)
    }

    suspend fun updateTracksAlbumReplayGain(trackIds: List<Long>, albumGainDb: Float?) {
        if (trackIds.isNotEmpty()) {
            dao.updateTracksAlbumReplayGain(trackIds, albumGainDb)
        }
    }

    suspend fun clearAllReplayGain() {
        dao.clearAllReplayGain()
    }
}

