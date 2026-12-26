package com.example.novastream.youtube

/** Un élément d'une liste de résultats : une vidéo ou une liste de lecture. */
sealed interface FeedItem {
    val id: String
}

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
    /** Langue de la vidéo (« fr », « en »…), en minuscules et sans région ; vide si inconnue. Sert à proposer des vidéos liées. */
    val language: String = "",
    /** Pays de la chaîne (code à deux lettres, en majuscules) ; vide si inconnu. Sert à proposer des vidéos liées. */
    val channelCountry: String = "",
    /** Mots-clés de la vidéo (artiste, album, genre…), 8 au plus. Servent à proposer des vidéos liées. */
    val tags: List<String> = emptyList(),
    /** Nombre de commentaires ; null quand ils sont désactivés ou inconnus. */
    val commentCount: Long? = null
) : FeedItem

/** Une liste de lecture trouvée par une recherche. Ses vidéos se chargent à l'ouverture (écran « Liste de lecture »). */
data class YouTubePlaylist(
    override val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    /** Nombre de vidéos ; null si YouTube ne l'a pas donné. */
    val itemCount: Long?,
    /** Photo de la chaîne (https) ; vide si le serveur ne l'a pas donnée : la carte affiche alors l'initiale. */
    val channelThumbnailUrl: String = ""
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

/**
 * Un commentaire (ou une réponse) d'une vidéo YouTube. Le texte est brut : le serveur ne renvoie jamais de HTML.
 * Les commentaires ne sont gardés qu'en mémoire, le temps de l'affichage : jamais écrits sur le téléphone.
 */
data class YouTubeComment(
    val id: String,
    val author: String,
    /** Photo (https) de l'auteur ; vide si inconnue : l'interface affiche alors son initiale. */
    val authorImageUrl: String,
    val text: String,
    val likeCount: Long,
    val publishedAt: String,
    /** Nombre total de réponses (toujours 0 pour une réponse). */
    val replyCount: Long = 0L,
    /** Premières réponses reçues avec le commentaire ; les autres se chargent à la demande. */
    val replies: List<YouTubeComment> = emptyList()
)

/** Une page de commentaires (ou de réponses). */
data class CommentsPage(
    val items: List<YouTubeComment>,
    val nextPageToken: String?,
    /** Vrai quand la chaîne a désactivé les commentaires de la vidéo : ce n'est pas une panne. */
    val disabled: Boolean = false,
    val error: FeedError? = null
)

/** Ordre des commentaires : les plus populaires d'abord, ou les plus récents. */
enum class CommentOrder(val param: String) {
    TOP("relevance"),
    NEWEST("time")
}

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

/**
 * Adresses de la miniature d'une vidéo à essayer dans l'ordre, de la plus nette à la plus sûre : 1280 × 720 en WebP
 * (16:9, sans bandes noires, environ moitié moins lourde qu'un JPEG), puis 640 × 480, puis 480 × 360 (qui existe
 * toujours). Les deux dernières ont des bandes noires en haut et en bas : l'affichage les rogne (recadrage 16:9).
 *
 * - [compact] (petites vignettes des listes : 112 dp de large) : une seule adresse, 480 × 360, qui suffit à cette taille
 *   et évite de télécharger une grande image pour une vignette ;
 * - [dataSaver] (économie de données) : une seule adresse, 320 × 180.
 */
fun thumbnailCandidates(videoId: String, dataSaver: Boolean = false, compact: Boolean = false): List<String> = when {
    dataSaver -> listOf("https://i.ytimg.com/vi/$videoId/mqdefault.jpg")
    compact -> listOf("https://i.ytimg.com/vi/$videoId/hqdefault.jpg")
    else -> listOf(
        "https://i.ytimg.com/vi_webp/$videoId/maxresdefault.webp",
        "https://i.ytimg.com/vi/$videoId/sddefault.jpg",
        "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    )
}

private val YTIMG_VIDEO_ID = Regex("^https://i\\.ytimg\\.com/vi(?:_webp)?/([A-Za-z0-9_-]{11})/")

/**
 * Identifiant de la vidéo d'une miniature publique de YouTube (« https://i.ytimg.com/vi/ID/hqdefault.jpg »), ou null.
 * Une liste de lecture n'a pas de miniature à elle : YouTube lui donne celle de sa première vidéo, que l'on peut
 * alors afficher en haute définition comme une vidéo.
 */
fun videoIdFromThumbnailUrl(url: String): String? = YTIMG_VIDEO_ID.find(url)?.groupValues?.get(1)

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
