package com.example.novastream.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_videos")
data class SavedVideoEntity(
    @PrimaryKey val videoId: Int,
    val title: String,
    val channel: String,
    val views: String,
    val duration: String,
    val tag: String,
    val category: String
)
