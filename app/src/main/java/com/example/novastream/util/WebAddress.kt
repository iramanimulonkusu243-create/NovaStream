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
