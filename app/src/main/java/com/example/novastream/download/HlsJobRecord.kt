package com.example.novastream.download

import org.json.JSONArray
import org.json.JSONObject

// Fonctions pures (sans dépendance Android autre que org.json) : elles sont couvertes par des tests unitaires.

/**
 * Numéros des téléchargements de flux HLS faits par NovaStream lui-même : ils commencent très haut pour ne jamais
 * croiser ceux du gestionnaire de téléchargements d'Android (qui compte à partir de 1).
 */
const val HLS_ID_BASE = 1_000_000_000_000L

fun isHlsJobId(id: Long): Boolean = id >= HLS_ID_BASE

/** Un téléchargement de flux HLS, en cours ou terminé : ce que l'écran « Mes dossiers » affiche. */
data class HlsJobRecord(
    val id: Long,
    /** Nom du fichier enregistré (avec son extension). */
    val fileName: String,
    val state: DownloadState,
    val bytes: Long,
    /** Taille totale estimée (d'après les morceaux déjà reçus) ; -1 tant qu'elle est inconnue. */
    val totalBytes: Long,
    val mimeType: String,
    val modifiedAt: Long,
    /** Adresse du fichier terminé (content://… ou file://…), null avant la fin. */
    val localUri: String?
) {
    val active: Boolean get() = state == DownloadState.PENDING || state == DownloadState.RUNNING

    fun toEntry(): DownloadEntry = DownloadEntry(
        id = id,
        title = fileName,
        state = state,
        bytes = bytes,
        totalBytes = totalBytes,
        mimeType = mimeType.takeIf { it.isNotBlank() },
        modifiedAt = modifiedAt,
        localUri = localUri
    )
}

const val MAX_HLS_RECORDS = 200

fun HlsJobRecord.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("name", fileName)
    .put("state", state.name)
    .put("bytes", bytes)
    .put("total", totalBytes)
    .put("mime", mimeType)
    .put("at", modifiedAt)
    .put("uri", localUri ?: "")

fun parseHlsJobRecord(item: JSONObject): HlsJobRecord? {
    val id = item.optLong("id", -1L)
    if (!isHlsJobId(id)) return null
    val state = DownloadState.entries.firstOrNull { it.name == item.optString("state") } ?: DownloadState.FAILED
    return HlsJobRecord(
        id = id,
        fileName = item.optString("name"),
        state = state,
        bytes = item.optLong("bytes", 0L),
        totalBytes = item.optLong("total", -1L),
        mimeType = item.optString("mime"),
        modifiedAt = item.optLong("at", 0L),
        localUri = item.optString("uri").takeIf { it.isNotBlank() }
    )
}

fun parseHlsJobRecords(raw: String?): List<HlsJobRecord> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::parseHlsJobRecord) }
    } catch (invalid: Exception) {
        emptyList()
    }
}

fun writeHlsJobRecords(items: List<HlsJobRecord>): String {
    val array = JSONArray()
    items.forEach { array.put(it.toJson()) }
    return array.toString()
}

/** La liste avec [item] en tête (il remplace l'ancien du même numéro), limitée aux [MAX_HLS_RECORDS] plus récents. */
fun withHlsRecord(list: List<HlsJobRecord>, item: HlsJobRecord): List<HlsJobRecord> =
    (listOf(item) + list.filterNot { it.id == item.id }).take(MAX_HLS_RECORDS)

/** Au démarrage de l'application, un téléchargement resté « en cours » a été interrompu : il passe en échec. */
fun markInterrupted(list: List<HlsJobRecord>): List<HlsJobRecord> =
    list.map { if (it.active) it.copy(state = DownloadState.FAILED) else it }

/** Le nom de fichier avec l'extension [extension] (« Clip (720P).ts » → « Clip (720P).mp4 ») ; un autre suffixe est gardé dans le titre. */
fun withHlsExtension(fileName: String, extension: String): String {
    val name = fileName.trim()
    val current = extensionOf(name)
    return when {
        current == extension -> name
        current == "ts" || current == "mp4" -> name.substringBeforeLast('.') + "." + extension
        else -> "$name.$extension"
    }
}

/** Un nom libre dans [taken] : « Clip.ts », puis « Clip (1).ts », « Clip (2).ts »… */
fun uniqueFileName(name: String, taken: (String) -> Boolean): String {
    if (!taken(name)) return name
    val extension = extensionOf(name)
    val stem = if (extension.isNotEmpty()) name.substringBeforeLast('.') else name
    var counter = 1
    while (counter < 1000) {
        val candidate = if (extension.isNotEmpty()) "$stem ($counter).$extension" else "$stem ($counter)"
        if (!taken(candidate)) return candidate
        counter++
    }
    return name
}
