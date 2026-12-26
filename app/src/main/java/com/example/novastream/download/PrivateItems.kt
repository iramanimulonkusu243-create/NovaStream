package com.example.novastream.download

import org.json.JSONArray
import org.json.JSONObject

// Fonctions pures (sans dépendance Android autre que org.json) : elles sont couvertes par des tests unitaires.

/**
 * Un fichier de l'espace privé : copié dans le stockage interne de NovaStream, donc absent de la galerie et des autres
 * applications. [id] est aussi le nom du fichier dans le dossier privé.
 */
data class PrivateItem(
    val id: String,
    /** Nom affiché (sans extension). */
    val title: String,
    val kind: FileKind,
    val mimeType: String,
    val extension: String,
    val sizeBytes: Long,
    val quality: String,
    val addedAt: Long
)

/** Un nom de fichier sûr : lettres, chiffres et tirets seulement (pas de « .. », pas de barre oblique). */
fun isSafePrivateId(id: String): Boolean = id.length in 1..64 && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

fun PrivateItem.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("kind", kind.name)
    .put("mime", mimeType)
    .put("ext", extension)
    .put("size", sizeBytes)
    .put("quality", quality)
    .put("at", addedAt)

fun parsePrivateItem(item: JSONObject): PrivateItem? {
    val id = item.optString("id")
    if (!isSafePrivateId(id)) return null
    return PrivateItem(
        id = id,
        title = item.optString("title"),
        kind = FileKind.entries.firstOrNull { it.name == item.optString("kind") } ?: FileKind.OTHER,
        mimeType = item.optString("mime"),
        extension = item.optString("ext"),
        sizeBytes = item.optLong("size", 0L),
        quality = item.optString("quality"),
        addedAt = item.optLong("at", 0L)
    )
}

fun parsePrivateItems(raw: String?): List<PrivateItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::parsePrivateItem) }
    } catch (invalid: Exception) {
        emptyList()
    }
}

fun writePrivateItems(items: List<PrivateItem>): String {
    val array = JSONArray()
    items.forEach { array.put(it.toJson()) }
    return array.toString()
}

/** La ligne de « Mes dossiers » d'un fichier privé ; [uri] est l'adresse du fichier dans le dossier privé. */
fun privateFileItemOf(item: PrivateItem, uri: String): FileItem = FileItem(
    key = "p${item.id}",
    title = item.title,
    kind = item.kind,
    mimeType = item.mimeType,
    sizeBytes = item.sizeBytes,
    extension = item.extension,
    quality = item.quality,
    modifiedAt = item.addedAt,
    posterUrl = "",
    pageUrl = "",
    downloadId = null,
    uri = uri
)
