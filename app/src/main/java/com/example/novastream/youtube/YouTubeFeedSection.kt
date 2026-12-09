package com.example.novastream.youtube

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun YouTubeFeedSection(query: String, category: String, onOpenVideo: (String) -> Unit) {
    var result by remember { mutableStateOf(YouTubeFeedResult(emptyList(), null)) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var moreError by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(query, category, refreshKey) {
        loading = true
        moreError = null
        result = YouTubeRepository.load(query, category)
        loading = false
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when {
            loading -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Color(0xFF3F8CFF))
            }
            result.error != null -> Column {
                Text(result.error.orEmpty(), color = Color(0xFF6D6D75), fontSize = 13.sp)
                TextButton(onClick = { refreshKey++ }) {
                    Text("Réessayer", color = Color(0xFF3F8CFF))
                }
            }
            result.videos.isEmpty() -> Text(
                "Aucune vidéo YouTube trouvée pour cette sélection.",
                color = Color(0xFF66666F)
            )
            else -> {
                result.videos.forEach { video ->
                    Column {
                        androidx.compose.foundation.layout.Box(
                            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF24242B))
                                .clickable { onOpenVideo(video.id) }
                        ) {
                            if (video.thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = video.thumbnailUrl,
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
                        Text(
                            video.title,
                            color = Color(0xFF202027),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            buildString {
                                append(video.channelTitle.ifBlank { "Chaîne YouTube" })
                                if (video.viewCount > 0) append(" · ${formatViews(video.viewCount)} vues")
                            },
                            color = Color(0xFF777780),
                            fontSize = 12.sp
                        )
                    }
                }
                if (result.nextPageToken != null) {
                    TextButton(
                        enabled = !loadingMore,
                        onClick = {
                            val token = result.nextPageToken
                            if (token != null && !loadingMore) {
                                scope.launch {
                                    loadingMore = true
                                    moreError = null
                                    val next = YouTubeRepository.load(query, category, token)
                                    if (next.error == null) {
                                        result = result.copy(
                                            videos = result.videos + next.videos,
                                            nextPageToken = next.nextPageToken
                                        )
                                    } else {
                                        moreError = next.error
                                    }
                                    loadingMore = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loadingMore) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(end = 8.dp),
                                color = Color(0xFF3F8CFF)
                            )
                        }
                        Text(if (loadingMore) "Chargement…" else "Charger plus de vidéos")
                    }
                }
                moreError?.let { error ->
                    Text(error, color = Color(0xFFB3261E), fontSize = 12.sp)
                }
            }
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
