package com.example.novastream.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Vidéo YouTube enregistrée par l'utilisateur dans « Mes dossiers ».
 *
 * On ne garde que l'identifiant et la date d'ajout. Le titre, la chaîne et la miniature sont redemandés
 * à YouTube à l'affichage : les règles de l'API YouTube limitent à 30 jours la conservation des données récupérées.
 */
@Entity(tableName = "saved_videos")
data class SavedVideoEntity(
    @PrimaryKey val videoId: String,
    val savedAt: Long
)
