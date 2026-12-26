package com.example.novastream.data

import com.example.novastream.util.isValidVideoId

/** Une vidéo YouTube ouverte dans NovaStream : son identifiant et le moment où elle a été ouverte (en millisecondes). */
data class WatchEntry(val videoId: String, val watchedAt: Long)

/** Nombre maximal de vidéos gardées dans l'historique de visionnage. */
const val MAX_WATCH_HISTORY = 100

/**
 * Ajoute la vidéo en tête de l'historique (les plus récentes d'abord). Une vidéo déjà présente remonte en tête au lieu
 * d'apparaître deux fois ; un identifiant invalide est ignoré. Seules les [MAX_WATCH_HISTORY] dernières sont gardées.
 */
fun addToWatchHistory(entries: List<WatchEntry>, videoId: String, now: Long): List<WatchEntry> {
    if (!isValidVideoId(videoId)) return entries
    return (listOf(WatchEntry(videoId, now)) + entries.filterNot { it.videoId == videoId }).take(MAX_WATCH_HISTORY)
}

/** Retire une vidéo de l'historique ; sans effet si elle n'y est pas. */
fun removeFromWatchHistory(entries: List<WatchEntry>, videoId: String): List<WatchEntry> =
    entries.filterNot { it.videoId == videoId }
