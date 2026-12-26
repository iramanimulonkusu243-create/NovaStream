package com.example.novastream.download

import org.json.JSONArray
import org.json.JSONObject

// Fonctions pures (sans dépendance Android autre que org.json) : elles sont couvertes par des tests unitaires.

/**
 * Ce que NovaStream sait d'un téléchargement lancé depuis le navigateur, en plus de ce que dit le gestionnaire de
 * téléchargements d'Android : le nom affiché (modifiable), la qualité choisie, la miniature et la page d'origine.
 */
data class DownloadMeta(
    /** Numéro du téléchargement dans le gestionnaire de téléchargements d'Android. */
    val id: Long,
    val title: String,
    val kind: FileKind,
    /** Qualité choisie (« 720P HD », « 1200 px »…), vide si elle n'a pas de sens. */
    val quality: String,
    /** Adresse https de la miniature, vide s'il n'y en a pas. */
    val posterUrl: String,
    /** Page d'où vient le fichier. */
    val pageUrl: String,
    val createdAt: Long,
    /**
     * Vrai pour un téléchargement « son seulement » : la vidéo n'est qu'un intermédiaire, NovaStream en extrait le son
     * (M4A) une fois le téléchargement terminé, puis la supprime. Remis à faux si l'extraction échoue (la vidéo est gardée).
     */
    val extractAudio: Boolean = false
)

const val MAX_DOWNLOAD_META = 500

fun DownloadMeta.toJson(): JSONObject {
    val json = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("kind", kind.name)
        .put("quality", quality)
        .put("poster", posterUrl)
        .put("page", pageUrl)
        .put("at", createdAt)
    // Écrit seulement quand il est vrai : les anciennes données et celles des téléchargements ordinaires restent identiques.
    if (extractAudio) json.put("extract", true)
    return json
}

fun parseDownloadMeta(item: JSONObject): DownloadMeta? {
    val id = item.optLong("id", -1L)
    if (id < 0L) return null
    val kind = FileKind.entries.firstOrNull { it.name == item.optString("kind") } ?: FileKind.OTHER
    return DownloadMeta(
        id = id,
        title = item.optString("title"),
        kind = kind,
        quality = item.optString("quality"),
        posterUrl = item.optString("poster"),
        pageUrl = item.optString("page"),
        createdAt = item.optLong("at", 0L),
        extractAudio = item.optBoolean("extract", false)
    )
}

fun parseDownloadMetaList(raw: String?): List<DownloadMeta> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(::parseDownloadMeta) }
    } catch (invalid: Exception) {
        emptyList()
    }
}

fun writeDownloadMetaList(items: List<DownloadMeta>): String {
    val array = JSONArray()
    items.forEach { array.put(it.toJson()) }
    return array.toString()
}

/** La liste avec [item] en tête (il remplace l'ancien du même numéro), limitée aux [MAX_DOWNLOAD_META] plus récents. */
fun withMeta(list: List<DownloadMeta>, item: DownloadMeta): List<DownloadMeta> =
    (listOf(item) + list.filterNot { it.id == item.id }).take(MAX_DOWNLOAD_META)

fun withoutMeta(list: List<DownloadMeta>, id: Long): List<DownloadMeta> = list.filterNot { it.id == id }

fun withTitle(list: List<DownloadMeta>, id: Long, title: String): List<DownloadMeta> =
    list.map { if (it.id == id) it.copy(title = title) else it }
