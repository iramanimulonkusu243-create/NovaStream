package com.example.novastream.youtube

/**
 * Vidéos proposées sous le lecteur : celles de la liste d'où l'on vient (accueil, résultats de recherche, vidéos
 * enregistrées), sans la vidéo en cours ni les doublons. L'ancienne API « vidéos associées » de YouTube n'existe plus.
 */
fun suggestionsFor(current: YouTubeVideo, pool: List<YouTubeVideo>): List<YouTubeVideo> =
    pool.filter { it.id != current.id }.distinctBy { it.id }
