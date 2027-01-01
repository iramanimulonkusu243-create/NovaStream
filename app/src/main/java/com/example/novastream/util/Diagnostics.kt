package com.example.novastream.util

// Diagnostics provisoires du navigateur intégré : fonctions pures (sans classes Android) pour pouvoir les tester sur la JVM.
// Rien n'est envoyé nulle part : les lignes s'affichent à l'écran et ne sortent du téléphone que si la personne les copie.

/** Début du message que le script de diagnostic écrit dans la console de la page (voir FACEBOOK_DIAGNOSTIC_SCRIPT). */
const val DIAGNOSTIC_PREFIX = "NOVA_DIAG|"

/** Longueur maximale d'une ligne de diagnostic (une pile d'appels tient dans ce nombre de caractères). */
const val MAX_DIAGNOSTIC_TEXT = 900

private const val MAX_ADDRESS = 160

/** Les premières lignes (souvent la cause) puis les dernières (l'état final) : le total ne dépasse jamais FIRST + LAST. */
private const val KEEP_FIRST = 20
private const val KEEP_LAST = 40

/**
 * L'adresse sans « https:// », sans paramètres (« ? ») ni fragment (« # ») : l'hôte et le chemin seulement. Les paramètres
 * peuvent contenir des identifiants ou des jetons ; ils ne sont jamais affichés ni copiés.
 */
fun diagnosticAddress(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return "?"
    val withoutScheme = if (value.contains("://")) value.substringAfter("://") else value
    return withoutScheme.substringBefore('#').substringBefore('?').ifEmpty { "?" }.take(MAX_ADDRESS)
}

private val INTENT_PACKAGE = Regex(";package=([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+)")

/**
 * Adresse d'une navigation pour le diagnostic : l'hôte et le chemin d'une adresse http(s) ; pour une page vide, « about:blank » ;
 * pour tout autre schéma (intent:, fb:, market:…) seulement le schéma, et pour intent: le nom de l'application visée. Le reste
 * de ces adresses (identifiants, jetons) n'est jamais gardé. Sert à voir si NovaStream refuse une navigation dont une page a besoin.
 */
fun diagnosticNavigation(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)) return diagnosticAddress(value)
    val scheme = value.substringBefore(':', missingDelimiterValue = "").lowercase()
    if (scheme.isEmpty() || scheme.length > 24 || !scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) return "?"
    if (scheme == "about") return value.substringBefore('#').substringBefore('?').lowercase().take(30)
    val app = if (scheme == "intent") INTENT_PACKAGE.find(value)?.groupValues?.get(1) else null
    return if (app != null) "intent: (application $app)" else "$scheme:…"
}

// Un « ? » suivi de paramètres, jusqu'à un espace, un guillemet ou une parenthèse. Les numéros « :ligne:colonne » qui terminent
// une adresse dans une pile d'appels (…/a.js?x=1:62:1234) sont gardés : on arrête avant eux.
private val QUERY_IN_TEXT = Regex("\\?[^\\s'\"<>)\\]]*?(?=(?::\\d+){0,2}(?:[\\s)\\]'\"]|$))")

/**
 * Retire de [text] les paramètres d'adresse (ce qui suit un « ? ») et coupe le texte à [MAX_DIAGNOSTIC_TEXT] caractères.
 * Les messages d'erreur d'une page peuvent citer des adresses complètes avec des identifiants.
 */
fun scrubDiagnosticText(text: String?): String =
    QUERY_IN_TEXT.replace(text.orEmpty(), "?…").take(MAX_DIAGNOSTIC_TEXT)

/** Ajoute [message] à [lines] en gardant les 20 premières lignes et les 40 dernières (60 au plus). */
fun appendDiagnostic(lines: List<String>, message: String): List<String> {
    val next = lines + message.take(MAX_DIAGNOSTIC_TEXT)
    return if (next.size <= KEEP_FIRST + KEEP_LAST) next else next.take(KEEP_FIRST) + next.takeLast(KEEP_LAST)
}

/** Le texte rendu par WebView.evaluateJavascript est entouré de guillemets JSON : on les retire (et leurs échappements). */
fun tidyJsResult(result: String?): String {
    val text = result.orEmpty().trim()
    val inner = if (text.length >= 2 && text.startsWith('"') && text.endsWith('"')) text.substring(1, text.length - 1) else text
    return inner.replace("\\\"", "\"").replace("\\\\", "\\")
}
