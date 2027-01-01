package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["folderPath"]),
        Index(value = ["album"]),
        Index(value = ["artist"]),
        Index(value = ["genre"]),
        Index(value = ["dateAdded"])
    ]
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
    val lastPlayedAt: Long = 0L,
    val genre: String = "",
    val year: Int? = null,
    val trackNumber: Int? = null,
    val albumArtist: String = "",
    val overrideGenre: String? = null,
    val overrideYear: Int? = null,
    val overrideTrackNumber: Int? = null,
    val overrideAlbumArtist: String? = null,
    val savedPositionMs: Long = 0L,
    val rememberPositionOverride: Boolean? = null,
    val rating: Int = 0,
    val clipStartMs: Long = 0L,
    val clipEndMs: Long? = null,
    val sourceUri: String? = null,
    val cueSheetUri: String? = null,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val replayGainPeak: Float? = null,
    val loudnessAnalyzedAt: Long? = null
) {
    val effectiveSourceUri: String
        get() = sourceUri?.takeIf { it.isNotBlank() } ?: contentUri

    val isCueSplit: Boolean
        get() = clipStartMs > 0L || clipEndMs != null || !cueSheetUri.isNullOrBlank()

    val displayTitle: String
        get() = overrideTitle?.takeIf { it.isNotBlank() } ?: title.ifBlank { fileName.substringBeforeLast('.') }

    val displayArtist: String
        get() = overrideArtist?.takeIf { it.isNotBlank() } ?: artist.ifBlank { "Unknown Artist" }

    val displayAlbum: String
        get() = overrideAlbum?.takeIf { it.isNotBlank() } ?: album.ifBlank { folderName.ifBlank { "Local Audio" } }

    val displayGenre: String
        get() = overrideGenre?.takeIf { it.isNotBlank() } ?: genre.trim()

    val displayYear: Int?
        get() = overrideYear ?: year

    val displayTrackNumber: Int?
        get() = overrideTrackNumber ?: trackNumber

    val displayAlbumArtist: String
        get() = overrideAlbumArtist?.takeIf { it.isNotBlank() } ?: albumArtist.trim()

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
    val updatedAt: Long = System.currentTimeMillis(),
    val source: String = SOURCE_MANUAL
) {
    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_SIDECAR = "sidecar"
        const val SOURCE_EMBEDDED = "embedded"

        fun priorityOf(source: String): Int = when (source) {
            SOURCE_MANUAL -> 3
            SOURCE_SIDECAR -> 2
            SOURCE_EMBEDDED -> 1
            else -> 3
        }
    }
}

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

enum class EqPreset(
    val displayName: String,
    val gainsDb: List<Float>,
    val description: String = ""
) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f), "Neutral studio response"),
    BASS_BOOST("Bass Boost", listOf(6.5f, 4.0f, 0f, -0.5f, 1.0f), "Rich low-end weight"),
    DEEP_SUB("Deep Sub", listOf(8.0f, 4.5f, -1.0f, -1.0f, 0.5f), "Warm sub-bass extension"),
    VOCAL("Vocal", listOf(-2.0f, 0.5f, 5.0f, 4.0f, 1.0f), "Forward mid-range clarity"),
    TREBLE("Treble", listOf(-1.0f, -0.5f, 1.0f, 4.5f, 6.5f), "Crisp airy top end"),
    ROCK("Rock", listOf(4.0f, 1.5f, -1.5f, 2.5f, 4.5f), "Punchy guitars & snare snap"),
    POP("Pop", listOf(1.5f, 3.0f, 2.5f, 1.0f, 2.0f), "Lively vocal-forward balance"),
    ELECTRONIC("Electronic", listOf(5.5f, 3.0f, -1.0f, 2.5f, 5.0f), "Tight kick & sparkling highs"),
    HIP_HOP("Hip-Hop", listOf(6.5f, 3.5f, -1.5f, 1.0f, 2.5f), "Heavy lows & crisp hi-hats"),
    JAZZ("Jazz", listOf(2.0f, 1.0f, 1.5f, 2.5f, 3.0f), "Smooth brass & upright warmth"),
    CLASSICAL("Classical", listOf(2.5f, 1.0f, 0.0f, 2.0f, 3.5f), "Open stage & string detail"),
    ACOUSTIC("Acoustic", listOf(1.5f, 2.5f, 1.5f, 2.5f, 2.0f), "Natural body & pluck detail"),
    LATE_NIGHT("Late Night", listOf(3.0f, 1.5f, -1.0f, -1.5f, -2.5f), "Gentle highs at low volume"),
    PODCAST("Podcast", listOf(-3.5f, 0.5f, 5.5f, 4.0f, -1.0f), "Focused speech intelligibility"),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f), "Hand-tuned equalizer curve");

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
    val stopAfterCurrentTrack: Boolean = false,
    val remainingTracks: Int = 0,
    val fadeOutEnabled: Boolean = true
) {
    val isActive: Boolean get() = remainingSeconds > 0L || stopAfterCurrentTrack || remainingTracks > 0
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

enum class CollectionSortOption(val label: String) {
    TITLE("Title (A–Z)"),
    ARTIST("Artist (A–Z)"),
    ALBUM("Album (A–Z)"),
    DURATION("Duration (Short → Long)"),
    YEAR("Year (Newest)"),
    REVERSE("Reverse Current Order"),
    SHUFFLE("Shuffle Permanently")
}

enum class SmartPlaylistType(val title: String) {
    FAVORITES("Favorites"),
    RECENTLY_PLAYED("Recently Played"),
    MOST_PLAYED("Most Played")
}

@Entity(tableName = "smart_playlists")
data class SmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val rulesJson: String,
    val matchAll: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "queue_snapshots",
    indices = [Index("createdAt")]
)
data class QueueSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val queueId: Long,
    val queueName: String,
    val reason: String,
    val trackIdsCsv: String,
    val activeTrackIndex: Int,
    val createdAt: Long = System.currentTimeMillis()
)

