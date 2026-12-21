package com.example.novastream.youtube

import com.example.novastream.util.isValidPlaylistId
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
     * @param scope pour une recherche : vidéos seules, vidéos et listes de lecture mélangées, ou listes seules
     */
    suspend fun load(
        query: String,
        youtubeCategoryId: String?,
        pageToken: String? = null,
        forceRefresh: Boolean = false,
        scope: SearchScope = SearchScope.VIDEOS
    ): YouTubeFeedResult = withContext(Dispatchers.IO) {
        val searching = query.isNotBlank()
        val endpoint = if (searching) "/api/youtube/search" else "/api/youtube/feed"
        val params = mutableListOf<String>()
        if (searching) params += "q=" + URLEncoder.encode(query.trim(), "UTF-8")
        // YouTube n'accepte une catégorie que pour des vidéos seules.
        if (youtubeCategoryId != null && (!searching || scope == SearchScope.VIDEOS)) params += "categoryId=$youtubeCategoryId"
        if (searching && scope != SearchScope.VIDEOS) params += "scope=${scope.param}"
        if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
        params += "regionCode=$regionCode"
        request("$baseUrl$endpoint?${params.joinToString("&")}", useCache = !forceRefresh)
    }

    /** Une page des vidéos d'une liste de lecture ; la première page porte aussi les informations de la liste. */
    suspend fun playlist(playlistId: String, pageToken: String? = null): YouTubeFeedResult =
        withContext(Dispatchers.IO) {
            if (!isValidPlaylistId(playlistId)) return@withContext YouTubeFeedResult(emptyList(), null, FeedError.SERVICE)
            val params = mutableListOf("id=$playlistId")
            if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
            request("$baseUrl/api/youtube/playlist?${params.joinToString("&")}", useCache = true)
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

    /**
     * Une page de commentaires d'une vidéo : 20 fils avec leurs premières réponses. [CommentOrder.TOP] : les plus
     * populaires d'abord ; [CommentOrder.NEWEST] : les plus récents. Des commentaires désactivés par la chaîne
     * donnent une page vide marquée « disabled » (ce n'est pas une panne). Rien n'est écrit sur le téléphone.
     */
    suspend fun comments(
        videoId: String,
        order: CommentOrder = CommentOrder.TOP,
        pageToken: String? = null
    ): CommentsPage = withContext(Dispatchers.IO) {
        if (!isValidVideoId(videoId)) return@withContext CommentsPage(emptyList(), null, error = FeedError.SERVICE)
        val params = mutableListOf("videoId=$videoId", "order=${order.param}")
        if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
        commentsRequest("$baseUrl/api/youtube/comments?${params.joinToString("&")}")
    }

    /** Une page (50) des réponses à un commentaire, les plus anciennes d'abord. */
    suspend fun replies(parentId: String, pageToken: String? = null): CommentsPage = withContext(Dispatchers.IO) {
        if (!COMMENT_ID.matches(parentId)) return@withContext CommentsPage(emptyList(), null, error = FeedError.SERVICE)
        val params = mutableListOf("parentId=" + URLEncoder.encode(parentId, "UTF-8"))
        if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
        commentsRequest("$baseUrl/api/youtube/replies?${params.joinToString("&")}")
    }

    /** Réponse brute du serveur : code HTTP et corps. */
    private class Reply(val code: Int, val body: String)

    /** GET ; null quand le téléphone n'a pas pu joindre le serveur (hors ligne, délai dépassé…). */
    private fun get(url: String, useCache: Boolean): Reply? = try {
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
            Reply(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        null
    }

    private fun request(url: String, useCache: Boolean): YouTubeFeedResult {
        val reply = get(url, useCache) ?: return YouTubeFeedResult(emptyList(), null, FeedError.OFFLINE)
        return try {
            if (reply.code in 200..299) {
                parseFeedBody(reply.body)
            } else {
                YouTubeFeedResult(emptyList(), null, classifyError(reply.code, reply.body))
            }
        } catch (e: JSONException) {
            YouTubeFeedResult(emptyList(), null, FeedError.SERVICE)
        }
    }

    private fun commentsRequest(url: String): CommentsPage {
        val reply = get(url, useCache = true) ?: return CommentsPage(emptyList(), null, error = FeedError.OFFLINE)
        return try {
            if (reply.code in 200..299) {
                parseCommentsBody(reply.body)
            } else {
                CommentsPage(emptyList(), null, error = classifyError(reply.code, reply.body))
            }
        } catch (e: JSONException) {
            CommentsPage(emptyList(), null, error = FeedError.SERVICE)
        }
    }

    companion object {
        /** Région des tendances (RDC). Les listes « populaires » dépendent du pays. */
        const val DEFAULT_REGION = "CD"
        private const val MAX_IDS_PER_REQUEST = 50

        /** Identifiant d'un commentaire (« Ugx…AaABAg », suivi de « .identifiant » pour une réponse) : même règle que le serveur. */
        private val COMMENT_ID = Regex("^[A-Za-z0-9_.-]{10,100}$")
    }
}
