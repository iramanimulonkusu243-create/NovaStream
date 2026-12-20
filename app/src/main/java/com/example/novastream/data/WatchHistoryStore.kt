package com.example.novastream.data

import android.content.Context
import com.example.novastream.util.isValidVideoId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Historique des vidéos YouTube ouvertes dans NovaStream (les plus récentes en premier), gardé sur le téléphone
 * uniquement. On ne retient que l'identifiant et l'heure : titres, chaînes et miniatures sont redemandés à YouTube à
 * l'affichage, car les règles de l'API YouTube limitent la conservation de ces données. L'utilisateur peut retirer une
 * vidéo ou tout effacer (écran Historique du menu).
 */
class WatchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_watch_history", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(readFromDisk())
    val entries: StateFlow<List<WatchEntry>> = _entries.asStateFlow()

    fun add(videoId: String) = update { addToWatchHistory(it, videoId, System.currentTimeMillis()) }

    fun remove(videoId: String) = update { removeFromWatchHistory(it, videoId) }

    fun clear() = update { emptyList() }

    private fun update(change: (List<WatchEntry>) -> List<WatchEntry>) {
        synchronized(this) {
            val updated = change(_entries.value)
            if (updated != _entries.value) {
                _entries.value = updated
                val array = JSONArray()
                updated.forEach { entry -> array.put(JSONObject().put("id", entry.videoId).put("at", entry.watchedAt)) }
                prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
            }
        }
    }

    private fun readFromDisk(): List<WatchEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (isValidVideoId(id)) add(WatchEntry(id, item.optLong("at")))
                }
            }.distinctBy { it.videoId }.take(MAX_WATCH_HISTORY)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
    }
}
