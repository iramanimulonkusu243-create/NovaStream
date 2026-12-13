package com.example.novastream.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedVideoEntity::class, LocalVideoEntity::class],
    version = 3,
    exportSchema = false
)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun savedVideoDao(): SavedVideoDao
    abstract fun localVideoDao(): LocalVideoDao

    companion object {
        @Volatile private var INSTANCE: NovaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_videos (
                        uri TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        lastPositionMs INTEGER NOT NULL DEFAULT 0,
                        isFavorite INTEGER NOT NULL DEFAULT 0,
                        lastPlayedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        // L'ancienne table saved_videos utilisait un identifiant numérique de vidéos d'exemple : elle ne
        // pouvait contenir aucune vraie vidéo. On la remplace par une table d'identifiants YouTube.
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS saved_videos")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS saved_videos (" +
                        "videoId TEXT NOT NULL, " +
                        "savedAt INTEGER NOT NULL, " +
                        "PRIMARY KEY(videoId))"
                )
            }
        }

        fun getInstance(context: Context): NovaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaDatabase::class.java,
                    "novastream_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}
