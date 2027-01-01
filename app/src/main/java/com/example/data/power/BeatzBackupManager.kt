package com.example.data.power

import com.example.data.local.LyricEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueWithTracks
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.preferences.PlayerPreferences
import org.json.JSONArray
import org.json.JSONObject

data class BackupTrackRecord(
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val overrideTitle: String?,
    val overrideArtist: String?,
    val overrideAlbum: String?,
    val overrideGenre: String?,
    val overrideYear: Int?,
    val overrideTrackNumber: Int?,
    val overrideAlbumArtist: String?,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long,
    val savedPositionMs: Long,
    val rememberPositionOverride: Boolean?,
    val rating: Int = 0
)

data class BackupQueueRecord(
    val name: String,
    val sortOrder: Int,
    val activeTrackIndex: Int,
    val lastPositionMs: Long,
    val isDefault: Boolean,
    val trackUris: List<String>
)

data class BackupPlaylistRecord(
    val name: String,
    val createdAt: Long,
    val trackUris: List<String>
)

data class BackupLyricRecord(
    val trackUri: String,
    val rawLrc: String,
    val updatedAt: Long,
    val source: String = "manual"
)

data class BackupBookmarkRecord(
    val trackUri: String,
    val positionMs: Long,
    val note: String,
    val createdAt: Long
)

data class BackupHistoryRecord(
    val trackUri: String,
    val playedAt: Long,
    val durationMs: Long
)

data class BeatzBackupPayload(
    val version: Int,
    val exportedAt: Long,
    val tracks: List<BackupTrackRecord>,
    val queues: List<BackupQueueRecord>,
    val playlists: List<BackupPlaylistRecord>,
    val smartPlaylists: List<SmartPlaylistEntity>,
    val lyrics: List<BackupLyricRecord>,
    val bookmarks: List<BackupBookmarkRecord>,
    val history: List<BackupHistoryRecord>,
    val prefsJson: JSONObject?
) {
    fun summaryText(): String =
        "${queues.size} queues, ${playlists.size} playlists, ${smartPlaylists.size} smart lists, ${lyrics.size} lyrics, ${bookmarks.size} bookmarks, ${history.size} plays"
}

object BeatzBackupManager {
    private const val BACKUP_VERSION = 1

