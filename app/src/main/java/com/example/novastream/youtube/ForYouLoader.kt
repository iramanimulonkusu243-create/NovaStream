package com.example.novastream.youtube

import com.example.novastream.data.InterestStore
import com.example.novastream.data.SearchHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Charge le fil « Pour vous » : les tendances, plus les vidéos populaires des catégories qui intéressent
 * l'utilisateur (une requête chacune, mises en cache par le serveur), plus les résultats déjà enregistrés de ses
 * recherches récentes (aucune requête : ils viennent du cache du téléphone). Le classement ([blendForYou]) change
 * à chaque heure. Sans centre d'intérêt, c'est simplement la liste des tendances.
 */
class ForYouLoader(
    private val repository: YouTubeRepository,
    private val cache: FeedCache,
    private val interests: InterestStore,
    private val history: SearchHistoryStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    /** [trending] : les tendances seules (leurs chaînes nourrissent « Tendances du moment » sur l'écran de recherche). */
    class Result(
        val feed: YouTubeFeedResult,
        val trending: List<YouTubeVideo>,
        val apiSucceeded: Boolean
    )

    suspend fun load(forceRefresh: Boolean): Result = coroutineScope {
        val now = clock()
        val profile = interests.currentProfile()
        val trendingJob = async { repository.load("", null, null, forceRefresh) }
        val categoryJobs = profile.topCategories(MAX_INTEREST_CATEGORIES).map { categoryId ->
            async { repository.load("", categoryId, null, forceRefresh) }
        }
        val trending = trendingJob.await()
        // Une catégorie qui échoue n'empêche pas les autres : on garde ce qui est arrivé.
        val categoryResults = categoryJobs.awaitAll()
        val byCategory = categoryResults.filter { it.error == null }.map { it.videos }
        val quotaError = forYouQuotaError(trending.error, categoryResults.map { it.error })
        val apiSucceeded = forYouApiSucceeded(trending.error, categoryResults.map { it.error })
        val fromSearches = searchResults(now)

        val blended = blendForYou(
            trending = trending.videos,
            byCategory = byCategory,
            fromSearches = fromSearches,
            profile = profile,
            watchedIds = interests.watchedIds(),
            nowMillis = now
        )
        if (blended.isEmpty()) {
            Result(
                YouTubeFeedResult(emptyList(), null, quotaError ?: trending.error ?: FeedError.EMPTY),
                emptyList(),
                apiSucceeded
            )
        } else {
            // La suite du fil (défilement) reprend la liste des tendances, page après page.
            Result(YouTubeFeedResult(blended, trending.nextPageToken, quotaError), trending.videos, apiSucceeded)
        }
    }

    /** Vidéos des deux recherches récentes retenues pour cette heure, lues dans le cache du téléphone. */
    private suspend fun searchResults(now: Long): List<YouTubeVideo> = withContext(Dispatchers.IO) {
        if (!interests.isEnabled()) return@withContext emptyList()
        val recent = history.entries.value.take(RECENT_QUERIES)
        rotatedForHour(recent, now / HOUR_MS, QUERIES_PER_HOUR).flatMap { query ->
            cache.read(query, searchCacheKey(null, SearchScope.ALL))?.videos?.take(VIDEOS_PER_QUERY).orEmpty()
        }
    }

    private companion object {
        /** Catégories préférées demandées au serveur (une requête de 1 unité chacune, partagée entre tous les utilisateurs). */
        const val MAX_INTEREST_CATEGORIES = 3
        const val RECENT_QUERIES = 6
        const val QUERIES_PER_HOUR = 2
        const val VIDEOS_PER_QUERY = 8
    }
}

internal fun forYouQuotaError(trendingError: FeedError?, categoryErrors: List<FeedError?>): FeedError? =
    if (trendingError == FeedError.QUOTA || categoryErrors.any { it == FeedError.QUOTA }) FeedError.QUOTA else null

internal fun forYouApiSucceeded(trendingError: FeedError?, categoryErrors: List<FeedError?>): Boolean =
    trendingError == null || categoryErrors.any { it == null }
