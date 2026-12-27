package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [Index(value = ["contentUri"], unique = true)]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentUri: String,
    val fileName: String,
    val folderPath: String,
    val folderName: String,
    val durationMs: Long,
    val title: String,
    val artist: String,
    val album: String,
    val overrideTitle: String? = null,
    val overrideArtist: String? = null,
    val overrideAlbum: String? = null,
    val artworkUri: String? = null,
    val isDemo: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
) {
    val displayTitle: String
        get() = overrideTitle?.takeIf { it.isNotBlank() } ?: title.ifBlank { fileName.substringBeforeLast('.') }

    val displayArtist: String
        get() = overrideArtist?.takeIf { it.isNotBlank() } ?: artist.ifBlank { "Unknown Artist" }

    val displayAlbum: String
        get() = overrideAlbum?.takeIf { it.isNotBlank() } ?: album.ifBlank { folderName.ifBlank { "Local Audio" } }

    val initials: String
        get() {
            val words = displayTitle.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
                words.size == 1 -> words[0].take(2).uppercase()
                else -> "BZ"
            }
        }
}

@Entity(tableName = "queues")
data class QueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0,
    val activeTrackIndex: Int = 0,
    val lastPositionMs: Long = 0L,
    val isDefault: Boolean = false,
    val savedSpeed: Float? = null,
    val savedPitch: Float? = null,
    val savedEqEnabled: Boolean? = null,
    val savedEqPreset: String? = null,
    val savedEqBandsDb: String? = null,
    val savedBassBoost: Int? = null,
    val savedVirtualizer: Int? = null,
    val savedLoudnessMb: Int? = null
)

@Entity(
    tableName = "queue_tracks",
    primaryKeys = ["queueId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = QueueEntity::class,
            parentColumns = ["id"],
            childColumns = ["queueId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("queueId"), Index("trackId")]
)
data class QueueTrackEntity(
    val queueId: Long,
    val trackId: Long,
    val position: Int
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: Long,
    val position: Int
)

@Entity(
    tableName = "lyrics",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class LyricEntity(
    @PrimaryKey val trackId: Long,
    val rawLrc: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "track_bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("trackId")]
)
data class TrackBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val positionMs: Long,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "play_history",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("trackId"), Index("playedAt")]
)
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val playedAt: Long,
    val durationMs: Long
)

// Domain helper models
data class FolderGroup(
    val folderPath: String,
    val folderName: String,
    val tracks: List<TrackEntity>
)

data class QueueWithTracks(
    val queue: QueueEntity,
    val tracks: List<TrackEntity>
)

data class PlaylistWithTracks(
    val playlist: PlaylistEntity,
    val tracks: List<TrackEntity>
)

enum class RepeatModeOption(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One")
}

enum class EqPreset(val displayName: String, val gainsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("Bass Boost", listOf(6.5f, 4.0f, 0f, -0.5f, 1.0f)),
    VOCAL("Vocal", listOf(-2.0f, 0.5f, 5.0f, 4.0f, 1.0f)),
    TREBLE("Treble", listOf(-1.0f, -0.5f, 1.0f, 4.5f, 6.5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f));

    companion object {
        val BAND_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
        val BAND_CENTER_HZ = listOf(60, 230, 910, 3600, 14000)

        fun fromName(name: String): EqPreset =
            entries.firstOrNull { it.name == name || it.displayName == name } ?: FLAT
    }
}

data class SleepTimerState(
    val label: String = "Off",
    val remainingSeconds: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false
) {
    val isActive: Boolean get() = remainingSeconds > 0L || stopAfterCurrentTrack
}

enum class TrackSortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    DURATION("Duration"),
    DATE_ADDED("Date");

    companion object {
        fun fromName(name: String): TrackSortOption =
            entries.firstOrNull { it.name == name } ?: TITLE
    }
}

enum class SmartPlaylistType(val title: String) {
    FAVORITES("Favorites"),
    RECENTLY_PLAYED("Recently Played"),
    MOST_PLAYED("Most Played")
}