    fun exportToJson(
        tracks: List<TrackEntity>,
        queues: List<QueueWithTracks>,
        playlists: List<PlaylistWithTracks>,
        smartPlaylists: List<SmartPlaylistEntity>,
        lyrics: List<LyricEntity>,
        bookmarks: List<TrackBookmarkEntity>,
        history: List<PlayHistoryEntity>,
        prefs: PlayerPreferences
    ): String {
        val uriById = tracks.associate { it.id to it.contentUri }
        val root = JSONObject()
        root.put("app", "Beatz")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val tracksArr = JSONArray()
        tracks.forEach { t ->
            tracksArr.put(
                JSONObject().apply {
                    put("contentUri", t.contentUri)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("overrideTitle", t.overrideTitle ?: JSONObject.NULL)
                    put("overrideArtist", t.overrideArtist ?: JSONObject.NULL)
                    put("overrideAlbum", t.overrideAlbum ?: JSONObject.NULL)
                    put("overrideGenre", t.overrideGenre ?: JSONObject.NULL)
                    put("overrideYear", t.overrideYear ?: JSONObject.NULL)
                    put("overrideTrackNumber", t.overrideTrackNumber ?: JSONObject.NULL)
                    put("overrideAlbumArtist", t.overrideAlbumArtist ?: JSONObject.NULL)
                    put("isFavorite", t.isFavorite)
                    put("playCount", t.playCount)
                    put("lastPlayedAt", t.lastPlayedAt)
                    put("savedPositionMs", t.savedPositionMs)
                    put("rememberPositionOverride", t.rememberPositionOverride ?: JSONObject.NULL)
                    put("rating", t.rating.coerceIn(0, 5))
                    if (t.isCueSplit) {
                        put("clipStartMs", t.clipStartMs)
                        put("clipEndMs", t.clipEndMs ?: JSONObject.NULL)
                        put("sourceUri", t.sourceUri ?: JSONObject.NULL)
                        put("cueSheetUri", t.cueSheetUri ?: JSONObject.NULL)
                    }
                }
            )
        }
        root.put("tracks", tracksArr)

        val queuesArr = JSONArray()
        queues.forEach { q ->
            val uris = JSONArray()
            q.tracks.forEach { uris.put(it.contentUri) }
            queuesArr.put(
                JSONObject().apply {
                    put("name", q.queue.name)
                    put("sortOrder", q.queue.sortOrder)
                    put("activeTrackIndex", q.queue.activeTrackIndex)
                    put("lastPositionMs", q.queue.lastPositionMs)
                    put("isDefault", q.queue.isDefault)
                    put("trackUris", uris)
                }
            )
        }
        root.put("queues", queuesArr)

        val playlistsArr = JSONArray()
        playlists.forEach { p ->
            val uris = JSONArray()
            p.tracks.forEach { uris.put(it.contentUri) }
            playlistsArr.put(
                JSONObject().apply {
                    put("name", p.playlist.name)
                    put("createdAt", p.playlist.createdAt)
                    put("trackUris", uris)
                }
            )
        }
        root.put("playlists", playlistsArr)

        val smartArr = JSONArray()
        smartPlaylists.forEach { sp ->
            smartArr.put(
                JSONObject().apply {
                    put("name", sp.name)
                    put("rulesJson", sp.rulesJson)
                    put("matchAll", sp.matchAll)
                    put("createdAt", sp.createdAt)
                }
            )
        }
        root.put("smartPlaylists", smartArr)

        val lyricsArr = JSONArray()
        lyrics.forEach { l ->
            val uri = uriById[l.trackId] ?: return@forEach
            lyricsArr.put(
                JSONObject().apply {
                    put("trackUri", uri)
                    put("rawLrc", l.rawLrc)
                    put("updatedAt", l.updatedAt)
                    put("source", l.source)
                }
            )
        }
        root.put("lyrics", lyricsArr)

        val bookmarksArr = JSONArray()
        bookmarks.forEach { b ->
            val uri = uriById[b.trackId] ?: return@forEach
            bookmarksArr.put(
                JSONObject().apply {
                    put("trackUri", uri)
                    put("positionMs", b.positionMs)
                    put("note", b.note)
                    put("createdAt", b.createdAt)
                }
            )
        }
        root.put("bookmarks", bookmarksArr)

        val historyArr = JSONArray()
        history.forEach { h ->
            val uri = uriById[h.trackId] ?: return@forEach
            historyArr.put(
                JSONObject().apply {
                    put("trackUri", uri)
                    put("playedAt", h.playedAt)
                    put("durationMs", h.durationMs)
                }
            )
        }
        root.put("playHistory", historyArr)

        val prefsObj = JSONObject().apply {
            put("appTheme", prefs.appTheme)
            put("amoledBlackEnabled", prefs.amoledBlackEnabled)
            put("glassmorphismEnabled", prefs.glassmorphismEnabled)
            put("vinylArtworkStyle", prefs.vinylArtworkStyle)
            put("volumeNormalizationEnabled", prefs.volumeNormalizationEnabled)
            put("pauseOnDisconnect", prefs.pauseOnDisconnect)
            put("resumeOnConnect", prefs.resumeOnConnect)
            put("autoRescanOnLaunch", prefs.autoRescanOnLaunch)
            put("skipSilenceEnabled", prefs.skipSilenceEnabled)
            put("crossfadeSeconds", prefs.crossfadeSeconds)
            put("playbackSpeed", prefs.playbackSpeed.toDouble())
            put("playbackPitch", prefs.playbackPitch.toDouble())
            put("minTrackDurationSec", prefs.minTrackDurationSec)
            put("excludedFolders", JSONArray(prefs.excludedFolders.toList()))
            put("rememberPositionMode", prefs.rememberPositionMode)
            put("fadeDurationMs", prefs.fadeDurationMs)
            put("headsetDoubleClickAction", prefs.headsetDoubleClickAction)
            put("headsetTripleClickAction", prefs.headsetTripleClickAction)
            put("playerActionOrder", prefs.playerActionOrder)
            put("bottomTabOrder", prefs.bottomTabOrder)
            put("hiddenBottomTabs", JSONArray(prefs.hiddenBottomTabs.toList()))
            put("notificationCustomActions", prefs.notificationCustomActions)
            put("widgetExtraAction", prefs.widgetExtraAction)
            put("widgetShowQueueName", prefs.widgetShowQueueName)
            put("visualizerTheme", prefs.visualizerTheme)
            put("replayGainMode", prefs.replayGainMode)
            put("replayGainPreampDb", prefs.replayGainPreampDb.toDouble())
            put("replayGainPreventClipping", prefs.replayGainPreventClipping)
            put("crossfeedMode", prefs.crossfeedMode)
        }
        root.put("preferences", prefsObj)
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<BeatzBackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", 0)
        require(version >= 1) { "This file is not a valid Beatz backup." }

        val tracks = mutableListOf<BackupTrackRecord>()
        root.optJSONArray("tracks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("contentUri")
                if (uri.isBlank()) continue
                tracks += BackupTrackRecord(
                    contentUri = uri,
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    overrideTitle = o.optNullableString("overrideTitle"),
                    overrideArtist = o.optNullableString("overrideArtist"),
                    overrideAlbum = o.optNullableString("overrideAlbum"),
                    overrideGenre = o.optNullableString("overrideGenre"),
                    overrideYear = o.optNullableInt("overrideYear"),
                    overrideTrackNumber = o.optNullableInt("overrideTrackNumber"),
                    overrideAlbumArtist = o.optNullableString("overrideAlbumArtist"),
                    isFavorite = o.optBoolean("isFavorite", false),
                    playCount = o.optInt("playCount", 0),
                    lastPlayedAt = o.optLong("lastPlayedAt", 0L),
                    savedPositionMs = o.optLong("savedPositionMs", 0L),
                    rememberPositionOverride = o.optNullableBoolean("rememberPositionOverride"),
                    rating = o.optInt("rating", 0).coerceIn(0, 5)
                )
            }
        }

