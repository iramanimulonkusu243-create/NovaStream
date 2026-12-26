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

private val LANGUAGE_TAG = Regex("^([A-Za-z]{2,3})(?:-[A-Za-z0-9]{2,8}){0,2}$")

/** Langue sans région, en minuscules (« fr-CD » devient « fr »), sinon vide. */
private fun String.asLanguage(): String = LANGUAGE_TAG.matchEntire(this)?.groupValues?.get(1)?.lowercase().orEmpty()

private val COUNTRY_CODE = Regex("^[A-Za-z]{2}$")

/** Code de pays à deux lettres, en majuscules, sinon vide. */
private fun String.asCountry(): String = if (COUNTRY_CODE.matches(this)) uppercase() else ""

private const val MAX_TAGS = 8
private const val MAX_TAG_LENGTH = 40

/** Mots-clés : sans vide ni doublon, courts, 8 au plus. */
private fun JSONArray?.asTags(): List<String> {
    if (this == null) return emptyList()
    val tags = LinkedHashSet<String>()
    for (index in 0 until length()) {
        if (isNull(index)) continue
        val tag = optString(index).trim().take(MAX_TAG_LENGTH)
        if (tag.isNotEmpty()) tags.add(tag)
        if (tags.size >= MAX_TAGS) break
    }
    return tags.toList()
}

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
        likeCount = item.text("likeCount").toLongOrNull()?.takeIf { it >= 0 },
        categoryId = item.text("categoryId").asCategoryId(),
        language = item.text("language").asLanguage(),
        channelCountry = item.text("channelCountry").asCountry(),
        tags = item.optJSONArray("tags").asTags(),
        commentCount = item.text("commentCount").toLongOrNull()?.takeIf { it >= 0 }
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
        itemCount = item.text("itemCount").toLongOrNull()?.takeIf { it >= 0 },
        channelThumbnailUrl = item.httpsUrl("channelThumbnailUrl")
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
    .put("language", language)
    .put("channelCountry", channelCountry)
    .put("tags", JSONArray().also { array -> tags.forEach { array.put(it) } })
    .apply { commentCount?.let { put("commentCount", it) } }

fun YouTubePlaylist.toJson(): JSONObject = JSONObject()
    .put("kind", "playlist")
    .put("id", id)
    .put("title", title)
    .put("channelTitle", channelTitle)
    .put("channelId", channelId)
    .put("channelThumbnailUrl", channelThumbnailUrl)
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

/** Retourne null si le commentaire n'a pas d'identifiant. */
fun parseComment(item: JSONObject): YouTubeComment? {
    val id = item.text("id")
    if (id.isEmpty()) return null
    val replies = parseCommentList(item.optJSONArray("replies"))
    return YouTubeComment(
        id = id,
        author = item.text("author"),
        authorImageUrl = item.httpsUrl("authorImageUrl"),
        text = item.text("text"),
        likeCount = item.number("likeCount").coerceAtLeast(0L),
        publishedAt = item.text("publishedAt"),
        replyCount = item.number("replyCount").coerceAtLeast(replies.size.toLong()),
        replies = replies
    )
}

/** Liste de commentaires sans doublons ; les entrées invalides sont ignorées. */
private fun parseCommentList(array: JSONArray?): List<YouTubeComment> {
    if (array == null) return emptyList()
    val comments = ArrayList<YouTubeComment>(array.length())
    for (index in 0 until array.length()) {
        val entry = array.optJSONObject(index) ?: continue
        val comment = parseComment(entry) ?: continue
        comments.add(comment)
    }
    return comments.distinctBy { it.id }
}

/**
 * Corps de réponse de /api/youtube/comments et /api/youtube/replies :
 * {"items":[…],"nextPageToken":"…","disabled":false}. Lance JSONException si le JSON est invalide.
 */
fun parseCommentsBody(body: String): CommentsPage {
    val root = JSONObject(body)
    return CommentsPage(
        items = parseCommentList(root.optJSONArray("items")),
        nextPageToken = root.text("nextPageToken").takeIf { it.isNotBlank() },
        disabled = root.optBoolean("disabled", false)
    )
}

/** Transforme une réponse d'erreur du Worker en cause affichable. */
fun classifyError(httpCode: Int, body: String): FeedError {
    val serverCode = runCatching { JSONObject(body).optString("code") }.getOrDefault("")
    return when {
        serverCode == "quota_exceeded" -> FeedError.QUOTA
        serverCode == "rate_limited" || httpCode == 429 -> FeedError.RATE_LIMITED
        // Route inconnue du serveur (ancienne version sans les listes de lecture) ou liste de lecture introuvable.
        httpCode == 404 -> FeedError.UNAVAILABLE
        else -> FeedError.SERVICE
    }
}
