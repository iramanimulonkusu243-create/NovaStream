package com.example.novastream.youtube

data class YouTubeVideo(
    val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val viewCount: Long,
    val durationSeconds: Long,
    val publishedAt: String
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