        val queues = mutableListOf<BackupQueueRecord>()
        root.optJSONArray("queues")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                queues += BackupQueueRecord(
                    name = o.optString("name", "Queue"),
                    sortOrder = o.optInt("sortOrder", i),
                    activeTrackIndex = o.optInt("activeTrackIndex", 0),
                    lastPositionMs = o.optLong("lastPositionMs", 0L),
                    isDefault = o.optBoolean("isDefault", i == 0),
                    trackUris = o.optJSONArray("trackUris").toStringList()
                )
            }
        }

        val playlists = mutableListOf<BackupPlaylistRecord>()
        root.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                playlists += BackupPlaylistRecord(
                    name = o.optString("name", "Playlist"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    trackUris = o.optJSONArray("trackUris").toStringList()
                )
            }
        }

        val smartPlaylists = mutableListOf<SmartPlaylistEntity>()
        root.optJSONArray("smartPlaylists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                smartPlaylists += SmartPlaylistEntity(
                    name = o.optString("name", "Smart List"),
                    rulesJson = o.optString("rulesJson", "[]"),
                    matchAll = o.optBoolean("matchAll", true),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }

        val lyrics = mutableListOf<BackupLyricRecord>()
        root.optJSONArray("lyrics")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("trackUri")
                if (uri.isBlank()) continue
                lyrics += BackupLyricRecord(
                    trackUri = uri,
                    rawLrc = o.optString("rawLrc"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    source = o.optString("source", "manual").ifBlank { "manual" }
                )
            }
        }

        val bookmarks = mutableListOf<BackupBookmarkRecord>()
        root.optJSONArray("bookmarks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("trackUri")
                if (uri.isBlank()) continue
                bookmarks += BackupBookmarkRecord(
                    trackUri = uri,
                    positionMs = o.optLong("positionMs", 0L),
                    note = o.optString("note", "Bookmark"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }

        val history = mutableListOf<BackupHistoryRecord>()
        root.optJSONArray("playHistory")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("trackUri")
                if (uri.isBlank()) continue
                history += BackupHistoryRecord(
                    trackUri = uri,
                    playedAt = o.optLong("playedAt", 0L),
                    durationMs = o.optLong("durationMs", 0L)
                )
            }
        }

        BeatzBackupPayload(
            version = version,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            tracks = tracks,
            queues = queues,
            playlists = playlists,
            smartPlaylists = smartPlaylists,
            lyrics = lyrics,
            bookmarks = bookmarks,
            history = history,
            prefsJson = root.optJSONObject("preferences")
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.optNullableBoolean(key: String): Boolean? =
        if (!has(key) || isNull(key)) null else optBoolean(key)

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val v = optString(i)
                if (v.isNotBlank()) add(v)
            }
        }
    }
}
