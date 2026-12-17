package com.example.novastream.data

// Règles de l'historique de recherche : fonctions pures (testées), le stockage est dans SearchHistoryStore.

/** Nombre de recherches gardées. */
const val MAX_SEARCH_HISTORY = 20

/** Longueur maximale d'une recherche (le serveur coupe au-delà de 200 caractères). */
const val MAX_QUERY_LENGTH = 200

private val SPACES = Regex("\\s+")

/** Recherche nettoyée : espaces superflus retirés, longueur limitée. Vide si rien d'exploitable. */
fun normalizeQuery(raw: String): String = raw.trim().replace(SPACES, " ").take(MAX_QUERY_LENGTH).trim()

/** Ajoute une recherche en tête de l'historique ; une recherche identique (casse ignorée) est déplacée, pas dupliquée. */
fun addToHistory(current: List<String>, raw: String, max: Int = MAX_SEARCH_HISTORY): List<String> {
    val query = normalizeQuery(raw)
    if (query.isEmpty()) return current
    return (listOf(query) + current.filterNot { it.equals(query, ignoreCase = true) }).take(max)
}

fun removeFromHistory(current: List<String>, raw: String): List<String> {
    val query = normalizeQuery(raw)
    return current.filterNot { it.equals(query, ignoreCase = true) }
}
