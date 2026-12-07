package com.example.novastream.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalVideoDao {
    @Query("SELECT * FROM local_videos ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<LocalVideoEntity>>

    @Query("SELECT * FROM local_videos WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE")
    fun observeFavorites(): Flow<List<LocalVideoEntity>>

    @Query("SELECT * FROM local_videos WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC")
    fun observeHistory(): Flow<List<LocalVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(video: LocalVideoEntity)

    @Query("UPDATE local_videos SET isFavorite = NOT isFavorite WHERE uri = :uri")
    suspend fun toggleFavorite(uri: String)

    @Query("UPDATE local_videos SET lastPositionMs = :position, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updatePlayback(uri: String, position: Long, playedAt: Long)

    @Query("DELETE FROM local_videos WHERE uri = :uri")
    suspend fun delete(uri: String)
}
