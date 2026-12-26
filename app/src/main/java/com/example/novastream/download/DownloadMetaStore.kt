package com.example.novastream.download

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ce que NovaStream retient, sur le téléphone seulement, des fichiers téléchargés depuis le navigateur : nom affiché,
 * qualité, miniature et page d'origine (pour l'écran « Mes fichiers »), et le dossier choisi pour chaque type de fichier.
 * Rien n'est envoyé à un serveur. Le fichier lui-même appartient au gestionnaire de téléchargements d'Android.
 */
class DownloadMetaStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(parseDownloadMetaList(prefs.getString(KEY_ITEMS, null)))
    val items: StateFlow<List<DownloadMeta>> = _items.asStateFlow()

    fun get(id: Long): DownloadMeta? = _items.value.firstOrNull { it.id == id }

    fun put(meta: DownloadMeta) = update { withMeta(it, meta) }

    fun remove(id: Long) = update { withoutMeta(it, id) }

    /** Change le nom affiché ; le fichier lui-même garde son nom (Android ne permet pas de renommer un téléchargement). */
    fun rename(id: Long, title: String) = update { withTitle(it, id, title) }

    /** Le dossier choisi la dernière fois pour ce type de fichier s'il est permis sur ce téléphone, sinon Téléchargements. */
    fun folderFor(kind: FileKind): SaveFolder {
        val saved = SaveFolder.fromId(prefs.getString(KEY_FOLDER_PREFIX + kind.name, null))
        return SaveFolder.usable(saved, kind, Build.VERSION.SDK_INT)
    }

    fun setFolder(kind: FileKind, folder: SaveFolder) {
        prefs.edit().putString(KEY_FOLDER_PREFIX + kind.name, folder.id).apply()
    }

    private fun update(change: (List<DownloadMeta>) -> List<DownloadMeta>) {
        val updated = change(_items.value)
        if (updated == _items.value) return
        _items.value = updated
        prefs.edit().putString(KEY_ITEMS, writeDownloadMetaList(updated)).apply()
    }

    private companion object {
        const val PREFS_NAME = "novastream_download_meta"
        const val KEY_ITEMS = "items"
        const val KEY_FOLDER_PREFIX = "folder_"
    }
}
