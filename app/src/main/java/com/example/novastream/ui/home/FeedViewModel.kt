package com.example.novastream.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.R
import com.example.novastream.data.InterestStore
import com.example.novastream.data.SearchHistoryStore
import com.example.novastream.youtube.FeedCache
import com.example.novastream.youtube.FeedError
import com.example.novastream.youtube.FeedItem
import com.example.novastream.youtube.ForYouLoader
import com.example.novastream.youtube.SearchScope
import com.example.novastream.youtube.YouTubeFeedResult
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.isStale
import com.example.novastream.youtube.searchCacheKey
import com.example.novastream.youtube.trendingTerms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Catégories proposées sur l'accueil. [youtubeCategoryId] est l'identifiant de catégorie de l'API YouTube
 * (null pour « Pour vous » et « Tendances », qui ne sont pas des catégories YouTube).
 */
enum class FeedCategory(val id: String, val youtubeCategoryId: String?, @StringRes val label: Int) {
    FOR_YOU("for_you", null, R.string.category_for_you),
    TRENDING("all", null, R.string.category_trending),
    MUSIC("music", "10", R.string.category_music),
    NEWS("news", "25", R.string.category_news),
    ENTERTAINMENT("entertainment", "24", R.string.category_entertainment),
    SPORT("sport", "17", R.string.category_sport),
    TECH("tech", "28", R.string.category_tech),
    FILMS("films", "1", R.string.category_films),
    EDUCATION("education", "27", R.string.category_education);

    /** Vrai pour une vraie catégorie YouTube (musique, sport…) : elle peut filtrer une recherche et révèle un centre d'intérêt. */
    val isTopic: Boolean get() = youtubeCategoryId != null

    companion object {
        /** Les catégories qui filtrent une recherche (les deux premières entrées n'en sont pas). */
        val topics: List<FeedCategory> = entries.filter { it.isTopic }
    }
}

data class FeedUiState(
    /** Recherche en cours (vide = fil de l'accueil). */
    val query: String = "",
    /** Vrai uniquement pour une recherche lancée depuis la barre de recherche de l'accueil. */
    val homeSearchQuotaFallbackEnabled: Boolean = false,
    val category: FeedCategory = FeedCategory.FOR_YOU,
    /** Pendant une recherche : tout (vidéos et listes de lecture) ou listes de lecture seules. */
    val scope: SearchScope = SearchScope.ALL,
    /** Pendant une recherche : catégorie choisie pour ne garder que les vidéos de ce type. */
    val searchCategory: FeedCategory? = null,
    val items: List<FeedItem> = emptyList(),
    val nextPageToken: String? = null,
    /** Instant où la liste affichée a été obtenue (0 = inconnu) : au bout d'une heure elle est renouvelée. */
    val loadedAt: Long = 0L,
    /** Premier chargement sans rien à afficher. */
    val loading: Boolean = false,
    /** Geste « tirer pour actualiser ». */
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: FeedError? = null,
    val moreError: FeedError? = null,
    /** URL YouTube à ouvrir une seule fois dans le navigateur intégré après un quota confirmé. */
    val quotaFallbackUrl: String? = null,
    /** Chaînes du moment, pour « Tendances du moment » sur l'écran de recherche. */
    val trending: List<String> = emptyList()
) {
    val searching: Boolean get() = query.isNotBlank()

    /** Portée réellement demandée : une catégorie ne s'applique qu'aux vidéos. */
    val effectiveScope: SearchScope get() = if (searchCategory != null) SearchScope.VIDEOS else scope

    /**
     * Le fil de l'accueil charge la suite en défilant (peu coûteux en quota). Les recherches demandent un clic :
     * chaque page de recherche YouTube coûte 100 unités de quota, partagées entre tous les utilisateurs.
     */
    val autoLoadMore: Boolean get() = !searching
}

@StringRes
fun FeedError.messageRes(): Int = when (this) {
    FeedError.OFFLINE -> R.string.feed_error_offline
    FeedError.SERVICE -> R.string.feed_error_service
    FeedError.RATE_LIMITED -> R.string.feed_error_rate_limited
    FeedError.QUOTA -> R.string.feed_error_quota
    FeedError.EMPTY -> R.string.feed_error_empty
    FeedError.UNAVAILABLE -> R.string.feed_error_unavailable
}

