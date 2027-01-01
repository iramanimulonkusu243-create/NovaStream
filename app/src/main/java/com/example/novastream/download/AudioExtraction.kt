package com.example.novastream.download

import java.util.Locale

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

/** Nom du fichier M4A pour un titre : lettres, chiffres et quelques signes, extension .m4a (jamais « clip.mp4.m4a »). */
fun m4aFileName(title: String): String = friendlyFileName(withoutMediaExtension(title), M4A_EXTENSION, "audio")

/**
 * Le titre sans l'extension d'un fichier vidéo ou son qui le termine (« clip.mp4 » → « clip »), pour ne pas la garder
 * devant « .m4a ». Une fin qui n'est pas une extension de média (« Musique 3.5 », « archive.zip ») reste telle quelle.
 */
fun withoutMediaExtension(title: String): String {
    val trimmed = title.trim()
    val dot = trimmed.lastIndexOf('.')
    if (dot <= 0 || dot == trimmed.length - 1) return trimmed
    val kind = kindOf(null, "x." + trimmed.substring(dot + 1))
    return if (kind == FileKind.VIDEO || kind == FileKind.AUDIO) trimmed.substring(0, dot).trimEnd() else trimmed
}

/** Préfixe des fichiers provisoires de l'extraction (dans le cache de l'application) et âge au-delà duquel ils sont des restes. */
const val TEMP_AUDIO_PREFIX = "audio-"
const val TEMP_AUDIO_MAX_AGE_MS = 60L * 60L * 1000L

private val TEMP_AUDIO_NAME = Regex(Regex.escape(TEMP_AUDIO_PREFIX) + "[-0-9]+\\." + Regex.escape(M4A_EXTENSION))

/** Nom d'un fichier provisoire ; [stamp] le rend unique. */
fun tempAudioName(stamp: Long): String = "$TEMP_AUDIO_PREFIX$stamp.$M4A_EXTENSION"

/**
 * Vrai pour un fichier provisoire d'extraction oublié : le nom est celui de [tempAudioName] et il n'a pas été touché depuis
 * plus d'une heure (l'application a été arrêtée en pleine extraction). Une extraction en cours écrit sans cesse dans le sien :
 * il n'est jamais assez vieux pour être supprimé.
 */
fun isStaleTempAudio(name: String, lastModifiedMs: Long, nowMs: Long): Boolean =
    TEMP_AUDIO_NAME.matches(name) && nowMs - lastModifiedMs > TEMP_AUDIO_MAX_AGE_MS

/** Clé qui relie le M4A au téléchargement numéro [downloadId]. */
fun extractSourceKey(downloadId: Long): String = EXTRACT_SOURCE_PREFIX + downloadId

/** Taille du tampon de lecture d'un échantillon, d'après la taille maximale annoncée par la piste (null si elle n'en annonce pas). */
fun sampleBufferSize(announced: Int?): Int = (announced ?: 0).coerceIn(MIN_SAMPLE_BUFFER, MAX_SAMPLE_BUFFER)

/** Le son d'une vidéo a-t-il des chances d'être de l'AAC ? Cela dépend de son conteneur (le fichier lui-même n'est pas encore là). */
enum class AacOdds { LIKELY, UNKNOWN, UNLIKELY }

/** Conteneurs dont le son est presque toujours de l'AAC. */
private val AAC_CONTAINERS = setOf("mp4", "m4v", "mov")

/** Conteneurs dont le son n'est pas de l'AAC (WebM, Ogg) ou que le téléphone ne sait pas lire pour en extraire le son. */
private val NO_AAC_CONTAINERS = setOf("webm", "ogv", "flv", "avi", "wmv", "mpg", "mpeg")

/** Conteneur d'une version : son extension, sinon celle de son type MIME, sinon celle de son adresse ; vide si rien ne le dit. */
private fun containerOf(file: AnalyzedFile): String {
    val declared = file.extension.trim().lowercase(Locale.ROOT)
    if (declared.isNotEmpty()) return declared
    extensionForMime(file.mimeType).takeIf { it.isNotEmpty() }?.let { return it }
    return extensionOf(file.url).takeIf { it in DOWNLOADABLE_EXTENSIONS }.orEmpty()
}

/** Les chances qu'une version contienne un son AAC, d'après son conteneur. MKV, 3GP (souvent de l'AMR) ou inconnu : on ne sait pas. */
fun aacOdds(file: AnalyzedFile): AacOdds = when (containerOf(file)) {
    in AAC_CONTAINERS -> AacOdds.LIKELY
    in NO_AAC_CONTAINERS -> AacOdds.UNLIKELY
    else -> AacOdds.UNKNOWN
}

/**
 * La vidéo à télécharger pour n'en garder que le son : la plus légère (taille connue), sinon la plus basse qualité
 * annoncée, sinon la première, parmi celles dont le son peut être copié en M4A. Les vidéos MP4 passent d'abord (leur son
 * est presque toujours de l'AAC) ; WebM, AVI, FLV… sont écartés d'avance (télécharger pour s'entendre dire « son non
 * compatible » gaspillerait les données du téléphone). Null quand la page ne propose aucune vidéo utilisable.
 */
fun lightestVideo(files: List<AnalyzedFile>): AnalyzedFile? {
    val usable = files.filter { it.kind == FileKind.VIDEO && aacOdds(it) != AacOdds.UNLIKELY }
    if (usable.isEmpty()) return null
    val videos = usable.filter { aacOdds(it) == AacOdds.LIKELY }.ifEmpty { usable }
    videos.filter { it.sizeBytes > 0L }.minByOrNull { it.sizeBytes }?.let { return it }
    videos.filter { qualityOrder(it.quality) > 0 }.minByOrNull { qualityOrder(it.quality) }?.let { return it }
    return videos.first()
}

/**
 * Les téléchargements terminés dont le son doit être extrait, dans l'ordre de la liste : ceux dont la case « son
 * seulement » est cochée et qui sont arrivés au bout.
 */
fun pendingExtractions(metas: List<DownloadMeta>, completedIds: Set<Long>): List<DownloadMeta> =
    metas.filter { it.extractAudio && it.id in completedIds }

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
