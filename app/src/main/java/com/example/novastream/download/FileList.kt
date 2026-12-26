package com.example.novastream.download

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/** Ordre de tri des listes de « Mes fichiers » (menu à trois points de l'en-tête). */
enum class SortOrder { DATE, NAME, SIZE }

/** Ce que montrent les onglets Téléchargements (tout), Vidéos et Musique. */
enum class FileFilter { ALL, VIDEOS, MUSIC }

fun FileKind.matches(filter: FileFilter): Boolean = when (filter) {
    FileFilter.ALL -> true
    FileFilter.VIDEOS -> this == FileKind.VIDEO
    FileFilter.MUSIC -> this == FileKind.AUDIO
}

/** Un fichier terminé de « Mes fichiers », quelle que soit son origine (téléchargement, statut WhatsApp enregistré). */
data class FileItem(
    /** « d12 » pour le téléchargement numéro 12, « s… » pour un statut enregistré : stable d'un rafraîchissement à l'autre. */
    val key: String,
    /** Nom affiché (sans extension). */
    val title: String,
    val kind: FileKind,
    val mimeType: String,
    val sizeBytes: Long,
    /** Extension sans point, en minuscules ; vide si elle est inconnue. */
    val extension: String,
    val quality: String,
    val modifiedAt: Long,
    val posterUrl: String,
    val pageUrl: String,
    /** Numéro dans le gestionnaire de téléchargements d'Android ; null pour un statut enregistré. */
    val downloadId: Long?,
    /** Adresse d'un statut enregistré ; null pour un téléchargement (elle se demande à l'ouverture). */
    val uri: String?,
    /** Emplacement du fichier sur le téléphone (/storage/emulated/0/Download/NovaStream/…), vide s'il n'est pas connu. */
    val path: String = ""
)

/** Identifiant dans l'espace privé, ou null si ce n'est pas un fichier privé. */
val FileItem.privateId: String? get() = if (key.startsWith("p")) key.substring(1) else null

/** Le chemin d'une adresse locale `file:///…` (décodée), sinon vide : une adresse `content://` ne dit rien du dossier. */
fun pathOfLocalUri(localUri: String?): String {
    val text = localUri?.trim().orEmpty()
    if (!text.startsWith("file:")) return ""
    return try {
        java.net.URI(text).path.orEmpty()
    } catch (invalid: Exception) {
        ""
    }
}

/** Nom d'un fichier sans son extension (« Clip 720P.mp4 » → « Clip 720P ») ; inchangé si l'extension n'est pas reconnue. */
fun displayNameOf(fileName: String): String {
    val name = fileName.trim()
    return if (extensionOf(name).isNotEmpty()) name.substringBeforeLast('.').trim().ifEmpty { name } else name
}

/** La ligne d'un téléchargement terminé ; [meta] (nom, qualité, miniature, page) vient de NovaStream, le reste du gestionnaire d'Android. */
fun fileItemOf(entry: DownloadEntry, meta: DownloadMeta?): FileItem {
    val mime = entry.mimeType.orEmpty()
    val detected = kindOf(mime, entry.title)
    return FileItem(
        key = "d${entry.id}",
        title = meta?.title?.trim()?.takeIf { it.isNotEmpty() } ?: displayNameOf(entry.title),
        kind = if (detected != FileKind.OTHER) detected else meta?.kind ?: FileKind.OTHER,
        mimeType = mime,
        sizeBytes = if (entry.totalBytes > 0L) entry.totalBytes else entry.bytes,
        extension = extensionOf(entry.title),
        quality = meta?.quality.orEmpty(),
        modifiedAt = entry.modifiedAt,
        posterUrl = meta?.posterUrl.orEmpty(),
        pageUrl = meta?.pageUrl.orEmpty(),
        downloadId = entry.id,
        uri = null,
        path = pathOfLocalUri(entry.localUri)
    )
}

/** La ligne d'un statut WhatsApp (ou d'une autre image ou vidéo) enregistré par NovaStream ; sa taille se lit sur le fichier. */
fun savedStatusItemOf(uri: String, name: String, mimeType: String, savedAt: Long): FileItem = FileItem(
    key = "s$uri",
    title = displayNameOf(name),
    kind = kindOf(mimeType, name),
    mimeType = mimeType,
    sizeBytes = 0L,
    extension = extensionOf(name),
    quality = "",
    modifiedAt = savedAt,
    posterUrl = "",
    pageUrl = "",
    downloadId = null,
    uri = uri,
    path = pathOfLocalUri(uri)
)

