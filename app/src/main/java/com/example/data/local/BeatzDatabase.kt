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
        TrackBookmarkEntity::class
    ],
    version = 2,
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

        fun getInstance(context: Context): BeatzDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BeatzDatabase::class.java,
                    "beatz_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
