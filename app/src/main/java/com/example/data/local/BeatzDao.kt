package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class QueueTrackJoined(
    val queueId: Long,
    val position: Int,
    val trackId: Long
)

data class PlaylistTrackJoined(
    val playlistId: Long,
    val position: Int,
    val trackId: Long
)

@Dao
interface BeatzDao {
    // --- Tracks ---
    @Query("SELECT * FROM tracks ORDER BY folderName ASC, title ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :trackId LIMIT 1")
    suspend fun getTrackById(trackId: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE contentUri = :uri LIMIT 1")
    suspend fun getTrackByUri(uri: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrack(track: TrackEntity): Long

    @Query(
        "UPDATE tracks SET overrideTitle = :title, overrideArtist = :artist, overrideAlbum = :album WHERE id = :trackId"
    )
    suspend fun updateTrackOverrides(trackId: Long, title: String?, artist: String?, album: String?)

    @Query("UPDATE tracks SET artworkUri = :artworkUri WHERE id = :trackId")
    suspend fun updateTrackArtwork(trackId: Long, artworkUri: String?)

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
    suspend fun setTrackFavorite(trackId: Long, isFavorite: Boolean)

    @Query("UPDATE tracks SET rating = :rating WHERE id = :trackId")
    suspend fun setTrackRating(trackId: Long, rating: Int)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :trackId")
    suspend fun recordTrackPlay(trackId: Long, timestamp: Long)

    @Query("SELECT * FROM tracks ORDER BY folderName ASC, title ASC")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("UPDATE tracks SET overrideArtist = :artist WHERE id IN (:trackIds)")
    suspend fun batchUpdateArtist(trackIds: List<Long>, artist: String)

    @Query("UPDATE tracks SET overrideAlbum = :album WHERE id IN (:trackIds)")
    suspend fun batchUpdateAlbum(trackIds: List<Long>, album: String)

    @Query(
        """
        UPDATE tracks SET
            replayGainTrackDb = :trackGainDb,
            replayGainAlbumDb = :albumGainDb,
            replayGainPeak = :peak,
            loudnessAnalyzedAt = :analyzedAt
        WHERE id = :trackId
        """
    )
    suspend fun updateTrackReplayGain(
        trackId: Long,
        trackGainDb: Float?,
        albumGainDb: Float?,
        peak: Float?,
        analyzedAt: Long?
    )

    @Query(
        "UPDATE tracks SET replayGainAlbumDb = :albumGainDb WHERE id IN (:trackIds)"
    )
    suspend fun updateTracksAlbumReplayGain(trackIds: List<Long>, albumGainDb: Float?)

    @Query(
        "UPDATE tracks SET replayGainTrackDb = NULL, replayGainAlbumDb = NULL, replayGainPeak = NULL, loudnessAnalyzedAt = NULL"
    )
    suspend fun clearAllReplayGain()

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteTrackById(trackId: Long)

    @Query("DELETE FROM tracks WHERE id IN (:trackIds)")
    suspend fun deleteTracksByIds(trackIds: List<Long>)

    // --- Queues ---
    @Query("SELECT * FROM queues ORDER BY sortOrder ASC, id ASC")
    fun observeAllQueues(): Flow<List<QueueEntity>>

    @Query("SELECT * FROM queues ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllQueues(): List<QueueEntity>

    @Query("SELECT * FROM queues WHERE id = :queueId LIMIT 1")
    suspend fun getQueueById(queueId: Long): QueueEntity?

    @Query("SELECT COUNT(*) FROM queues")
    suspend fun getQueueCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertQueue(queue: QueueEntity): Long

    @Query("UPDATE queues SET name = :name WHERE id = :queueId")
    suspend fun renameQueue(queueId: Long, name: String)

    @Query("UPDATE queues SET activeTrackIndex = :index, lastPositionMs = :positionMs WHERE id = :queueId")
    suspend fun updateQueuePlaybackState(queueId: Long, index: Int, positionMs: Long)

    @Query(
        """
        UPDATE queues SET
            savedSpeed = :speed,
            savedPitch = :pitch,
            savedEqEnabled = :eqEnabled,
            savedEqPreset = :eqPreset,
            savedEqBandsDb = :eqBandsDb,
            savedBassBoost = :bassBoost,
            savedVirtualizer = :virtualizer,
            savedLoudnessMb = :loudnessMb
        WHERE id = :queueId
        """
    )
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
    )

    @Query("DELETE FROM queues WHERE id = :queueId")
    suspend fun deleteQueueById(queueId: Long)

    @Query("SELECT queueId, position, trackId FROM queue_tracks ORDER BY queueId ASC, position ASC")
    fun observeAllQueueTrackLinks(): Flow<List<QueueTrackJoined>>

    @Query("SELECT trackId FROM queue_tracks WHERE queueId = :queueId ORDER BY position ASC")
    suspend fun getQueueTrackIds(queueId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueTracks(entries: List<QueueTrackEntity>)

    @Query("DELETE FROM queue_tracks WHERE queueId = :queueId")
    suspend fun clearQueueTracks(queueId: Long)

    @Transaction
    suspend fun replaceQueueTracks(queueId: Long, trackIds: List<Long>) {
        clearQueueTracks(queueId)
        if (trackIds.isNotEmpty()) {
            insertQueueTracks(
                trackIds.mapIndexed { index, trackId ->
                    QueueTrackEntity(queueId = queueId, trackId = trackId, position = index)
                }
            )
        }
    }

    // --- Playlists ---
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC, id ASC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistById(playlistId: Long)

    @Query("SELECT playlistId, position, trackId FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    fun observeAllPlaylistTrackLinks(): Flow<List<PlaylistTrackJoined>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTrackIds(playlistId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(entries: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        clearPlaylistTracks(playlistId)
        if (trackIds.isNotEmpty()) {
            insertPlaylistTracks(
                trackIds.mapIndexed { index, trackId ->
                    PlaylistTrackEntity(playlistId = playlistId, trackId = trackId, position = index)
                }
            )
        }
    }

    // --- Lyrics ---
    @Query("SELECT * FROM lyrics")
    fun observeAllLyrics(): Flow<List<LyricEntity>>

    @Query("SELECT * FROM lyrics WHERE trackId = :trackId LIMIT 1")
    suspend fun getLyricsByTrackId(trackId: Long): LyricEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyric: LyricEntity)

    @Query("DELETE FROM lyrics WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: Long)

    // --- Track Bookmarks ---
    @Query("SELECT * FROM track_bookmarks ORDER BY trackId ASC, positionMs ASC")
    fun observeAllBookmarks(): Flow<List<TrackBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: TrackBookmarkEntity): Long

    @Query("DELETE FROM track_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: Long)

    // --- Extended Tags & Position Memory ---
    @Query(
        """
        UPDATE tracks SET
            overrideTitle = :title,
            overrideArtist = :artist,
            overrideAlbum = :album,
            overrideGenre = :genre,
            overrideYear = :year,
            overrideTrackNumber = :trackNumber,
            overrideAlbumArtist = :albumArtist
        WHERE id = :trackId
        """
    )
    suspend fun updateTrackExtendedOverrides(
        trackId: Long,
        title: String?,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        trackNumber: Int?,
        albumArtist: String?
    )

    @Query("UPDATE tracks SET overrideGenre = :genre WHERE id IN (:trackIds)")
    suspend fun batchUpdateGenre(trackIds: List<Long>, genre: String)

    @Query("UPDATE tracks SET overrideYear = :year WHERE id IN (:trackIds)")
    suspend fun batchUpdateYear(trackIds: List<Long>, year: Int)

    @Query("UPDATE tracks SET overrideAlbumArtist = :albumArtist WHERE id IN (:trackIds)")
    suspend fun batchUpdateAlbumArtist(trackIds: List<Long>, albumArtist: String)

    @Query("UPDATE tracks SET savedPositionMs = :positionMs WHERE id = :trackId")
    suspend fun updateTrackSavedPosition(trackId: Long, positionMs: Long)

    @Query("UPDATE tracks SET rememberPositionOverride = :override WHERE id = :trackId")
    suspend fun setTrackRememberPositionOverride(trackId: Long, override: Boolean?)

    @Query("UPDATE tracks SET isFavorite = :isFavorite, playCount = :playCount, lastPlayedAt = :lastPlayedAt, savedPositionMs = :savedPositionMs, rememberPositionOverride = :rememberOverride WHERE id = :trackId")
    suspend fun restoreTrackState(
        trackId: Long,
        isFavorite: Boolean,
        playCount: Int,
        lastPlayedAt: Long,
        savedPositionMs: Long,
        rememberOverride: Boolean?
    )

    // --- Play History (Monthly / Yearly Wrap) ---
    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    fun observeAllPlayHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC")
    suspend fun getAllPlayHistoryOnce(): List<PlayHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Query("DELETE FROM play_history")
    suspend fun clearAllPlayHistory()

    // --- Smart Playlists ---
    @Query("SELECT * FROM smart_playlists ORDER BY createdAt ASC, id ASC")
    fun observeAllSmartPlaylists(): Flow<List<SmartPlaylistEntity>>

    @Query("SELECT * FROM smart_playlists ORDER BY createdAt ASC, id ASC")
    suspend fun getAllSmartPlaylistsOnce(): List<SmartPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartPlaylist(entity: SmartPlaylistEntity): Long

    @Query("UPDATE smart_playlists SET name = :name, rulesJson = :rulesJson, matchAll = :matchAll WHERE id = :id")
    suspend fun updateSmartPlaylist(id: Long, name: String, rulesJson: String, matchAll: Boolean)

    @Query("DELETE FROM smart_playlists WHERE id = :id")
    suspend fun deleteSmartPlaylistById(id: Long)

    @Query("DELETE FROM smart_playlists")
    suspend fun clearAllSmartPlaylists()

    // --- Queue Undo Snapshots ---
    @Query("SELECT * FROM queue_snapshots ORDER BY createdAt DESC LIMIT 12")
    fun observeQueueSnapshots(): Flow<List<QueueSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueSnapshot(snapshot: QueueSnapshotEntity): Long

    @Query("DELETE FROM queue_snapshots WHERE id NOT IN (SELECT id FROM queue_snapshots ORDER BY createdAt DESC LIMIT 10)")
    suspend fun pruneQueueSnapshots()

    @Query("DELETE FROM queue_snapshots WHERE id = :id")
    suspend fun deleteQueueSnapshotById(id: Long)

    @Query("DELETE FROM queue_snapshots")
    suspend fun clearQueueSnapshots()

    // --- Backup Helpers ---
    @Query("SELECT * FROM playlists ORDER BY createdAt ASC, id ASC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM lyrics")
    suspend fun getAllLyricsOnce(): List<LyricEntity>

    @Query("SELECT * FROM track_bookmarks ORDER BY trackId ASC, positionMs ASC")
    suspend fun getAllBookmarksOnce(): List<TrackBookmarkEntity>

    @Query("DELETE FROM playlists")
    suspend fun clearAllPlaylists()

    @Query("DELETE FROM queues")
    suspend fun clearAllQueues()

    @Query("DELETE FROM lyrics")
    suspend fun clearAllLyrics()

    @Query("DELETE FROM track_bookmarks")
    suspend fun clearAllBookmarks()
}
