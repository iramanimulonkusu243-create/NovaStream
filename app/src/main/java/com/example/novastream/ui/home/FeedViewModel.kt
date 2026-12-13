package com.example.novastream.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.R
import com.example.novastream.youtube.FeedCache
import com.example.novastream.youtube.FeedError
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Catégories proposées sur l'accueil. [youtubeCategoryId] est l'identifiant de catégorie de l'API YouTube. */
enum class FeedCategory(val id: String, val youtubeCategoryId: String?, @StringRes val label: Int) {
    ALL("all", null, R.string.category_all),
    MUSIC("music", "10", R.string.category_music),
    NEWS("news", "25", R.string.category_news),
    ENTERTAINMENT("entertainment", "24", R.string.category_entertainment),
    SPORT("sport", "17", R.string.category_sport),
    TECH("tech", "28", R.string.category_tech),
    FILMS("films", "1", R.string.category_films),
    EDUCATION("education", "27", R.string.category_education)
}

data class FeedUiState(
    /** Recherche en cours (vide = flux populaire). */
    val query: String = "",
    val category: FeedCategory = FeedCategory.ALL,
    val videos: List<YouTubeVideo> = emptyList(),
    val nextPageToken: String? = null,
    /** Premier chargement sans rien à afficher. */
    val loading: Boolean = false,
    /** Geste « tirer pour actualiser ». */
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: FeedError? = null,
    val moreError: FeedError? = null
) {
    /**
     * Le flux populaire charge la suite en défilant (peu coûteux en quota). Les recherches demandent un clic :
     * la recherche YouTube est limitée à 100 requêtes par jour pour tous les utilisateurs.
     */
    val autoLoadMore: Boolean get() = query.isBlank()
}

@StringRes
fun FeedError.messageRes(): Int = when (this) {
    FeedError.OFFLINE -> R.string.feed_error_offline
    FeedError.SERVICE -> R.string.feed_error_service
    FeedError.RATE_LIMITED -> R.string.feed_error_rate_limited
    FeedError.QUOTA -> R.string.feed_error_quota
    FeedError.EMPTY -> R.string.feed_error_empty
}

/**
 * État de l'accueil. Il vit dans un ViewModel : il survit aux rotations et aux changements d'onglet,
 * donc le flux n'est plus rechargé (et le quota YouTube consommé) à chaque retour sur l'accueil.
 */
class FeedViewModel(
    private val repository: YouTubeRepository,
    private val cache: FeedCache
) : ViewModel() {
    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    /** Change à chaque nouveau chargement complet : une page « suivante » en retard est alors ignorée. */
    private var generation = 0

    init {
        load(userRefresh = false)
    }

    fun selectCategory(category: FeedCategory) {
        if (category == _state.value.category) return
        _state.update { it.copy(category = category) }
        load(userRefresh = false)
    }

    fun submitQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || trimmed == _state.value.query) return
        _state.update { it.copy(query = trimmed) }
        load(userRefresh = false)
    }

    fun clearQuery() {
        if (_state.value.query.isEmpty()) return
        _state.update { it.copy(query = "") }
        load(userRefresh = false)
    }

    fun refresh() = load(userRefresh = true)

    fun retry() = load(userRefresh = false)

    private fun load(userRefresh: Boolean) {
        loadJob?.cancel()
        generation++
        val request = _state.value
        _state.update {
            it.copy(
                videos = if (userRefresh) it.videos else emptyList(),
                nextPageToken = if (userRefresh) it.nextPageToken else null,
                loading = !userRefresh,
                refreshing = userRefresh,
                loadingMore = false,
                error = null,
                moreError = null
            )
        }
        loadJob = viewModelScope.launch {
            if (!userRefresh) {
                // Affiche tout de suite la dernière liste enregistrée (utile hors connexion), puis actualise.
                val cached = withContext(Dispatchers.IO) { cache.read(request.query, request.category.id) }
                if (cached != null) {
                    _state.update {
                        it.copy(videos = cached.videos, nextPageToken = cached.nextPageToken, loading = false)
                    }
                }
            }
            val result = repository.load(
                query = request.query,
                youtubeCategoryId = request.category.youtubeCategoryId,
                pageToken = null,
                forceRefresh = userRefresh
            )
            if (result.error == null && result.videos.isNotEmpty()) {
                withContext(Dispatchers.IO) { cache.write(request.query, request.category.id, result) }
                _state.update {
                    it.copy(
                        videos = result.videos,
                        nextPageToken = result.nextPageToken,
                        loading = false,
                        refreshing = false,
                        error = null
                    )
                }
            } else {
                // On garde ce qui est déjà affiché (liste en cache) et on signale le problème.
                _state.update {
                    it.copy(loading = false, refreshing = false, error = result.error ?: FeedError.EMPTY)
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        val token = current.nextPageToken ?: return
        if (current.loading || current.refreshing || current.loadingMore) return
        val startedIn = generation
        _state.update { it.copy(loadingMore = true, moreError = null) }
        viewModelScope.launch {
            val result = repository.load(
                query = current.query,
                youtubeCategoryId = current.category.youtubeCategoryId,
                pageToken = token
            )
            if (startedIn != generation) return@launch
            _state.update { latest ->
                when {
                    result.error != null -> latest.copy(loadingMore = false, moreError = result.error)
                    else -> latest.copy(
                        loadingMore = false,
                        videos = (latest.videos + result.videos).distinctBy { it.id },
                        nextPageToken = result.nextPageToken
                    )
                }
            }
        }
    }
}
