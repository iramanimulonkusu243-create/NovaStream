package com.example.novastream.ui.library

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.data.LocalVideoDao
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.data.SavedVideoDao
import com.example.novastream.data.SavedVideoEntity
import com.example.novastream.util.isValidVideoId
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Données de « Mes dossiers » : vidéos YouTube enregistrées (identifiants en base, détails en mémoire)
 * et vidéos du téléphone. Partagé avec l'accueil pour le bouton « enregistrer » des cartes.
 */
class LibraryViewModel(
    private val savedDao: SavedVideoDao,
    private val localDao: LocalVideoDao,
    private val repository: YouTubeRepository,
    private val contentResolver: ContentResolver
) : ViewModel() {

    val saved: StateFlow<List<SavedVideoEntity>> =
        savedDao.observeSavedVideos().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val savedIds: StateFlow<Set<String>> =
        saved.map { list -> list.map { it.videoId }.toSet() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val local: StateFlow<List<LocalVideoEntity>> =
        localDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Titres, chaînes et miniatures des vidéos enregistrées. Gardés en mémoire seulement (jamais en base) :
    // les règles de l'API YouTube limitent la conservation de ces données.
    private val _details = MutableStateFlow<Map<String, YouTubeVideo>>(emptyMap())
    val details: StateFlow<Map<String, YouTubeVideo>> = _details.asStateFlow()

    private val requestedIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            saved.collect { list -> loadMissingDetails(list.map { it.videoId }) }
        }
    }

    /** Appelé à l'ouverture de « Mes dossiers » : retente les identifiants dont les détails manquent. */
    fun refreshDetails() {
        requestedIds.clear()
        viewModelScope.launch { loadMissingDetails(saved.value.map { it.videoId }) }
    }

    private suspend fun loadMissingDetails(ids: List<String>) {
        val missing = ids.filter { it !in requestedIds && it !in _details.value }
        if (missing.isEmpty()) return
        requestedIds.addAll(missing)
        val loaded = repository.details(missing)
        if (loaded.isNotEmpty()) _details.update { it + loaded }
    }

    /** Enregistre la vidéo, ou la retire si elle l'était déjà (bouton signet des cartes). */
    fun toggleSaved(video: YouTubeVideo) {
        if (!isValidVideoId(video.id)) return
        viewModelScope.launch {
            if (savedDao.isSaved(video.id)) {
                savedDao.deleteById(video.id)
            } else {
                _details.update { it + (video.id to video) }
                savedDao.save(SavedVideoEntity(video.id, System.currentTimeMillis()))
            }
        }
    }

    fun removeSaved(videoId: String) {
        viewModelScope.launch { savedDao.deleteById(videoId) }
    }

    fun importLocal(uri: Uri, title: String) {
        viewModelScope.launch { localDao.save(LocalVideoEntity(uri = uri.toString(), title = title)) }
    }

    fun toggleFavorite(uri: String) {
        viewModelScope.launch { localDao.toggleFavorite(uri) }
    }

    /** Retire la vidéo de la bibliothèque et libère l'autorisation d'accès au fichier (limitée par Android). */
    fun deleteLocal(uri: String) {
        viewModelScope.launch {
            localDao.delete(uri)
            runCatching {
                contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
