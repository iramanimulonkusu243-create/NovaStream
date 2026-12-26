package com.example.novastream.download

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.
//
// Extraction du son d'une vidéo téléchargée : la piste AAC de la vidéo est recopiée telle quelle (sans être recompressée,
// donc sans perte) dans un fichier M4A. Les vidéos dont le son n'est pas de l'AAC (WebM, par exemple) ne sont pas touchées.

/** Type MIME d'une piste son AAC, tel que MediaExtractor le donne. */
const val MIME_AAC = "audio/mp4a-latm"

/** Type MIME et extension d'un fichier M4A (son AAC dans un conteneur MP4). */
const val M4A_MIME_TYPE = "audio/mp4"
const val M4A_EXTENSION = "m4a"

/** Préfixe de la clé qui relie un M4A enregistré au téléchargement dont il vient (évite de l'extraire deux fois). */
const val EXTRACT_SOURCE_PREFIX = "extract:"

/** Tampon de lecture d'un échantillon : au moins 1 Mio, ou la taille annoncée par la piste si elle est plus grande, 16 Mio au plus. */
const val MIN_SAMPLE_BUFFER = 1 shl 20
const val MAX_SAMPLE_BUFFER = 16 shl 20

/** Numéro de la première piste AAC parmi les types MIME des pistes d'un fichier, ou null s'il n'y en a pas. */
fun pickAacTrack(trackMimes: List<String?>): Int? {
    val index = trackMimes.indexOfFirst { it != null && it.trim().equals(MIME_AAC, ignoreCase = true) }
    return if (index >= 0) index else null
}

/** Nom du fichier M4A pour un titre : lettres, chiffres et quelques signes, extension .m4a. */
fun m4aFileName(title: String): String = friendlyFileName(title, M4A_EXTENSION, "audio")

/** Clé qui relie le M4A au téléchargement numéro [downloadId]. */
fun extractSourceKey(downloadId: Long): String = EXTRACT_SOURCE_PREFIX + downloadId

/** Taille du tampon de lecture d'un échantillon, d'après la taille maximale annoncée par la piste (null si elle n'en annonce pas). */
fun sampleBufferSize(announced: Int?): Int = (announced ?: 0).coerceIn(MIN_SAMPLE_BUFFER, MAX_SAMPLE_BUFFER)

/**
 * La vidéo à télécharger pour n'en garder que le son : la plus légère (taille connue), sinon la plus basse qualité
 * annoncée, sinon la première. Null quand la page ne propose aucune vidéo (rien à extraire).
 */
fun lightestVideo(files: List<AnalyzedFile>): AnalyzedFile? {
    val videos = files.filter { it.kind == FileKind.VIDEO }
    if (videos.isEmpty()) return null
    videos.filter { it.sizeBytes > 0L }.minByOrNull { it.sizeBytes }?.let { return it }
    videos.filter { qualityOrder(it.quality) > 0 }.minByOrNull { qualityOrder(it.quality) }?.let { return it }
    return videos.first()
}

/**
 * Les téléchargements terminés dont le son doit être extrait, dans l'ordre de la liste : ceux dont la case « son
 * seulement » est cochée, qui sont arrivés au bout, et qui ne sont pas déjà en cours d'extraction ([busyIds]).
 */
fun pendingExtractions(metas: List<DownloadMeta>, completedIds: Set<Long>, busyIds: Set<Long>): List<DownloadMeta> =
    metas.filter { it.extractAudio && it.id in completedIds && it.id !in busyIds }

/**
 * Un nom qui n'existe pas encore : [name] tel quel, sinon « nom (1).m4a », « nom (2).m4a »… ([exists] dit si un nom est pris).
 * Sert à ne jamais écraser un fichier existant (Android 9 et inférieur ; les versions récentes renomment toutes seules).
 */
fun uniqueName(name: String, exists: (String) -> Boolean): String {
    if (!exists(name)) return name
    val dot = name.lastIndexOf('.')
    val stem = if (dot > 0) name.substring(0, dot) else name
    val extension = if (dot > 0) name.substring(dot) else ""
    var counter = 1
    while (counter < MAX_UNIQUE_TRIES) {
        val candidate = "$stem ($counter)$extension"
        if (!exists(candidate)) return candidate
        counter++
    }
    return "$stem (${System.nanoTime()})$extension"
}

private const val MAX_UNIQUE_TRIES = 1000