private enum class LoadMode {
    /** Ouverture, changement de catégorie ou de recherche : la liste est vidée (la copie enregistrée s'affiche d'abord). */
    NORMAL,

    /** Geste « tirer pour actualiser » : la liste reste affichée, le réseau est interrogé sans cache. */
    MANUAL,

    /** Renouvellement horaire : la liste reste affichée, aucun indicateur, et un échec passe inaperçu. */
    AUTOMATIC
}

private class Fetched(
    val result: YouTubeFeedResult,
    val trendingVideos: List<YouTubeVideo>?,
    val apiSucceeded: Boolean = result.error == null
)

/**
 * État de l'accueil. Il vit dans un ViewModel : il survit aux rotations et aux changements d'onglet,
 * donc le fil n'est plus rechargé (et le quota YouTube consommé) à chaque retour sur l'accueil.
 *
 * Les listes se renouvellent toutes les heures ([refreshIfStale]) ; une liste de moins d'une heure, même enregistrée
 * lors d'un lancement précédent, est affichée sans appeler le réseau.
 */
class FeedViewModel(
    private val repository: YouTubeRepository,
    private val cache: FeedCache,
    private val forYou: ForYouLoader,
    private val interests: InterestStore,
    private val history: SearchHistoryStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {
    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    /** Change à chaque nouveau chargement complet : une page « suivante » en retard est alors ignorée. */
    private var generation = 0

    private var lastAutoAttempt = 0L

    private val quotaFallback = HomeQuotaFallback()

    /** Recherche dont les résultats n'ont pas encore servi à apprendre les centres d'intérêt (une seule fois par recherche). */
    private var searchToRecord: String? = null

    init {
        load(LoadMode.NORMAL)
        loadTrendingTermsFromCache()
    }

    fun selectCategory(category: FeedCategory) {
        val current = _state.value
        if (category == current.category && !current.searching) return
        category.youtubeCategoryId?.let { interests.recordCategory(it) }
        _state.update { it.copy(category = category) }
        load(LoadMode.NORMAL)
    }

    /** Pendant une recherche : « Tout » ou « Listes de lecture ». */
    fun selectScope(scope: SearchScope) {
        val current = _state.value
        if (!current.searching || (scope == current.scope && current.searchCategory == null)) return
        _state.update { it.copy(scope = scope, searchCategory = null) }
        load(LoadMode.NORMAL)
    }

    /** Pendant une recherche : ne garder que les vidéos d'une catégorie (musique, sport…). */
    fun selectSearchCategory(category: FeedCategory) {
        val current = _state.value
        val id = category.youtubeCategoryId ?: return
        if (!current.searching || category == current.searchCategory) return
        interests.recordCategory(id)
        _state.update { it.copy(searchCategory = category) }
        load(LoadMode.NORMAL)
    }

    /** Lance une recherche. Le quota fallback est réservé à la recherche ouverte depuis l'accueil. */
    fun submitQuery(query: String, allowHomeQuotaFallback: Boolean = false) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        history.add(trimmed)
        val current = _state.value
        val sameSearch = trimmed == current.query &&
            current.scope == SearchScope.ALL &&
            current.searchCategory == null
        if (sameSearch && current.homeSearchQuotaFallbackEnabled == allowHomeQuotaFallback) return
        searchToRecord = trimmed
        _state.update {
            it.copy(
                query = trimmed,
                scope = SearchScope.ALL,
                searchCategory = null,
                homeSearchQuotaFallbackEnabled = allowHomeQuotaFallback
            )
        }
        load(LoadMode.NORMAL)
    }

    /** Quitte les résultats de recherche et retrouve le fil de l'accueil. */
    fun clearQuery() {
        if (_state.value.query.isEmpty()) return
        searchToRecord = null
        _state.update {
            it.copy(
                query = "",
                scope = SearchScope.ALL,
                searchCategory = null,
                homeSearchQuotaFallbackEnabled = false
            )
        }
        load(LoadMode.NORMAL)
    }

    fun refresh() = load(LoadMode.MANUAL)

    fun retry() = load(LoadMode.NORMAL)

    /** Consomme l'événement de basculement : revenir de la WebView ne relance pas automatiquement la navigation. */
    fun consumeQuotaFallback(): String? {
        val url = _state.value.quotaFallbackUrl ?: return null
        _state.update { if (it.quotaFallbackUrl == url) it.copy(quotaFallbackUrl = null) else it }
        return url
    }

    /**
     * Renouvelle le fil s'il a plus d'une heure. Appelée quand l'app revient au premier plan et, toutes les minutes,
     * tant que l'accueil est affiché. Sans effet pendant une recherche ou un chargement ; après un échec, au plus
     * une tentative toutes les 5 minutes (la liste vide, elle, est retentée après 15 secondes).
     */
    fun refreshIfStale() {
        val current = _state.value
        if (current.searching || current.loading || current.refreshing) return
        val now = clock()
        if (current.items.isEmpty()) {
            if (now - lastAutoAttempt < EMPTY_RETRY_MS) return
            lastAutoAttempt = now
            load(LoadMode.NORMAL)
            return
        }
        if (!isStale(current.loadedAt, now)) return
        if (now - lastAutoAttempt < AUTO_RETRY_MS) return
        lastAutoAttempt = now
        load(LoadMode.AUTOMATIC)
    }

    private fun cacheKey(request: FeedUiState): String =
        if (request.searching) searchCacheKey(request.searchCategory?.youtubeCategoryId, request.effectiveScope)
        else request.category.id

    private suspend fun fetch(request: FeedUiState, forceRefresh: Boolean): Fetched = when {
        request.searching -> Fetched(
            repository.load(
                query = request.query,
                youtubeCategoryId = request.searchCategory?.youtubeCategoryId,
                pageToken = null,
                forceRefresh = forceRefresh,
                scope = request.effectiveScope
            ),
            null
        )
        request.category == FeedCategory.FOR_YOU -> {
            val loaded = forYou.load(forceRefresh)
            Fetched(loaded.feed, loaded.trending, loaded.apiSucceeded)
        }
        else -> {
            val result = repository.load("", request.category.youtubeCategoryId, null, forceRefresh)
            Fetched(result, if (request.category == FeedCategory.TRENDING) result.videos else null)
        }
    }

    private fun load(mode: LoadMode) {
        loadJob?.cancel()
        generation++
        val request = _state.value
        val keepList = mode != LoadMode.NORMAL
        _state.update {
            it.copy(
                items = if (keepList) it.items else emptyList(),
                nextPageToken = if (keepList) it.nextPageToken else null,
                loadedAt = if (keepList) it.loadedAt else 0L,
                loading = mode == LoadMode.NORMAL,
                refreshing = mode == LoadMode.MANUAL,
                loadingMore = false,
                error = null,
                moreError = null
            )
        }
        loadJob = viewModelScope.launch {
            val key = cacheKey(request)
            if (mode == LoadMode.NORMAL) {
                // Affiche tout de suite la dernière liste enregistrée (utile hors connexion)…
                val cached = withContext(Dispatchers.IO) { cache.readEntry(request.query, key) }
                if (cached != null) {
                    _state.update {
                        it.copy(
                            items = cached.result.items,
                            nextPageToken = cached.result.nextPageToken,
                            loadedAt = cached.savedAt,
                            loading = false
                        )
                    }
                    afterListShown(request, cached.result.videos)
                    // …et s'arrête là si elle a moins d'une heure : pas de réseau, pas de quota.
                    if (!isStale(cached.savedAt, clock())) return@launch
                }
            }
            val fetched = fetch(request, forceRefresh = mode == LoadMode.MANUAL)
            val result = fetched.result
            val decision = if (result.error != FeedError.QUOTA && fetched.apiSucceeded) {
                quotaFallback.onResult(null, quotaSurface(request), request.query)
            } else {
                quotaFallback.onResult(result.error, quotaSurface(request), request.query)
            }
            when (decision) {
                is HomeQuotaDecision.SwitchToWeb -> {
                    _state.update {
                        it.copy(
                            quotaFallbackUrl = decision.url,
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            error = null,
                            moreError = null
                        )
                    }
                    return@launch
                }
                HomeQuotaDecision.SuppressedUntilSuccess -> {
                    _state.update {
                        it.copy(loading = false, refreshing = false, loadingMore = false, error = null, moreError = null)
                    }
                    return@launch
                }
                HomeQuotaDecision.KeepNative -> Unit
            }
            if (result.error == null && result.items.isNotEmpty()) {
                val savedAt = clock()
                withContext(Dispatchers.IO) {
                    cache.write(request.query, key, result)
                    // Le fil « Pour vous » vient de charger les tendances : on les garde aussi pour l'onglet « Tendances ».
                    val trendingVideos = fetched.trendingVideos
                    if (request.category == FeedCategory.FOR_YOU && !request.searching && !trendingVideos.isNullOrEmpty()) {
                        cache.write("", FeedCategory.TRENDING.id, YouTubeFeedResult(trendingVideos, result.nextPageToken))
                    }
                }
                _state.update {
                    it.copy(
                        items = result.items,
                        nextPageToken = result.nextPageToken,
                        loadedAt = savedAt,
                        loading = false,
                        refreshing = false,
                        error = null,
                        trending = fetched.trendingVideos?.let(::trendingTerms)?.takeIf { terms -> terms.isNotEmpty() } ?: it.trending
                    )
                }
                afterListShown(request, result.videos)
            } else if (mode == LoadMode.AUTOMATIC) {
                // Renouvellement horaire raté (hors connexion, quota…) : on garde la liste affichée, sans message.
                _state.update { it.copy(loading = false, refreshing = false) }
            } else {
                // On garde ce qui est déjà affiché (liste en cache) et on signale le problème.
                _state.update {
                    it.copy(loading = false, refreshing = false, error = result.error ?: FeedError.EMPTY)
                }
            }
        }
    }

    /** Une recherche qui vient d'afficher ses résultats : on retient les types de vidéos qui en sortent (une seule fois). */
    private fun afterListShown(request: FeedUiState, videos: List<YouTubeVideo>) {
        if (request.searching && searchToRecord == request.query) {
            searchToRecord = null
            interests.recordSearch(videos)
        }
    }

    private fun loadTrendingTermsFromCache() {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { cache.read("", FeedCategory.TRENDING.id) } ?: return@launch
            val terms = trendingTerms(cached.videos)
            _state.update { if (it.trending.isEmpty()) it.copy(trending = terms) else it }
        }
    }

    fun loadMore() {
        val current = _state.value
        val token = current.nextPageToken ?: return
        if (current.loading || current.refreshing || current.loadingMore) return
        val startedIn = generation
        _state.update { it.copy(loadingMore = true, moreError = null) }
        viewModelScope.launch {
            val result = when {
                current.searching -> repository.load(
                    query = current.query,
                    youtubeCategoryId = current.searchCategory?.youtubeCategoryId,
                    pageToken = token,
                    scope = current.effectiveScope
                )
                // « Pour vous » continue avec la suite des tendances.
                current.category == FeedCategory.FOR_YOU || current.category == FeedCategory.TRENDING ->
                    repository.load("", null, token)
                else -> repository.load("", current.category.youtubeCategoryId, token)
            }
            if (startedIn != generation) return@launch
            when (val decision = quotaFallback.onResult(result.error, quotaSurface(current), current.query)) {
                is HomeQuotaDecision.SwitchToWeb -> {
                    _state.update {
                        it.copy(
                            quotaFallbackUrl = decision.url,
                            loadingMore = false,
                            error = null,
                            moreError = null
                        )
                    }
                    return@launch
                }
                HomeQuotaDecision.SuppressedUntilSuccess -> {
                    _state.update { it.copy(loadingMore = false, moreError = null) }
                    return@launch
                }
                HomeQuotaDecision.KeepNative -> Unit
            }
            _state.update { latest ->
                when {
                    result.error != null -> latest.copy(loadingMore = false, moreError = result.error)
                    else -> latest.copy(
                        loadingMore = false,
                        items = (latest.items + result.items).distinctBy { it.id },
                        nextPageToken = result.nextPageToken
                    )
                }
            }
        }
    }

    private fun quotaSurface(request: FeedUiState): HomeQuotaSurface = homeQuotaSurface(
        searching = request.searching,
        isForYouCategory = request.category == FeedCategory.FOR_YOU,
        homeSearchFallbackEnabled = request.homeSearchQuotaFallbackEnabled
    )

    private companion object {
        /** Après un renouvellement horaire raté, on attend 5 minutes avant de réessayer tout seul. */
        const val AUTO_RETRY_MS = 5L * 60 * 1000

        /** Liste vide (échec au lancement) : nouvelle tentative au retour dans l'app, au plus toutes les 15 secondes. */
        const val EMPTY_RETRY_MS = 15L * 1000
    }
}
