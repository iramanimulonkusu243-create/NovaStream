package com.example.novastream.util

// Règles de compatibilité du navigateur intégré, en fonctions pures (sans classes Android) pour pouvoir les tester sur la JVM.

/** Hôte et chemin d'une adresse https:// (sans analyse stricte : les adresses de connexion contiennent souvent des caractères que java.net.URI refuse). */
private fun httpsHostAndPath(rawUrl: String?): Pair<String, String>? {
    val value = rawUrl?.trim().orEmpty()
    if (!value.startsWith("https://", ignoreCase = true)) return null
    val rest = value.substring("https://".length)
    val authorityEnd = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
    // « https://accounts.google.com@autre.site/ » : l'hôte réel est ce qui suit l'arobase.
    val host = rest.substring(0, authorityEnd).substringAfterLast('@').substringBefore(':').lowercase().removeSuffix(".")
    if (host.isEmpty() || host.any(Char::isWhitespace)) return null
    val path = rest.substring(authorityEnd).substringBefore('#').substringBefore('?').ifEmpty { "/" }
    return host to path
}

/** Nom d'hôte (en minuscules) d'une adresse https://, ou null. */
fun httpsHost(rawUrl: String?): String? = httpsHostAndPath(rawUrl)?.first

/**
 * Un cadre intégré à une page (iframe) peut se charger depuis une adresse https, une page vide, un document en ligne
 * (about:srcdoc) ou un contenu créé par la page elle-même (blob:, data:, javascript:). Android peut appeler le navigateur
 * pour ces adresses-là aussi : les refuser casse les lecteurs, les boutons de connexion et les formulaires intégrés.
 * Tout le reste (http, intent:, market:, file:, content:, schémas d'applications…) reste refusé, et un cadre ne lance
 * jamais une autre application.
 */
fun allowsSubFrameLoad(rawUrl: String): Boolean {
    val url = rawUrl.trim()
    if (url.startsWith("https://", ignoreCase = true)) return true
    val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
    return when (scheme) {
        "about" -> url.substringBefore('#').substringBefore('?').lowercase() in setOf("about:blank", "about:srcdoc")
        "blob", "data", "javascript" -> true
        else -> false
    }
}

private val GOOGLE_SIGN_IN_PATHS = listOf(
    "/o/oauth2/", "/signin/", "/v3/signin/", "/servicelogin", "/accountchooser", "/interactivelogin"
)

/**
 * Vrai pour les pages où Google demande de choisir ou de saisir un compte (OAuth, « Continuer avec Google »).
 * Google refuse ces pages dans un navigateur intégré à une application (erreur 403 disallowed_useragent) : c'est une règle
 * de Google, pas un défaut de NovaStream. Les cadres du bouton de connexion (accounts.google.com/gsi/…) ne sont pas visés.
 */
fun isGoogleSignInUrl(rawUrl: String?): Boolean {
    val (host, path) = httpsHostAndPath(rawUrl) ?: return false
    if (host != "accounts.google.com") return false
    val lower = path.lowercase()
    return GOOGLE_SIGN_IN_PATHS.any { lower.startsWith(it) }
}

/** Sorte d'erreur HTTP renvoyée pour la page affichée ; choisit le texte du bandeau et les actions proposées. */
enum class HttpIssue { BAD_REQUEST, DENIED, TOO_MANY_REQUESTS, SERVER, OTHER }

/**
 * Ce qu'il faut dire à propos de l'erreur HTTP de la page principale, ou null s'il n'y a rien à signaler : une page 404 ou 410
 * annonce déjà elle-même qu'elle est introuvable. Le contenu de la page reste toujours affiché (une page de vérification
 * « 403 » ou une page 401 se lit et se remplit) : l'information vient en bandeau, jamais en écran plein.
 */
fun classifyHttpStatus(code: Int): HttpIssue? = when {
    code < 400 || code > 599 -> null
    code == 404 || code == 410 -> null
    code == 400 || code == 431 -> HttpIssue.BAD_REQUEST
    code == 401 || code == 403 -> HttpIssue.DENIED
    code == 429 -> HttpIssue.TOO_MANY_REQUESTS
    code >= 500 -> HttpIssue.SERVER
    else -> HttpIssue.OTHER
}

/** Première version du moteur Web (Android System WebView) considérée comme récente. Seuil indicatif : ce n'est pas une règle des sites. */
const val RECENT_WEBVIEW_MAJOR = 100

/** Numéro majeur d'une version « 120.0.6099.230 » (celle d'Android System WebView), ou null si elle n'est pas lisible. */
fun webViewMajorVersion(versionName: String?): Int? =
    versionName?.trim()?.takeWhile(Char::isDigit)?.toIntOrNull()

/** Vrai quand la version du moteur Web est lisible et plus ancienne que [RECENT_WEBVIEW_MAJOR]. */
fun isOutdatedWebView(major: Int?): Boolean = major != null && major in 1 until RECENT_WEBVIEW_MAJOR

private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

/** Vrai pour un nom de paquet Android valide (« com.google.android.webview ») : seul ce qui est contrôlé part dans une adresse du Play Store. */
fun isAndroidPackageName(value: String): Boolean = PACKAGE_NAME.matches(value)

// ----- Effacer les données d'un seul site (pour une erreur 400 : cookie périmé ou trop gros) -----

/** Noms des cookies d'un en-tête « Cookie » (« a=1; b=2 ») tel que le renvoie CookieManager.getCookie. */
fun cookieNames(header: String?): List<String> =
    header.orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }.distinct()

/**
 * Domaines où un cookie du site [host] peut avoir été posé : l'hôte et ses domaines parents (au moins deux étiquettes),
 * avec et sans point initial. Une adresse IP ou un nom sans point n'a que son propre nom.
 */
fun cookieDomainsFor(host: String): List<String> {
    val clean = host.trim().lowercase().removeSuffix(".")
    if (clean.isEmpty() || clean.any(Char::isWhitespace)) return emptyList()
    val labels = clean.split('.')
    if (labels.any { it.isEmpty() }) return emptyList()
    val isIpv4 = labels.size == 4 && labels.all { part -> part.all(Char::isDigit) }
    if (labels.size < 2 || isIpv4 || clean.contains(':')) return listOf(clean)
    val domains = mutableListOf<String>()
    for (start in 0..labels.size - 2) {
        val suffix = labels.drop(start).joinToString(".")
        domains += suffix
        domains += ".$suffix"
    }
    return domains
}

/** Ligne « Set-Cookie » qui fait expirer le cookie [name] (pour [domain], ou pour l'hôte seul quand [domain] est null). */
fun expiredCookie(name: String, domain: String?, path: String = "/"): String = buildString {
    append(name).append("=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=").append(path)
    if (!domain.isNullOrEmpty()) append("; Domain=").append(domain)
}
