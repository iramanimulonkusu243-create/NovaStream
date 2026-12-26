package com.example.novastream.ui.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.data.WatchEntry
import com.example.novastream.data.WatchHistoryStore
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Données de l'écran Historique (vidéos). Sur le téléphone ne restent que les numéros des vidéos ouvertes
 * ([WatchHistoryStore]) : titres, chaînes et miniatures sont redemandés à YouTube quand l'écran s'ouvre, et gardés en
 * mémoire seulement (les règles de l'API YouTube limitent la conservation de ces données).
 */
class HistoryViewModel(
    private val store: WatchHistoryStore,
    private val repository: YouTubeRepository
) : ViewModel() {

    val entries: StateFlow<List<WatchEntry>> = store.entries

    private val _details = MutableStateFlow<Map<String, YouTubeVideo>>(emptyMap())
    val details: StateFlow<Map<String, YouTubeVideo>> = _details.asStateFlow()

    /** Vrai quand YouTube n'a répondu pour aucune des vidéos demandées (hors connexion, par exemple). */
    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    private val requestedIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            entries.collect { list -> loadMissingDetails(list.map { it.videoId }) }
        }
    }

    fun remove(videoId: String) = store.remove(videoId)

    fun clear() = store.clear()

    /** Bouton « Réessayer » : redemande les détails de toutes les vidéos qui n'en ont pas. */
    fun retry() {
        requestedIds.clear()
        viewModelScope.launch { loadMissingDetails(entries.value.map { it.videoId }) }
    }

    private suspend fun loadMissingDetails(ids: List<String>) {
        val missing = ids.filter { it !in requestedIds && it !in _details.value }
        if (missing.isEmpty()) return
        requestedIds.addAll(missing)
        val loaded = repository.details(missing)
        if (loaded.isNotEmpty()) _details.update { it + loaded }
        _failed.value = loaded.isEmpty()
    }
}