enum class RememberPositionMode(val label: String, val subtitle: String) {
    OFF("Off", "Always start tracks from 0:00"),
    LONG_ONLY("Long Tracks (≥10m)", "Auto-resume mixes, podcasts & audiobooks"),
    ALL("All Tracks", "Remember exact spot for every song");

    companion object {
        fun fromName(name: String?): RememberPositionMode =
            entries.firstOrNull { it.name == name } ?: LONG_ONLY
    }
}

enum class HeadsetAction(val label: String) {
    NONE("Do Nothing"),
    PLAY_PAUSE("Play / Pause"),
    NEXT("Next Track"),
    PREVIOUS("Previous Track"),
    SEEK_BACK_10("Rewind 10s"),
    SEEK_FWD_10("Forward 10s"),
    ADD_BOOKMARK("Add Bookmark"),
    TOGGLE_FAVORITE("Toggle Favorite"),
    NEXT_QUEUE("Switch Next Queue");

    companion object {
        fun fromName(name: String?, default: HeadsetAction): HeadsetAction =
            entries.firstOrNull { it.name == name } ?: default
    }
}

enum class PlayerQuickAction(val label: String) {
    AB_LOOP("A-B Loop"),
    BOOKMARKS("Bookmarks"),
    SPEED("Speed"),
    UP_NEXT("Up Next"),
    FAVORITE("Favorite"),
    SHARE_LYRICS("Share Lyric");

    companion object {
        val DEFAULT_ORDER = listOf(AB_LOOP, BOOKMARKS, SPEED, UP_NEXT)

        fun parseList(raw: String?): List<PlayerQuickAction> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",").mapNotNull { token ->
                entries.firstOrNull { it.name == token.trim() }
            }.distinct()
            return if (parsed.isEmpty()) DEFAULT_ORDER else parsed.take(4)
        }
    }
}

enum class NotificationCustomAction(val label: String) {
    FAVORITE("Favorite"),
    BOOKMARK("Bookmark"),
    REWIND_10("Rewind 10s"),
    FORWARD_10("Forward 10s"),
    REPEAT("Repeat"),
    SHUFFLE("Shuffle");

    companion object {
        val DEFAULT_SELECTION = listOf(FAVORITE, REWIND_10)

        fun parseList(raw: String?): List<NotificationCustomAction> {
            if (raw == null) return DEFAULT_SELECTION
            if (raw.isBlank()) return emptyList()
            return raw.split(",").mapNotNull { token ->
                entries.firstOrNull { it.name == token.trim() }
            }.distinct().take(2)
        }
    }
}

enum class WidgetExtraAction(val label: String) {
    NONE("Hidden"),
    FAVORITE("Favorite"),
    BOOKMARK("Bookmark"),
    SHUFFLE("Shuffle"),
    REPEAT("Repeat");

    companion object {
        fun fromName(name: String?): WidgetExtraAction =
            entries.firstOrNull { it.name == name } ?: FAVORITE
    }
}

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album");

    companion object {
        fun fromName(name: String?): ReplayGainMode =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

enum class CrossfeedMode(
    val label: String,
    val subtitle: String,
    val cutoffHz: Float,
    val feedDb: Float
) {
    OFF("Off", "Pure stereo separation", 0f, 0f),
    SUBTLE("Subtle", "Gentle fatigue relief (700 Hz / 4.5 dB)", 700f, 4.5f),
    NATURAL("Natural", "Classic BS2B speaker staging (700 Hz / 6 dB)", 700f, 6.0f),
    WIDE("Wide", "Deep acoustic blend (650 Hz / 9.5 dB)", 650f, 9.5f);

    companion object {
        fun fromName(name: String?): CrossfeedMode =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}


