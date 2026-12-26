package com.example.novastream.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Recherches récentes de l'utilisateur (les plus récentes en premier), gardées sur le téléphone uniquement : elles
 * alimentent l'écran de recherche et le fil « Pour vous ». L'utilisateur peut en supprimer une ou tout effacer.
 */
class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_search_history", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(readFromDisk())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    fun add(query: String) = update { addToHistory(it, query) }

    fun remove(query: String) = update { removeFromHistory(it, query) }

    fun clear() = update { emptyList() }

    private fun update(change: (List<String>) -> List<String>) {
        synchronized(this) {
            val updated = change(_entries.value)
            if (updated != _entries.value) {
                _entries.value = updated
                prefs.edit().putString(KEY_ENTRIES, JSONArray(updated).toString()).apply()
            }
        }
    }

    private fun readFromDisk(): List<String> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val query = normalizeQuery(array.optString(index))
                    if (query.isNotEmpty()) add(query)
                }
            }.distinctBy { it.lowercase() }.take(MAX_SEARCH_HISTORY)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
    }
}
