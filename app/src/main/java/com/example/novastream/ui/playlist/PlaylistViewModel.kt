package com.example.novastream.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.youtube.FeedError
import com.example.novastream.youtube.YouTubePlaylist
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaylistUiState(
    val playlist: YouTubePlaylist? = null,
    val videos: List<YouTubeVideo> = emptyList(),
    val nextPageToken: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: FeedError? = null
)

/**
 * Vidéos de la liste de lecture ouverte depuis les résultats de recherche. L'état survit à la lecture d'une vidéo :
 * au retour, la liste est toujours là (elle n'est rechargée que si on en ouvre une autre).
 */
class PlaylistViewModel(private val repository: YouTubeRepository) : ViewModel() {
    private val _state = MutableStateFlow(PlaylistUiState())
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun open(playlist: YouTubePlaylist) {
        val current = _state.value
        if (current.playlist?.id == playlist.id && current.videos.isNotEmpty()) return
        job?.cancel()
        _state.value = PlaylistUiState(playlist = playlist, loading = true)
        job = viewModelScope.launch { loadFirstPage(playlist) }
    }

    fun retry() {
        val playlist = _state.value.playlist ?: return
        job?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch { loadFirstPage(playlist) }
    }

    private suspend fun loadFirstPage(playlist: YouTubePlaylist) {
        val result = repository.playlist(playlist.id)
        if (result.error != null || result.videos.isEmpty()) {
            _state.update { it.copy(loading = false, error = result.error ?: FeedError.EMPTY) }
        } else {
            _state.update {
                it.copy(
                    // La première page apporte le titre, la chaîne et le nombre de vidéos exacts de la liste.
                    playlist = result.playlist ?: it.playlist,
                    videos = result.videos,
                    nextPageToken = result.nextPageToken,
                    loading = false,
                    error = null
                )
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val playlist = current.playlist ?: return
        val token = current.nextPageToken ?: return
        if (current.loading || current.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            val result = repository.playlist(playlist.id, token)
            _state.update { latest ->
                // La liste a pu changer pendant le chargement : cette page ne lui appartient plus.
                if (latest.playlist?.id != playlist.id) {
                    latest
                } else if (result.error != null) {
                    latest.copy(loadingMore = false)
                } else {
                    latest.copy(
                        loadingMore = false,
                        videos = (latest.videos + result.videos).distinctBy { it.id },
                        nextPageToken = result.nextPageToken
                    )
                }
            }
        }
    }
}
