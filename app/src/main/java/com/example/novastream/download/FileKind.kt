package com.example.novastream.download

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/** Famille d'un fichier : décide de la section de la feuille de téléchargement et de l'onglet de « Mes fichiers ». */
enum class FileKind { VIDEO, AUDIO, IMAGE, DOCUMENT, ARCHIVE, APP, OTHER }

private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mkv", "webm", "avi", "mov", "wmv", "flv", "3gp", "3g2", "mpg", "mpeg", "ogv")
private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "oga", "opus", "wma", "amr", "mka")
private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif", "heic", "heif", "ico")
private val DOCUMENT_EXTENSIONS = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "rtf", "csv", "epub", "mobi", "json", "xml"
)
private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso")
private val APP_EXTENSIONS = setOf("apk", "xapk", "apks", "aab")

/** Extensions qu'un lien de page peut désigner comme « fichier à télécharger ». */
val DOWNLOADABLE_EXTENSIONS: Set<String> =
    VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + IMAGE_EXTENSIONS + DOCUMENT_EXTENSIONS + ARCHIVE_EXTENSIONS + APP_EXTENSIONS

private val STREAM_EXTENSIONS = setOf("m3u8", "mpd", "ism", "f4m")
private val STREAM_MIME_TYPES = setOf(
    "application/vnd.apple.mpegurl",
    "application/x-mpegurl",
    "audio/mpegurl",
    "audio/x-mpegurl",
    "application/dash+xml",
    "application/vnd.ms-sstr+xml"
)

/** Extension (minuscules, sans point) du dernier élément du chemin d'une adresse ou d'un nom ; vide s'il n'y en a pas. */
fun extensionOf(nameOrUrl: String): String {
    val withoutQuery = nameOrUrl.trim().substringBefore('#').substringBefore('?')
    val lastPart = withoutQuery.substringAfterLast('/').substringAfterLast('\\')
    if (!lastPart.contains('.')) return ""
    val extension = lastPart.substringAfterLast('.').lowercase(Locale.ROOT)
    return if (extension.length in 1..6 && extension.all { it in 'a'..'z' || it in '0'..'9' }) extension else ""
}

/** Vrai pour une liste de lecture en flux (HLS, DASH…) : elle se lit en direct mais ne se télécharge pas comme un fichier. */
fun isStreamingManifest(mimeType: String?, nameOrUrl: String = ""): Boolean {
    val mime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return mime in STREAM_MIME_TYPES || extensionOf(nameOrUrl) in STREAM_EXTENSIONS
}

/** Famille d'un fichier d'après son type MIME, sinon son extension ; [FileKind.OTHER] si rien n'est reconnu. */
fun kindOf(mimeType: String?, nameOrUrl: String = ""): FileKind {
    val mime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    when {
        mime.startsWith("video/") -> return FileKind.VIDEO
        mime.startsWith("audio/") -> return FileKind.AUDIO
        mime.startsWith("image/") -> return FileKind.IMAGE
        mime == "application/pdf" || mime.startsWith("text/") ||
            mime.startsWith("application/vnd.openxmlformats") || mime.startsWith("application/vnd.ms-") ||
            mime.startsWith("application/msword") || mime == "application/epub+zip" -> return FileKind.DOCUMENT
        mime == "application/zip" || mime == "application/x-rar-compressed" || mime == "application/vnd.rar" ||
            mime == "application/x-7z-compressed" || mime == "application/gzip" || mime == "application/x-tar" -> return FileKind.ARCHIVE
        mime == "application/vnd.android.package-archive" -> return FileKind.APP
    }
    val extension = extensionOf(nameOrUrl)
    return when (extension) {
        in VIDEO_EXTENSIONS -> FileKind.VIDEO
        in AUDIO_EXTENSIONS -> FileKind.AUDIO
        in IMAGE_EXTENSIONS -> FileKind.IMAGE
        in DOCUMENT_EXTENSIONS -> FileKind.DOCUMENT
        in ARCHIVE_EXTENSIONS -> FileKind.ARCHIVE
        in APP_EXTENSIONS -> FileKind.APP
        else -> FileKind.OTHER
    }
}

/** Extension à donner à un fichier d'un type MIME courant (sans point) ; vide si le type n'est pas dans la liste. */
fun extensionForMime(mimeType: String?): String =
    when (mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)) {
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        "video/x-matroska" -> "mkv"
        "video/3gpp" -> "3gp"
        "video/quicktime" -> "mov"
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/mp4", "audio/x-m4a", "audio/m4a" -> "m4a"
        "audio/aac" -> "aac"
        "audio/ogg" -> "ogg"
        "audio/opus" -> "opus"
        "audio/wav", "audio/x-wav" -> "wav"
        "audio/flac" -> "flac"
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        "image/avif" -> "avif"
        "application/pdf" -> "pdf"
        "application/zip" -> "zip"
        else -> ""
    }


/** Ressource explicitement identifiée comme sticker, emoji ou réaction plutôt que média de contenu. */
fun isStickerResource(url: String, label: String = ""): Boolean {
    val marker = Regex("""(?:^|[\\/._?&=\\-])(stickers?|emoji|emoticons?|reactions?|giphy|tenor)(?:$|[\\/._?&=\\-])""", RegexOption.IGNORE_CASE)
    return marker.containsMatchIn(url) || marker.containsMatchIn(label)
}
