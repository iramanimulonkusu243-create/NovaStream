package com.example.novastream.download

import kotlin.math.abs

// Fonctions pures : couvertes par des tests unitaires.

/**
 * Facebook et Instagram envoient souvent l'image et le son d'une vidéo dans deux fichiers séparés, et préchargent les vidéos
 * voisines. La bonne vidéo est reconnue à sa durée (celle de la vidéo touchée), puis l'image et le son sont réunis.
 */
fun isMetaPage(url: String): Boolean = hostIsIn(url, "facebook.com", "instagram.com", "fb.watch")

private fun hostIsIn(url: String, vararg domains: String): Boolean {
    val host = hostOfWebUrl(url)?.lowercase() ?: return false
    return domains.any { host == it || host.endsWith(".$it") }
}

/** Ce qu'un fichier contient réellement (lu dans le fichier, pas deviné d'après son adresse). */
data class MediaTrackInfo(
    val url: String,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    /** Vrai pour une image H.264, le format que l'assemblage MP4 accepte sur tous les téléphones. */
    val h264: Boolean,
    val height: Int,
    val durationMs: Long
)

sealed interface MetaChoice {
    /** Un seul fichier avec l'image et le son. */
    data class Complete(val file: MediaTrackInfo) : MetaChoice

    /** Deux fichiers à réunir. */
    data class Pair(val video: MediaTrackInfo, val audio: MediaTrackInfo) : MetaChoice

    /** Impossible d'être sûr : rien n'est proposé plutôt que de télécharger une autre vidéo. */
    data object Unsure : MetaChoice
}

private const val PAGE_TOLERANCE_MS = 1_500L
private const val PAIR_TOLERANCE_MS = 400L

fun chooseMetaVideo(files: List<MediaTrackInfo>, expectedSeconds: Long): MetaChoice {
    if (expectedSeconds <= 0L) return MetaChoice.Unsure
    val same = files.filter { it.durationMs > 0 && abs(it.durationMs - expectedSeconds * 1000) <= PAGE_TOLERANCE_MS }
    // Deux durées nettement différentes dans la marge : deux vidéos différentes, on ne devine pas.
    if (same.isEmpty() || same.maxOf { it.durationMs } - same.minOf { it.durationMs } > PAIR_TOLERANCE_MS) return MetaChoice.Unsure
    val complete = same.filter { it.hasVideo && it.hasAudio }.maxByOrNull { it.height }
    if (complete != null) return MetaChoice.Complete(complete)
    val video = same.filter { it.hasVideo && it.h264 }.maxByOrNull { it.height } ?: return MetaChoice.Unsure
    val audio = same.firstOrNull { it.hasAudio && !it.hasVideo } ?: return MetaChoice.Unsure
    return MetaChoice.Pair(video, audio)
}
