package com.example.novastream.download

private const val MAX_FILE_NAME_LENGTH = 100
private val UNSAFE_CHARACTERS = Regex("[^A-Za-z0-9._-]")
private val REPEATED_DOTS = Regex("\\.{2,}")

/**
 * Nom de fichier sûr pour Téléchargements/NovaStream : pas de chemin, pas de caractères spéciaux,
 * pas de fichier caché, longueur limitée en gardant l'extension. Fonction pure, testée.
 */
fun sanitizeFileName(raw: String, fallback: String = "novastream.file"): String {
    var name = raw.substringAfterLast('/').substringAfterLast('\\').trim()
    name = name.replace(UNSAFE_CHARACTERS, "_")
    name = name.replace(REPEATED_DOTS, ".")
    name = name.trimStart('.', '_')
    if (name.isBlank()) return fallback
    if (name.length > MAX_FILE_NAME_LENGTH) {
        val extension = name.substringAfterLast('.', "")
        name = if (extension.isNotEmpty() && extension.length <= 10 && name.contains('.')) {
            name.take(MAX_FILE_NAME_LENGTH - extension.length - 1) + "." + extension
        } else {
            name.take(MAX_FILE_NAME_LENGTH)
        }
    }
    return name
}
