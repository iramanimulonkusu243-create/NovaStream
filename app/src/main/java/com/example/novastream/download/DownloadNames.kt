package com.example.novastream.download

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

private const val MAX_FILE_NAME = 100

/**
 * Nom de fichier lisible à partir d'un titre : lettres (accents compris), chiffres et quelques signes ; tout le reste
 * (barres, deux-points, guillemets, emojis…) devient une simple espace. Pas de fichier caché, pas de double extension,
 * longueur limitée (extension comprise). [extension] sans point ; [fallback] si le titre ne contient rien d'utilisable.
 */
fun friendlyFileName(title: String, extension: String = "", fallback: String = "novastream"): String {
    val ext = extension.trim().trimStart('.').lowercase(Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }.take(6)
    val builder = StringBuilder()
    var pendingSpace = false
    var index = 0
    while (index < title.length) {
        val codePoint = title.codePointAt(index)
        index += Character.charCount(codePoint)
        val kept = Character.isLetterOrDigit(codePoint) || codePoint.toChar() in "._-()[]" && codePoint < 128
        if (kept) {
            if (pendingSpace && builder.isNotEmpty()) builder.append(' ')
            pendingSpace = false
            builder.appendCodePoint(codePoint)
        } else {
            pendingSpace = true
        }
    }
    var base = builder.toString().replace(Regex("""\.{2,}"""), ".")
    if (ext.isNotEmpty() && base.endsWith(".$ext", ignoreCase = true)) base = base.dropLast(ext.length + 1)
    base = base.trim().trimStart('.', ' ', '_', '-').trimEnd('.', ' ', '_', '-')
    val room = MAX_FILE_NAME - if (ext.isEmpty()) 0 else ext.length + 1
    if (base.length > room) {
        base = base.take(room)
        if (base.isNotEmpty() && Character.isHighSurrogate(base.last())) base = base.dropLast(1)
        base = base.trimEnd('.', ' ', '_', '-')
    }
    if (base.isEmpty()) base = fallback
    return if (ext.isEmpty()) base else "$base.$ext"
}

/** Titre proposé pour un fichier : le titre donné, sinon le nom de la page, sinon le nom de fichier de l'adresse (sans extension). */
fun proposedTitle(title: String, pageTitle: String, url: String): String {
    fun clean(text: String) = text.replace(Regex("""\s+"""), " ").trim().take(120)
    clean(title).takeIf { it.isNotEmpty() }?.let { return it }
    clean(pageTitle).takeIf { it.isNotEmpty() }?.let { return it }
    val last = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
    val stem = if (extensionOf(last).isNotEmpty()) last.substringBeforeLast('.') else last
    return clean(stem.replace('_', ' ').replace('-', ' '))
}

private val DISPOSITION_STAR = Regex("""filename\*\s*=\s*[^']*'[^']*'([^;]+)""", RegexOption.IGNORE_CASE)
private val DISPOSITION_PLAIN = Regex("""filename\s*=\s*("([^"]*)"|[^;]+)""", RegexOption.IGNORE_CASE)

/** Nom de fichier annoncé par l'en-tête Content-Disposition (`filename*=UTF-8''a%20b.mp4` ou `filename="a b.mp4"`), sinon null. */
fun dispositionFileName(disposition: String?): String? {
    val text = disposition?.trim().orEmpty()
    if (text.isEmpty()) return null
    DISPOSITION_STAR.find(text)?.let { match ->
        val decoded = try {
            java.net.URLDecoder.decode(match.groupValues[1].trim().replace("+", "%2B"), "UTF-8")
        } catch (invalid: Exception) {
            null
        }
        decoded?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    }
    DISPOSITION_PLAIN.find(text)?.let { match ->
        val value = match.groups[2]?.value ?: match.groupValues[1]
        value.trim().trim('"').substringAfterLast('/').substringAfterLast('\\').trim().takeIf { it.isNotEmpty() }?.let { return it }
    }
    return null
}

/**
 * Extension (sans point) à donner au fichier : celle du nom annoncé par le serveur, sinon celle de l'adresse si elle est
 * celle d'un fichier connu, sinon celle du type MIME ; vide si rien ne la donne.
 */
fun chooseExtension(url: String, disposition: String?, mimeType: String?): String {
    dispositionFileName(disposition)?.let { name ->
        val fromName = extensionOf(name)
        if (fromName.isNotEmpty()) return fromName
    }
    val fromUrl = extensionOf(url)
    if (fromUrl in DOWNLOADABLE_EXTENSIONS) return fromUrl
    return extensionForMime(mimeType)
}

/** Nom du fichier enregistré : le titre, suivi de la qualité entre parenthèses quand [withQuality], puis l'extension. */
fun downloadFileName(title: String, quality: String, extension: String, withQuality: Boolean): String =
    friendlyFileName(if (withQuality && quality.isNotBlank()) "$title ($quality)" else title, extension)
