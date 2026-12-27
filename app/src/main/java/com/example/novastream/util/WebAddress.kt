package com.example.novastream.util

import java.net.URI
import java.net.URLEncoder

// Fonctions pures (java.net.URI et non android.net.Uri) pour pouvoir les tester sur la JVM.

private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://")
private val TOP_LEVEL_DOMAIN = Regex("^[A-Za-z]{2,}$")

/**
 * Vrai si le texte saisi ressemble à une adresse Web (exemple.com, https://exemple.com/page).
 * Les schémas autres que http/https (javascript:, intent:, file:…) sont refusés : le texte est alors traité comme une recherche.
 */
fun isWebAddressInput(input: String): Boolean {
    val value = input.trim()
    if (value.isBlank() || value.any(Char::isWhitespace)) return false
    val scheme = SCHEME.find(value)?.groupValues?.get(1)?.lowercase()
    if (scheme != null && scheme != "http" && scheme != "https") return false
    val candidate = if (scheme == null) "https://$value" else value
    val host = runCatching { URI(candidate).host }.getOrNull() ?: return false
    val labels = host.split('.')
    return labels.size >= 2 && labels.all { it.isNotEmpty() } && TOP_LEVEL_DOMAIN.matches(labels.last())
}

/** Adresse à ouvrir : l'URL saisie (https:// ajouté si absent), sinon une recherche Google. */
fun resolveWebAddress(input: String): String {
    val value = input.trim()
    if (value.isBlank()) return "https://www.google.com/"
    if (isWebAddressInput(value)) return if (SCHEME.containsMatchIn(value)) value else "https://$value"
    return "https://www.google.com/search?q=" + URLEncoder.encode(value, "UTF-8")
}

/** Vrai pour une URL https:// complète avec un nom d'hôte (liens directs de lecture et de téléchargement). */
fun isHttpsUrl(raw: String): Boolean {
    val value = raw.trim()
    if (value.isBlank() || value.any(Char::isWhitespace)) return false
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
}

/** Une fenêtre secondaire n’est permise que depuis une page HTTPS valide et après un geste utilisateur. */
fun canOpenSecurePopup(sourceUrl: String?, isUserGesture: Boolean): Boolean =
    isUserGesture && isHttpsUrl(sourceUrl.orEmpty())

/** Vrai uniquement pour les domaines du site Facebook (pas les domaines qui se terminent simplement par facebook.com). */
fun isFacebookHost(rawUrl: String?): Boolean {
    val value = rawUrl?.trim().orEmpty()
    if (value.isBlank()) return false
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true) && !uri.scheme.equals("http", ignoreCase = true)) return false
    val host = uri.host?.lowercase()?.removeSuffix(".") ?: return false
    return host == "facebook.com" || host.endsWith(".facebook.com") ||
        host == "fb.com" || host.endsWith(".fb.com")
}

/** Ce que le navigateur intégré fait d'une adresse vers laquelle une page veut aller. */
sealed interface NavigationDecision {
    /** Adresse https ou page vierge : la charger dans le navigateur intégré. */
    data object Load : NavigationDecision

    /** Adresse http : la charger en https (le trafic non chiffré est interdit dans l'application). */
    data class Upgrade(val httpsUrl: String) : NavigationDecision

    /** Lien mailto:, tel: ou sms: : à confier à l'application du téléphone prévue pour cela. */
    data class External(val url: String) : NavigationDecision

    /** Tout le reste (intent:, market:, javascript:, file:, content:, schémas d'applications…) : ignoré. */
    data object Block : NavigationDecision
}

private val EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms")

fun decideNavigation(rawUrl: String): NavigationDecision {
    val url = rawUrl.trim()
    if (url.equals("about:blank", ignoreCase = true)) return NavigationDecision.Load
    val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
    return when {
        url.startsWith("https://", ignoreCase = true) -> NavigationDecision.Load
        url.startsWith("http://", ignoreCase = true) -> NavigationDecision.Upgrade("https://" + url.substring("http://".length))
        scheme in EXTERNAL_SCHEMES -> NavigationDecision.External(scheme + url.substring(scheme.length)) // schéma en minuscules, comme l'attend Android
        else -> NavigationDecision.Block
    }
}

private val HTTP_SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

/** Adresse telle qu'elle s'affiche dans la barre du navigateur : sans « https:// » ni « / » final. */
fun displayUrl(url: String): String = url.trim().replace(HTTP_SCHEME, "").removeSuffix("/")
