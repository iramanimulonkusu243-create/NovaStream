package com.example.novastream.youtube

data class YouTubeVideo(
    val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val viewCount: Long,
    val durationSeconds: Long,
    val publishedAt: String,
    /** Photo (https) de la chaîne ; vide si elle est inconnue : l'interface affiche alors l'initiale de la chaîne. */
    val channelThumbnailUrl: String = "",
    /** Nombre de « J'aime » ; null quand la chaîne le masque ou qu'il est inconnu. */
    val likeCount: Long? = null
)

/** Vidéo dont on ne connaît que l'identifiant (enregistrée mais pas encore chargée) : le lecteur n'a besoin de rien d'autre. */
fun youTubePlaceholder(videoId: String): YouTubeVideo = YouTubeVideo(
    id = videoId,
    title = "",
    channelTitle = "",
    channelId = "",
    thumbnailUrl = "",
    viewCount = 0L,
    durationSeconds = 0L,
    publishedAt = ""
)

/** Raisons d'échec d'un chargement. Le texte affiché est choisi par l'interface (ressources). */
enum class FeedError { OFFLINE, SERVICE, RATE_LIMITED, QUOTA, EMPTY }

data class YouTubeFeedResult(
    val videos: List<YouTubeVideo>,
    val nextPageToken: String?,
    val error: FeedError? = null
)

/** Miniature publique d'une vidéo, construite à partir de son identifiant (pas besoin d'appeler l'API). */
fun youTubeThumbnail(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

/** Miniature à afficher : celle de l'API, sinon la miniature publique. */
fun YouTubeVideo.displayThumbnail(): String = thumbnailUrl.ifBlank { youTubeThumbnail(id) }
