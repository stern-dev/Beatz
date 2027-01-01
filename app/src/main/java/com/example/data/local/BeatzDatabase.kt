package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        QueueEntity::class,
        QueueTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        LyricEntity::class,
        TrackBookmarkEntity::class,
        PlayHistoryEntity::class,
        SmartPlaylistEntity::class,
        QueueSnapshotEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class BeatzDatabase : RoomDatabase() {
    abstract fun beatzDao(): BeatzDao

    companion object {
        @Volatile
        private var instance: BeatzDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN lastPlayedAt INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE queues ADD COLUMN savedSpeed REAL")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedPitch REAL")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedEqEnabled INTEGER")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedEqPreset TEXT")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedEqBandsDb TEXT")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedBassBoost INTEGER")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedVirtualizer INTEGER")
                db.execSQL("ALTER TABLE queues ADD COLUMN savedLoudnessMb INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` INTEGER NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_bookmarks_trackId` ON `track_bookmarks` (`trackId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `play_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` INTEGER NOT NULL,
                        `playedAt` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_trackId` ON `play_history` (`trackId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_playedAt` ON `play_history` (`playedAt`)")
                db.execSQL(
                    """
                    INSERT INTO `play_history` (`trackId`, `playedAt`, `durationMs`)
                    SELECT `id`, `lastPlayedAt`, `durationMs`
                    FROM `tracks`
                    WHERE `lastPlayedAt` > 0
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN genre TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tracks ADD COLUMN year INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN trackNumber INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN albumArtist TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tracks ADD COLUMN overrideGenre TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN overrideYear INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN overrideTrackNumber INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN overrideAlbumArtist TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN savedPositionMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN rememberPositionOverride INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `rulesJson` TEXT NOT NULL,
                        `matchAll` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `queue_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `queueId` INTEGER NOT NULL,
                        `queueName` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `trackIdsCsv` TEXT NOT NULL,
                        `activeTrackIndex` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_queue_snapshots_createdAt` ON `queue_snapshots` (`createdAt`)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN rating INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lyrics ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_folderPath` ON `tracks` (`folderPath`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_album` ON `tracks` (`album`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_artist` ON `tracks` (`artist`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_genre` ON `tracks` (`genre`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_dateAdded` ON `tracks` (`dateAdded`)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN clipStartMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN clipEndMs INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN sourceUri TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN cueSheetUri TEXT")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainTrackDb REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainAlbumDb REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainPeak REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN loudnessAnalyzedAt INTEGER")
            }
        }

        fun getInstance(context: Context): BeatzDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BeatzDatabase::class.java,
                    "beatz_offline.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