/** La liste triée : date (récent d'abord), nom (A → Z, sans tenir compte des majuscules) ou taille (gros d'abord). */
fun sortItems(items: List<FileItem>, order: SortOrder): List<FileItem> {
    val byDate = items.sortedByDescending { it.modifiedAt }
    return when (order) {
        SortOrder.DATE -> byDate
        SortOrder.NAME -> byDate.sortedWith(compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.title })
        SortOrder.SIZE -> byDate.sortedByDescending { it.sizeBytes }
    }
}

/** Date au format « 2026-12-19 » ; vide si elle est inconnue. */
fun fileDateText(millis: Long, zone: TimeZone = TimeZone.getDefault()): String {
    if (millis <= 0L) return ""
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
    format.timeZone = zone
    return format.format(Date(millis))
}

/** « 61,62 Mo | MP4 | 2026-12-19 » : taille, type et date, sans les parties inconnues. */
fun fileInfoLine(sizeText: String, extension: String, millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
    listOf(sizeText, extension.uppercase(Locale.ROOT), fileDateText(millis, zone))
        .filter { it.isNotBlank() }
        .joinToString(" | ")

/** Un téléchargement qui n'est pas terminé : en attente, en cours, en pause ou échoué. */
data class ActiveItem(
    val id: Long,
    val title: String,
    val kind: FileKind,
    val quality: String,
    val posterUrl: String,
    val state: DownloadState,
    val bytes: Long,
    val totalBytes: Long,
    /** Vitesse lissée (octets par seconde), 0 tant qu'elle n'est pas connue. */
    val bytesPerSecond: Long,
    /** Vrai pour un téléchargement « son seulement » : la ligne annonce un M4A au lieu de la qualité de la vidéo. */
    val audioOnly: Boolean = false
) {
    /** Avancement de 0 à 1, ou null quand la taille totale est inconnue. */
    val progress: Float? get() =
        if (totalBytes > 0L) (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null

    /** Ce qui s'affiche en coin de miniature : « M4A » pour un son seulement, sinon la qualité choisie. */
    val badge: String get() = if (audioOnly) M4A_EXTENSION.uppercase(java.util.Locale.ROOT) else quality
}

fun activeItemOf(entry: DownloadEntry, meta: DownloadMeta?, bytesPerSecond: Long): ActiveItem {
    val detected = kindOf(entry.mimeType, entry.title)
    return ActiveItem(
        id = entry.id,
        title = meta?.title?.trim()?.takeIf { it.isNotEmpty() } ?: displayNameOf(entry.title),
        kind = if (detected != FileKind.OTHER) detected else meta?.kind ?: FileKind.OTHER,
        quality = meta?.quality.orEmpty(),
        posterUrl = meta?.posterUrl.orEmpty(),
        state = entry.state,
        bytes = entry.bytes,
        totalBytes = entry.totalBytes,
        bytesPerSecond = bytesPerSecond,
        audioOnly = meta?.extractAudio == true
    )
}

/** Ce que dit la ligne d'un téléchargement : en attente, en pause, échoué, ou en cours avec vitesse et temps restant. */
sealed interface ActiveStatus {
    data object Waiting : ActiveStatus

    data object Paused : ActiveStatus

    data object Failed : ActiveStatus

    data class Running(val bytesPerSecond: Long, val etaSeconds: Long?) : ActiveStatus
}

fun activeStatusOf(item: ActiveItem): ActiveStatus = when (item.state) {
    DownloadState.FAILED -> ActiveStatus.Failed
    DownloadState.PAUSED -> ActiveStatus.Paused
    DownloadState.PENDING -> ActiveStatus.Waiting
    // Lancé mais rien reçu et aucune taille connue : le serveur n'a pas encore répondu.
    DownloadState.RUNNING ->
        if (item.bytes <= 0L && item.totalBytes <= 0L) {
            ActiveStatus.Waiting
        } else {
            val remaining = if (item.totalBytes > 0L) item.totalBytes - item.bytes else 0L
            ActiveStatus.Running(item.bytesPerSecond, etaSeconds(remaining, item.bytesPerSecond))
        }
    // Un téléchargement terminé n'est pas dans cette liste ; par prudence il n'affiche pas de vitesse.
    DownloadState.COMPLETED -> ActiveStatus.Running(0L, null)
}
