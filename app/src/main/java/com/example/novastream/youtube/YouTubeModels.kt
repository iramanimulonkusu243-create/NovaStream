package com.example.novastream.youtube

/** Un élément d'une liste de résultats : une vidéo ou une liste de lecture. */
sealed interface FeedItem {
    val id: String
}

/** Une vidéo ordinaire, un direct en cours ou un direct programmé. */
enum class LiveStatus { NONE, LIVE, UPCOMING }

data class YouTubeVideo(
    override val id: String,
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
    val likeCount: Long? = null,
    /** Catégorie YouTube (10 = musique, 17 = sport…) ; vide si inconnue. Sert à retenir ce qui intéresse l'utilisateur. */
    val categoryId: String = "",
    val live: LiveStatus = LiveStatus.NONE,
    /** Spectateurs d'un direct en cours ; null si inconnu ou masqué par la chaîne. */
    val liveViewers: Long? = null,
    /** Début prévu d'un direct programmé (date ISO 8601) ; vide sinon. */
    val scheduledStart: String = ""
) : FeedItem

/** Une liste de lecture trouvée par une recherche. Ses vidéos se chargent à l'ouverture (écran « Liste de lecture »). */
data class YouTubePlaylist(
    override val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    /** Nombre de vidéos ; null si YouTube ne l'a pas donné. */
    val itemCount: Long?
) : FeedItem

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
enum class FeedError {
    OFFLINE, SERVICE, RATE_LIMITED, QUOTA, EMPTY,

    /** Le serveur répond « introuvable » (HTTP 404) : fonction pas encore installée sur le serveur, ou liste supprimée. */
    UNAVAILABLE
}

data class YouTubeFeedResult(
    /** Vidéos et listes de lecture, dans l'ordre de YouTube. */
    val items: List<FeedItem>,
    val nextPageToken: String?,
    val error: FeedError? = null,
    /** Informations de la liste de lecture (première page d'une liste seulement). */
    val playlist: YouTubePlaylist? = null
) {
    /** Les vidéos seules : liste d'où l'on vient pour « À suivre », enregistrement des centres d'intérêt… */
    val videos: List<YouTubeVideo> get() = items.filterIsInstance<YouTubeVideo>()
}

/** Ce que renvoie une recherche : vidéos seules, vidéos et listes de lecture mélangées, ou listes de lecture seules. */
enum class SearchScope(val param: String) {
    VIDEOS("videos"),
    ALL("all"),
    PLAYLISTS("playlists")
}

/** Miniature publique d'une vidéo, construite à partir de son identifiant (pas besoin d'appeler l'API). */
fun youTubeThumbnail(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

/** Miniature à afficher : celle de l'API, sinon la miniature publique. */
fun YouTubeVideo.displayThumbnail(): String = thumbnailUrl.ifBlank { youTubeThumbnail(id) }

private val YTIMG_LARGE = Regex("(/vi/[^/]+)/(?:hq|sd|maxres)default")

/**
 * Miniature de qualité moyenne (320 × 180, environ trois fois plus légère que « hqdefault ») : économie de données.
 * Les autres adresses sont renvoyées telles quelles.
 */
fun lighterThumbnail(url: String): String =
    if (url.startsWith("https://i.ytimg.com/vi/")) YTIMG_LARGE.replace(url) { "${it.groupValues[1]}/mqdefault" } else url

private val AVATAR_SIZE = Regex("=s\\d+-")

/** Photo de chaîne réduite à [pixels] pixels de côté (elle s'affiche en 40 dp) : économie de données. */
fun smallerAvatar(url: String, pixels: Int = 120): String =
    if (url.startsWith("https://yt3.ggpht.com/") || url.startsWith("https://yt3.googleusercontent.com/")) {
        AVATAR_SIZE.replaceFirst(url, "=s$pixels-")
    } else {
        url
    }
