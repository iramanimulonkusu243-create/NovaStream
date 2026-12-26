package com.example.novastream.youtube

// Liens touchés dans le lecteur YouTube intégré (« Autres vidéos », titre, logo, chaîne, publicité…).
// Fonction pure (sans android.net.Uri) pour pouvoir la tester sur la JVM.

/** Ce que NovaStream fait d'un lien touché dans le lecteur YouTube. */
sealed interface PlayerLink {
    /** Une autre vidéo YouTube : elle se lit dans NovaStream, sans quitter l'application. */
    data class Video(val videoId: String) : PlayerLink

    /** Une page Web (chaîne YouTube, publicité, logo YouTube, même vidéo…) : ouverte dans le navigateur intégré. */
    data class Page(val url: String) : PlayerLink

    /** Tout le reste (intent:, market:, javascript:, file:…) : ignoré. */
    data object Ignore : PlayerLink
}

private val URL_PARTS = Regex("^https?://([^/?#]*)([^?#]*)(?:\\?([^#]*))?", RegexOption.IGNORE_CASE)
private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
private val PATH_VIDEO = Regex("^/(?:shorts|embed|live|v)/([A-Za-z0-9_-]{11})(?:/.*)?$")

/** Sites de vidéos de YouTube dont les adresses désignent une vidéo à lire (pas YouTube Music, pas un faux site). */
private val YOUTUBE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com")

/**
 * Décide du sort d'un lien touché dans le lecteur : une AUTRE vidéo YouTube (watch?v=, youtu.be, shorts, embed, live)
 * se lit dans l'application ; la vidéo en cours ([currentVideoId], lien du titre ou du logo) et toute autre page Web
 * s'ouvrent dans le navigateur intégré, jamais dans une autre application ; les schémas autres que http(s) sont ignorés.
 */
fun classifyPlayerLink(rawUrl: String, currentVideoId: String): PlayerLink {
    val url = rawUrl.trim()
    val parts = URL_PARTS.find(url) ?: return PlayerLink.Ignore
    // Seul ce qui suit l'éventuel « utilisateur@ » et précède le port est le nom d'hôte (« youtube.com@faux.fr » : faux.fr).
    val host = parts.groupValues[1].substringAfterLast('@').substringBefore(':').lowercase()
    val path = parts.groupValues[2]
    val query = parts.groupValues[3]
    val videoId: String? = when {
        host == "youtu.be" -> path.removePrefix("/").substringBefore('/').takeIf { VIDEO_ID.matches(it) }
        host in YOUTUBE_HOSTS && (path == "/watch" || path == "/watch/") ->
            query.split('&').firstNotNullOfOrNull { pair ->
                pair.takeIf { it.startsWith("v=") }?.substring(2)?.takeIf { VIDEO_ID.matches(it) }
            }
        host in YOUTUBE_HOSTS -> PATH_VIDEO.find(path)?.groupValues?.get(1)
        else -> null
    }
    return if (videoId != null && videoId != currentVideoId) PlayerLink.Video(videoId) else PlayerLink.Page(url)
}
