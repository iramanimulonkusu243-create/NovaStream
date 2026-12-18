package com.example.novastream.youtube

import com.example.novastream.util.isValidPlaylistId
import com.example.novastream.util.isValidVideoId
import org.json.JSONArray
import org.json.JSONObject

// Lecture et écriture JSON des vidéos et des listes de lecture : réponses du Worker et cache local.
// Couvert par des tests unitaires.

/** Texte d'un champ, vide s'il est absent ou null (org.json renverrait sinon la chaîne « null »). */
private fun JSONObject.text(name: String): String = if (isNull(name)) "" else optString(name)

private fun JSONObject.number(name: String): Long = text(name).toLongOrNull() ?: 0L

/** Adresse d'image : seules les adresses https:// sont gardées, le reste donne un texte vide. */
private fun JSONObject.httpsUrl(name: String): String = text(name).takeIf { it.startsWith("https://") } ?: ""

private val CATEGORY_ID = Regex("^[0-9]{1,3}$")

/** Identifiant de catégorie YouTube (1 à 3 chiffres), sinon vide. */
private fun String.asCategoryId(): String = if (CATEGORY_ID.matches(this)) this else ""

/** « live » et « upcoming » sont les seules valeurs du Worker ; tout le reste est une vidéo ordinaire. */
internal fun parseLiveStatus(value: String): LiveStatus = when (value) {
    "live" -> LiveStatus.LIVE
    "upcoming" -> LiveStatus.UPCOMING
    else -> LiveStatus.NONE
}

private fun LiveStatus.wire(): String = when (this) {
    LiveStatus.LIVE -> "live"
    LiveStatus.UPCOMING -> "upcoming"
    LiveStatus.NONE -> ""
}

/** Retourne null si l'identifiant n'est pas un identifiant YouTube valide. */
fun parseVideo(item: JSONObject): YouTubeVideo? {
    val id = item.text("id")
    if (!isValidVideoId(id)) return null
    val live = parseLiveStatus(item.text("live"))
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
        likeCount = item.text("likeCount").toLongOrNull()?.takeIf { it >= 0 },
        categoryId = item.text("categoryId").asCategoryId(),
        live = live,
        liveViewers = if (live == LiveStatus.LIVE) item.text("liveViewers").toLongOrNull()?.takeIf { it >= 0 } else null,
        scheduledStart = if (live == LiveStatus.UPCOMING) item.text("scheduledStart") else ""
    )
}

/** Retourne null si l'identifiant n'a pas la forme d'un identifiant de liste de lecture YouTube. */
fun parsePlaylist(item: JSONObject): YouTubePlaylist? {
    val id = item.text("id")
    if (!isValidPlaylistId(id)) return null
    return YouTubePlaylist(
        id = id,
        title = item.text("title"),
        channelTitle = item.text("channelTitle"),
        channelId = item.text("channelId"),
        thumbnailUrl = item.httpsUrl("thumbnailUrl"),
        itemCount = item.text("itemCount").toLongOrNull()?.takeIf { it >= 0 }
    )
}

/** Une vidéo (par défaut, comme dans les anciens caches) ou une liste de lecture (« kind »: « playlist »). */
fun parseItem(item: JSONObject): FeedItem? =
    if (item.text("kind") == "playlist") parsePlaylist(item) else parseVideo(item)

fun YouTubeVideo.toJson(): JSONObject = JSONObject()
    .put("kind", "video")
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
    .put("categoryId", categoryId)
    .put("live", live.wire())
    .apply { liveViewers?.let { put("liveViewers", it) } }
    .put("scheduledStart", scheduledStart)

fun YouTubePlaylist.toJson(): JSONObject = JSONObject()
    .put("kind", "playlist")
    .put("id", id)
    .put("title", title)
    .put("channelTitle", channelTitle)
    .put("channelId", channelId)
    .put("thumbnailUrl", thumbnailUrl)
    .apply { itemCount?.let { put("itemCount", it) } }

/** JSON d'un élément de liste, vidéo ou liste de lecture (cache local). */
fun FeedItem.toJsonObject(): JSONObject = when (this) {
    is YouTubeVideo -> this.toJson()
    is YouTubePlaylist -> this.toJson()
}

/** Liste de vidéos et de listes de lecture sans doublons ; les entrées invalides sont ignorées. */
fun parseItemList(array: JSONArray?): List<FeedItem> {
    if (array == null) return emptyList()
    val items = ArrayList<FeedItem>(array.length())
    for (index in 0 until array.length()) {
        val entry = array.optJSONObject(index) ?: continue
        val item = parseItem(entry) ?: continue
        items.add(item)
    }
    return items.distinctBy { it.id }
}

/** Les vidéos seules d'un tableau JSON ; les listes de lecture et les entrées invalides sont ignorées. */
fun parseVideoList(array: JSONArray?): List<YouTubeVideo> = parseItemList(array).filterIsInstance<YouTubeVideo>()

/**
 * Corps de réponse du Worker : {"items":[…],"nextPageToken":"…"} (et "playlist" pour /api/youtube/playlist).
 * Lance JSONException si le JSON est invalide.
 */
fun parseFeedBody(body: String): YouTubeFeedResult {
    val root = JSONObject(body)
    return YouTubeFeedResult(
        items = parseItemList(root.optJSONArray("items")),
        nextPageToken = root.text("nextPageToken").takeIf { it.isNotBlank() },
        playlist = root.optJSONObject("playlist")?.let { parsePlaylist(it) }
    )
}

/** Transforme une réponse d'erreur du Worker en cause affichable. */
fun classifyError(httpCode: Int, body: String): FeedError {
    val serverCode = runCatching { JSONObject(body).optString("code") }.getOrDefault("")
    return when {
        serverCode == "quota_exceeded" -> FeedError.QUOTA
        serverCode == "rate_limited" || httpCode == 429 -> FeedError.RATE_LIMITED
        // Route inconnue du serveur (ancienne version sans les directs ni les listes) ou liste de lecture introuvable.
        httpCode == 404 -> FeedError.UNAVAILABLE
        else -> FeedError.SERVICE
    }
}
