package com.example.novastream.youtube

import com.example.novastream.util.isValidVideoId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Accès aux vidéos YouTube par le backend NovaStream (Cloudflare Worker) : la clé d'API YouTube reste sur le serveur.
 * Les réponses portent « Cache-Control: max-age=300 » ; le cache HTTP installé par NovaApp évite de redemander
 * la même page pendant 5 minutes (économie de données et de quota).
 */
class YouTubeRepository(
    private val baseUrl: String,
    private val regionCode: String = DEFAULT_REGION
) {
    /**
     * @param youtubeCategoryId identifiant de catégorie YouTube, null pour « Tous »
     * @param forceRefresh true pour un geste « tirer pour actualiser » : ignore le cache HTTP de l'appareil
     */
    suspend fun load(
        query: String,
        youtubeCategoryId: String?,
        pageToken: String? = null,
        forceRefresh: Boolean = false
    ): YouTubeFeedResult = withContext(Dispatchers.IO) {
        val endpoint = if (query.isBlank()) "/api/youtube/feed" else "/api/youtube/search"
        val params = mutableListOf<String>()
        if (query.isNotBlank()) params += "q=" + URLEncoder.encode(query.trim(), "UTF-8")
        if (youtubeCategoryId != null) params += "categoryId=$youtubeCategoryId"
        if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
        params += "regionCode=$regionCode"
        request("$baseUrl$endpoint?${params.joinToString("&")}", useCache = !forceRefresh)
    }

    /** Titre, chaîne, miniature… de vidéos déjà connues par leur identifiant (écran « Mes dossiers »). */
    suspend fun details(ids: List<String>): Map<String, YouTubeVideo> = withContext(Dispatchers.IO) {
        val valid = ids.filter { isValidVideoId(it) }.distinct()
        val found = LinkedHashMap<String, YouTubeVideo>()
        for (chunk in valid.chunked(MAX_IDS_PER_REQUEST)) {
            val result = request("$baseUrl/api/youtube/videos?ids=${chunk.joinToString(",")}", useCache = true)
            result.videos.forEach { found[it.id] = it }
        }
        found
    }

    private fun request(url: String, useCache: Boolean): YouTubeFeedResult {
        return try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                useCaches = useCache
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code in 200..299) {
                    parseFeedBody(body)
                } else {
                    YouTubeFeedResult(emptyList(), null, classifyError(code, body))
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            YouTubeFeedResult(emptyList(), null, FeedError.OFFLINE)
        } catch (e: JSONException) {
            YouTubeFeedResult(emptyList(), null, FeedError.SERVICE)
        }
    }

    companion object {
        /** Région des tendances (RDC). Les listes « populaires » dépendent du pays. */
        const val DEFAULT_REGION = "CD"
        private const val MAX_IDS_PER_REQUEST = 50
    }
}
