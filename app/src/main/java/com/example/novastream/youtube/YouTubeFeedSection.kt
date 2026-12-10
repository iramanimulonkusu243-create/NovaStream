package com.example.novastream.youtube

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val FEED_CACHE_PREFS = "novastream_youtube_feed_cache"

private fun feedCacheKey(query: String, category: String) =
    "feed_${(query.trim() + "|" + category).hashCode()}"

private fun readFeedCache(context: Context, query: String, category: String): YouTubeFeedResult? {
    val raw = context.getSharedPreferences(FEED_CACHE_PREFS, Context.MODE_PRIVATE)
        .getString(feedCacheKey(query, category), null) ?: return null
    return runCatching {
        val root = JSONObject(raw)
        val array = root.optJSONArray("items") ?: JSONArray()
        val videos = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(YouTubeVideo(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    channelTitle = item.optString("channelTitle"),
                    channelId = item.optString("channelId"),
                    thumbnailUrl = item.optString("thumbnailUrl"),
                    viewCount = item.optLong("viewCount"),
                    durationSeconds = item.optLong("durationSeconds"),
                    publishedAt = item.optString("publishedAt")
                ))
            }
        }
        if (videos.isEmpty()) null else YouTubeFeedResult(
            videos,
            root.optString("nextPageToken").takeIf { it.isNotBlank() }
        )
    }.getOrNull()
}

private fun writeFeedCache(context: Context, query: String, category: String, result: YouTubeFeedResult) {
    if (result.videos.isEmpty()) return
    val array = JSONArray()
    result.videos.forEach { video ->
        array.put(JSONObject()
            .put("id", video.id)
            .put("title", video.title)
            .put("channelTitle", video.channelTitle)
            .put("channelId", video.channelId)
            .put("thumbnailUrl", video.thumbnailUrl)
            .put("viewCount", video.viewCount)
            .put("durationSeconds", video.durationSeconds)
            .put("publishedAt", video.publishedAt))
    }
    val json = JSONObject().put("items", array)
        .put("nextPageToken", result.nextPageToken.orEmpty()).toString()
    context.getSharedPreferences(FEED_CACHE_PREFS, Context.MODE_PRIVATE)
        .edit().putString(feedCacheKey(query, category), json).apply()
}

@Composable
fun YouTubeFeedSection(query: String, category: String, refreshSignal: Int = 0, onRefreshFinished: () -> Unit = {}, onOpenVideo: (String) -> Unit) {
    val context = LocalContext.current
    val screenHeightPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val initialCache = remember(query, category) { readFeedCache(context, query, category) }
    var result by remember(query, category) {
        mutableStateOf(initialCache ?: YouTubeFeedResult(emptyList(), null))
    }
    var loading by remember(query, category) { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var moreError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var endVisible by remember { mutableStateOf(false) }
    var visibleCount by remember(query, category) { mutableStateOf(6) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query, category, refreshKey, refreshSignal) {
        loading = result.videos.isEmpty()
        val fresh = YouTubeRepository.load(query, category)
        if (fresh.error == null && fresh.videos.isNotEmpty()) {
            result = fresh
            visibleCount = 6
            endVisible = false
            moreError = null
            writeFeedCache(context, query, category, fresh)
        }
        loading = false
        onRefreshFinished()
    }

    LaunchedEffect(endVisible, result.nextPageToken, query, category, visibleCount) {
        val token = result.nextPageToken
        if (endVisible && !loadingMore) {
            if (visibleCount < result.videos.size) {
                // Affiche d'abord les vidéos déjà reçues avant de demander une nouvelle page.
                visibleCount = (visibleCount + 6).coerceAtMost(result.videos.size)
            } else if (token != null) {
                loadingMore = true
                moreError = null
                val next = YouTubeRepository.load(query, category, token)
                if (next.error == null && next.videos.isNotEmpty()) {
                    result = result.copy(
                        videos = result.videos + next.videos,
                        nextPageToken = next.nextPageToken
                    )
                    visibleCount += 6
                    writeFeedCache(context, query, category, result)
                } else if (next.error != null) {
                    moreError = next.error
                }
                loadingMore = false
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (loading && result.videos.isEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Color(0xFF3F8CFF))
            }
        }
        if (result.videos.isEmpty() && !loading) {
            Column {
                Text("Aucune vidéo disponible pour cette sélection.", color = Color(0xFF66666F))
                TextButton(onClick = { refreshKey++ }) { Text("Réessayer", color = Color(0xFF3F8CFF)) }
            }
        }
        result.videos.take(visibleCount).forEachIndexed { index, video ->
            Column {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF24242B))
                        .clickable { onOpenVideo(video.id) }
                ) {
                    if (video.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(video.thumbnailUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .build(),
                            contentDescription = "Miniature de ${video.title}",
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Text(
                        formatDuration(video.durationSeconds),
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
                            .padding(9.dp).clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(video.title, color = Color(0xFF202027), fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(video.channelTitle.ifBlank { "Chaîne YouTube" })
                        if (video.viewCount > 0) append(" · ${formatViews(video.viewCount)} vues")
                    },
                    color = Color(0xFF777780), fontSize = 12.sp
                )
                if (index == result.videos.take(visibleCount).lastIndex) {
                    Spacer(
                        Modifier.height(1.dp).onGloballyPositioned { coordinates ->
                            endVisible = coordinates.boundsInWindow().bottom <= screenHeightPx
                        }
                    )
                }
            }
        }
        if (loadingMore) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Color(0xFF3F8CFF))
            }
        }
        moreError?.let { error ->
            Text(error, color = Color(0xFFB3261E), fontSize = 12.sp)
            TextButton(onClick = { endVisible = true }) { Text("Réessayer", color = Color(0xFF3F8CFF)) }
        }
        if (result.videos.isNotEmpty() && loading.not() && result.nextPageToken == null) {
            Text("Tu es à jour.", color = Color(0xFF777780), fontSize = 11.sp)
        }
    }
}

private fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return "--:--"
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remaining = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, remaining)
    else "%d:%02d".format(minutes, remaining)
}

private fun formatViews(value: Long): String = when {
    value >= 1_000_000 -> "%.1f M".format(value / 1_000_000.0)
    value >= 1_000 -> "%.1f k".format(value / 1_000.0)
    else -> value.toString()
}
