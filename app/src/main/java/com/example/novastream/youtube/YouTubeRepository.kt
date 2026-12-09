package com.example.novastream.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class YouTubeVideo(
    val id: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val viewCount: Long,
    val durationSeconds: Long,
    val publishedAt: String
)

data class YouTubeFeedResult(
    val videos: List<YouTubeVideo>,
    val nextPageToken: String?,
    val error: String? = null
)

object YouTubeRepository {
    private const val WORKER = "https://novastream-oauth.ir-amanimulonkusu243.workers.dev"

    suspend fun load(query: String, category: String, pageToken: String? = null): YouTubeFeedResult =
        withContext(Dispatchers.IO) {
            // Do not present the public popular feed as if it were the user's subscriptions.
            // A dedicated authenticated subscriptions endpoint is not implemented yet.
            if (category == "Subscriptions") {
                return@withContext YouTubeFeedResult(
                    emptyList(),
                    null,
                    "Les abonnements nécessitent une connexion YouTube et une route dédiée. Cette fonction n'est pas encore disponible."
                )
            }

            runCatching {
                val endpoint = if (query.isBlank()) "/api/youtube/feed" else "/api/youtube/search"
                val params = mutableListOf<String>()
                if (query.isNotBlank()) params += "q=" + URLEncoder.encode(query, "UTF-8")
                categoryId(category)?.let { params += "categoryId=$it" }
                if (!pageToken.isNullOrBlank()) params += "pageToken=" + URLEncoder.encode(pageToken, "UTF-8")
                params += "regionCode=CD"
                val url = "$WORKER$endpoint?${params.joinToString("&")}"
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                try {
                    val code = connection.responseCode
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) {
                        val message = runCatching { JSONObject(body).optString("error") }.getOrNull()
                        return@withContext YouTubeFeedResult(
                            emptyList(),
                            null,
                            message?.takeIf { it.isNotBlank() }
                                ?: "Le service YouTube est indisponible (HTTP $code)."
                        )
                    }
                    val root = JSONObject(body)
                    val array = root.optJSONArray("items")
                    val videos = buildList {
                        if (array != null) for (index in 0 until array.length()) {
                            val item = array.optJSONObject(index) ?: continue
                            val id = item.optString("id")
                            if (id.isBlank()) continue
                            add(
                                YouTubeVideo(
                                    id = id,
                                    title = item.optString("title", "Vidéo YouTube"),
                                    channelTitle = item.optString("channelTitle"),
                                    channelId = item.optString("channelId"),
                                    thumbnailUrl = item.optString("thumbnailUrl"),
                                    viewCount = item.optString("viewCount").toLongOrNull() ?: 0L,
                                    durationSeconds = item.optString("durationSeconds").toLongOrNull() ?: 0L,
                                    publishedAt = item.optString("publishedAt")
                                )
                            )
                        }
                    }
                    YouTubeFeedResult(
                        videos,
                        root.optString("nextPageToken").takeIf { it.isNotBlank() }
                    )
                } finally {
                    connection.disconnect()
                }
            }.getOrElse {
                YouTubeFeedResult(
                    emptyList(),
                    null,
                    "Connexion impossible. Vérifie Internet et réessaie."
                )
            }
        }

    private fun categoryId(category: String): String? = when (category) {
        "Musique" -> "10"
        "Divertissement" -> "24"
        "Sport" -> "17"
        "Technologie" -> "28"
        "Films" -> "1"
        "Éducation" -> "27"
        "Actualités" -> "25"
        else -> null
    }
}
