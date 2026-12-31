package com.example.novastream.download

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/**
 * Sites de YouTube : NovaStream n'y propose jamais de téléchargement (les conditions d'utilisation de YouTube
 * l'interdisent). La liste couvre le site, les vidéos, les images et les miniatures de YouTube.
 */
internal val YOUTUBE_DOMAINS = listOf(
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

/**
 * Nom d'hôte (en minuscules, sans point final) d'une adresse http ou https ; null pour tout autre schéma ou une adresse sans hôte.
 *
 * L'adresse est lue comme le fait un navigateur, pas comme une adresse « stricte » : `java.net.URI` refuse un « | », un « ^ »,
 * une accolade, une apostrophe inversée ou un « % » mal formé même quand le site les utilise (cela existe), et le bouton de
 * téléchargement disparaissait alors de la page sans rien dire. Seul l'hôte compte ici : on le lit entre « :// » et le premier
 * « / », « ? », « # » ou « \ » (les navigateurs lisent « \ » comme « / »), après un éventuel « identifiant@ ».
 */
fun hostOfWebUrl(url: String?): String? {
    val text = url?.trim().orEmpty()
    val schemeEnd = text.indexOf("://")
    if (schemeEnd <= 0) return null
    val scheme = text.substring(0, schemeEnd).lowercase(Locale.ROOT)
    if (scheme != "http" && scheme != "https") return null
    val authority = text.substring(schemeEnd + 3).takeWhile { it != '/' && it != '?' && it != '#' && it != '\\' }
    val hostAndPort = authority.substringAfterLast('@')
    val host = if (hostAndPort.startsWith("[")) {
        val close = hostAndPort.indexOf(']')
        if (close < 0) return null
        hostAndPort.substring(0, close + 1) // adresse IPv6 : [::1]
    } else {
        hostAndPort.substringBefore(':')
    }
    val name = host.trimEnd('.').lowercase(Locale.ROOT)
    if (name.isEmpty() || name.any { it.isWhitespace() || it.isISOControl() || it in HOST_FORBIDDEN }) return null
    return name
}

/** Caractères qui ne peuvent pas se trouver dans un nom d'hôte : l'adresse est alors refusée. */
private const val HOST_FORBIDDEN = "<>\"%^|{}`"

/** Domaines officiels de Facebook, y compris le domaine court fb.watch. */
internal val FACEBOOK_DOMAINS = listOf("facebook.com", "fb.watch", "fb.com", "fbcdn.net", "fbsbx.com", "fbsbx.net", "messenger.com", "m.me")

/** Vrai pour Facebook et ses sous-domaines (www.facebook.com, m.facebook.com, etc.). */
fun isFacebookHost(host: String?): Boolean {
    val name = host?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT).orEmpty()
    if (name.isEmpty()) return false
    return FACEBOOK_DOMAINS.any { name == it || name.endsWith(".$it") }
}

/**
 * Vrai pour une page d'authentification (connexion, inscription ou récupération de compte), quel que soit le site.
 * La détection porte sur les segments du chemin, pas sur le nom d'hôte ni sur le texte arbitraire de la page.
 */
fun isAuthenticationPage(url: String?): Boolean {
    val text = url?.trim().orEmpty()
    if (hostOfWebUrl(text) == null) return false
    val afterAuthority = text.substringAfter("://").substringAfter('/', "")
    val path = "/" + afterAuthority.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
    val segments = path.split('/').filter { it.isNotBlank() }
    val authSegments = setOf(
        "login", "log-in", "signin", "sign-in", "signup", "sign-up",
        "register", "registration", "inscription", "connexion",
        "auth", "oauth", "authenticate", "authentication",
        "forgot-password", "password-reset", "reset-password",
        "recover", "recovery", "mot-de-passe-oublie", "users_sign_in", "users_sign_up"
    )
    return segments.any { it in authSegments }
}

/**
 * Pages et services Web appartenant à Google (Search, Images, Lens, Drive, Photos,
 * Maps, Traduction, comptes, etc.), y compris les domaines nationaux et leurs sous-domaines.
 */
fun isGoogleHost(host: String?): Boolean {
    val name = host?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT).orEmpty()
    if (name.isEmpty()) return false
    val googleCountryDomain = Regex("""(^|\.)google\.(?:[a-z]{2,3}|co\.[a-z]{2}|com\.[a-z]{2})$""")
    if (googleCountryDomain.containsMatchIn(name)) return true
    val googleOwnedDomains = listOf(
        "googleusercontent.com", "gstatic.com", "googleapis.com",
        "googleadservices.com", "googlesyndication.com", "google-analytics.com",
        "withgoogle.com", "blog.google"
    )
    return googleOwnedDomains.any { name == it || name.endsWith(".$it") }
}

/** Vrai pour une adresse http(s) qui peut proposer un téléchargement sur une page ordinaire. */
fun canOfferDownloads(url: String?): Boolean {
    val host = hostOfWebUrl(url) ?: return false
    return !isYouTubeHost(host) && !isFacebookHost(host) && !isGoogleHost(host) && !isAuthenticationPage(url)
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
