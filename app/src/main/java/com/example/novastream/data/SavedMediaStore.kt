package com.example.novastream.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Un fichier que NovaStream a enregistré dans la galerie du téléphone (statut WhatsApp). */
data class SavedMedia(
    /** Adresse du fichier enregistré (MediaStore ou fichier). */
    val uri: String,
    val name: String,
    val mimeType: String,
    val savedAt: Long,
    /** Nom du fichier d'origine : sert à ne pas enregistrer deux fois le même statut. */
    val source: String
)

/**
 * Liste des statuts WhatsApp enregistrés par l'utilisateur (onglet « Enregistrés » de l'écran Téléchargements).
 * Seules les adresses et les noms sont gardés ici ; les fichiers eux-mêmes sont dans la galerie du téléphone.
 */
class SavedMediaStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(read())
    val items: StateFlow<List<SavedMedia>> = _items.asStateFlow()

    fun isSaved(source: String): Boolean = _items.value.any { it.source == source }

    fun add(item: SavedMedia) =
        update { current -> (listOf(item) + current.filterNot { it.uri == item.uri }).take(MAX_ITEMS) }

    fun remove(uri: String) = update { current -> current.filterNot { it.uri == uri } }

    private fun update(change: (List<SavedMedia>) -> List<SavedMedia>) {
        val updated = change(_items.value)
        _items.value = updated
        prefs.edit().putString(KEY_ITEMS, write(updated)).apply()
    }

    private fun read(): List<SavedMedia> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val uri = item.optString("uri")
                if (uri.isBlank()) {
                    null
                } else {
                    SavedMedia(
                        uri = uri,
                        name = item.optString("name"),
                        mimeType = item.optString("mime"),
                        savedAt = item.optLong("savedAt", 0L),
                        source = item.optString("source")
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<SavedMedia>): String {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("uri", it.uri)
                    .put("name", it.name)
                    .put("mime", it.mimeType)
                    .put("savedAt", it.savedAt)
                    .put("source", it.source)
            )
        }
        return array.toString()
    }

    private companion object {
        const val PREFS_NAME = "novastream_saved_media"
        const val KEY_ITEMS = "items"
        const val MAX_ITEMS = 500
    }
}
