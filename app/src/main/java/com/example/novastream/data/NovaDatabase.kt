package com.example.novastream.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedVideoEntity::class, LocalVideoEntity::class],
    version = 2,
    exportSchema = false
)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun savedVideoDao(): SavedVideoDao
    abstract fun localVideoDao(): LocalVideoDao

    companion object {
        @Volatile private var INSTANCE: NovaDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS local_videos (
                        uri TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        lastPositionMs INTEGER NOT NULL DEFAULT 0,
                        isFavorite INTEGER NOT NULL DEFAULT 0,
                        lastPlayedAt INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        fun getInstance(context: Context): NovaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaDatabase::class.java,
                    "novastream_database"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
