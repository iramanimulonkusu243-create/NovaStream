package com.example.novastream.youtube

import com.example.novastream.util.isValidVideoId
import org.json.JSONArray
import org.json.JSONObject

// Lecture et écriture JSON des vidéos : réponses du Worker et cache local. Couvert par des tests unitaires.

/** Texte d'un champ, vide s'il est absent ou null (org.json renverrait sinon la chaîne « null »). */
private fun JSONObject.text(name: String): String = if (isNull(name)) "" else optString(name)

private fun JSONObject.number(name: String): Long = text(name).toLongOrNull() ?: 0L

/** Adresse d'image : seules les adresses https:// sont gardées, le reste donne un texte vide. */
private fun JSONObject.httpsUrl(name: String): String = text(name).takeIf { it.startsWith("https://") } ?: ""

/** Retourne null si l'identifiant n'est pas un identifiant YouTube valide. */
fun parseVideo(item: JSONObject): YouTubeVideo? {
    val id = item.text("id")
    if (!isValidVideoId(id)) return null
    return YouTubeVideo(
        id = id,
        title = item.text("title"),
        channelTitle = item.text("channelTitle"),
        channelId = item.text("channelId"),
        thumbnailUrl = item.httpsUrl("thumbnailUrl"),
        viewCount = item.number("viewCount"),
        durationSeconds = item.number("durationSeconds"),
        publishedAt = item.text("publishedAt"),
        channelThumbnailUrl = item.httpsUrl("channelThumbnailUrl"),
        likeCount = item.text("likeCount").toLongOrNull()?.takeIf { it >= 0 }
    )
}

fun YouTubeVideo.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("channelTitle", channelTitle)
    .put("channelId", channelId)
    .put("channelThumbnailUrl", channelThumbnailUrl)
    .put("thumbnailUrl", thumbnailUrl)
    .put("viewCount", viewCount)
    .apply { likeCount?.let { put("likeCount", it) } }
    .put("durationSeconds", durationSeconds)
    .put("publishedAt", publishedAt)

/** Liste de vidéos sans doublons ; les entrées invalides sont ignorées. */
fun parseVideoList(array: JSONArray?): List<YouTubeVideo> {
    if (array == null) return emptyList()
    val videos = ArrayList<YouTubeVideo>(array.length())
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val video = parseVideo(item) ?: continue
        videos.add(video)
    }
    return videos.distinctBy { it.id }
}

/** Corps de réponse du Worker : {"items":[…],"nextPageToken":"…"}. Lance JSONException si le JSON est invalide. */
fun parseFeedBody(body: String): YouTubeFeedResult {
    val root = JSONObject(body)
    return YouTubeFeedResult(
        videos = parseVideoList(root.optJSONArray("items")),
        nextPageToken = root.text("nextPageToken").takeIf { it.isNotBlank() }
    )
}

/** Transforme une réponse d'erreur du Worker en cause affichable. */
fun classifyError(httpCode: Int, body: String): FeedError {
    val serverCode = runCatching { JSONObject(body).optString("code") }.getOrDefault("")
    return when {
        serverCode == "quota_exceeded" -> FeedError.QUOTA
        serverCode == "rate_limited" || httpCode == 429 -> FeedError.RATE_LIMITED
        else -> FeedError.SERVICE
    }
}
