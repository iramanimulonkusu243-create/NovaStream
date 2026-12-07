package com.example.novastream.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedVideoDao {
    @Query("SELECT * FROM saved_videos ORDER BY title COLLATE NOCASE")
    fun observeSavedVideos(): Flow<List<SavedVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(video: SavedVideoEntity)

    @Query("DELETE FROM saved_videos WHERE videoId = :id")
    suspend fun deleteById(id: Int)
}
