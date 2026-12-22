package com.example.novastream.download

import java.net.URI
import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/**
 * Sites de YouTube : NovaStream n'y propose jamais de téléchargement (les conditions d'utilisation de YouTube
 * l'interdisent). La liste couvre le site, les vidéos, les images et les miniatures de YouTube.
 */
private val YOUTUBE_DOMAINS = listOf(
    "youtube.com",
    "youtu.be",
    "youtube-nocookie.com",
    "googlevideo.com",
    "ytimg.com",
    "ggpht.com"
)

/** Vrai si [host] est un site de YouTube ou l'un de ses sous-domaines (m.youtube.com, music.youtube.com…). */
fun isYouTubeHost(host: String?): Boolean {
    val name = host?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT).orEmpty()
    if (name.isEmpty()) return false
    return YOUTUBE_DOMAINS.any { name == it || name.endsWith(".$it") }
}

/** Nom d'hôte (en minuscules) d'une adresse http ou https ; null pour tout autre schéma ou une adresse illisible. */
fun hostOfWebUrl(url: String?): String? {
    val text = url?.trim().orEmpty()
    if (text.isEmpty()) return null
    val uri = try {
        URI(text)
    } catch (invalid: Exception) {
        return null
    }
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    if (scheme != "http" && scheme != "https") return null
    return uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
}

/** Vrai pour une adresse http(s) qui n'est pas un site de YouTube : seules celles-là peuvent proposer un téléchargement. */
fun canOfferDownloads(url: String?): Boolean {
    val host = hostOfWebUrl(url) ?: return false
    return !isYouTubeHost(host)
}

/** L'adresse en https : NovaStream ne charge que du https (http devient https, le reste est refusé : null). */
fun toHttpsUrl(url: String): String? {
    val text = url.trim()
    return when {
        hostOfWebUrl(text) == null -> null
        text.startsWith("https://", ignoreCase = true) -> text
        else -> "https://" + text.substring("http://".length)
    }
}

/**
 * Vrai si [fileUrl] est sur le même site que la page [pageUrl] : même nom d'hôte, ou l'un est un sous-domaine de l'autre.
 * Les cookies de la page ne sont transmis au téléchargement que dans ce cas.
 */
fun isSameSite(pageUrl: String?, fileUrl: String?): Boolean {
    val page = hostOfWebUrl(pageUrl) ?: return false
    val file = hostOfWebUrl(fileUrl) ?: return false
    return page == file || page.endsWith(".$file") || file.endsWith(".$page")
}
