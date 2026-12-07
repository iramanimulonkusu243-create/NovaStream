package com.example.novastream.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_videos")
data class LocalVideoEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val isFavorite: Boolean = false,
    val lastPlayedAt: Long = 0L
)
