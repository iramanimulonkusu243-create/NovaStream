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

    @Query("SELECT * FROM local_videos WHERE uri = :uri")
    suspend fun find(uri: String): LocalVideoEntity?

    // IGNORE : réimporter la même vidéo ne doit pas effacer ses favoris ni sa position de lecture.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun save(video: LocalVideoEntity)

    @Query("UPDATE local_videos SET isFavorite = NOT isFavorite WHERE uri = :uri")
    suspend fun toggleFavorite(uri: String)

    @Query("UPDATE local_videos SET lastPositionMs = :position, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updatePlayback(uri: String, position: Long, playedAt: Long)

    @Query("UPDATE local_videos SET durationMs = :durationMs WHERE uri = :uri")
    suspend fun updateDuration(uri: String, durationMs: Long)

    @Query("DELETE FROM local_videos WHERE uri = :uri")
    suspend fun delete(uri: String)
}
