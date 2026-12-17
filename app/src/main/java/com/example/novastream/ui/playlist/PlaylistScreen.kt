package com.example.novastream.ui.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.novastream.R
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.VideoCard
import com.example.novastream.ui.home.messageRes
import com.example.novastream.youtube.YouTubePlaylist
import com.example.novastream.youtube.YouTubeVideo

/**
 * Une liste de lecture : titre, chaîne, bouton « Tout lire » (lance la première vidéo ; la suite de la liste
 * apparaît dans « À suivre » sous le lecteur), puis ses vidéos, chargées page après page en défilant.
 */
@Composable
fun PlaylistScreen(
    viewModel: PlaylistViewModel,
    savedIds: Set<String>,
    onToggleSaved: (YouTubeVideo) -> Unit,
    onOpenVideo: (video: YouTubeVideo, pool: List<YouTubeVideo>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 1 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, state.videos.size, state.nextPageToken) {
        if (nearEnd) viewModel.loadMore()
    }

    val error = state.error
    Column(modifier.fillMaxSize()) {
        ScreenHeader(
            title = state.playlist?.title?.ifBlank { null } ?: stringResource(R.string.playlist_title),
            onBack = onBack
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item(key = "header") {
                PlaylistHeader(
                    playlist = state.playlist,
                    canPlay = state.videos.isNotEmpty(),
                    onPlayAll = { state.videos.firstOrNull()?.let { onOpenVideo(it, state.videos) } }
                )
            }
            if (state.loading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            if (error != null && state.videos.isEmpty() && !state.loading) {
                item(key = "error") {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = stringResource(error.messageRes())
                    ) {
                        OutlinedButton(onClick = viewModel::retry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            items(state.videos, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    saved = video.id in savedIds,
                    onOpen = { onOpenVideo(video, state.videos) },
                    onToggleSaved = { onToggleSaved(video) }
                )
            }
            if (state.loadingMore) {
                item(key = "loading_more") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            if (state.videos.isNotEmpty()) {
                item(key = "attribution") {
                    Text(
                        stringResource(R.string.youtube_attribution),
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistHeader(
    playlist: YouTubePlaylist?,
    canPlay: Boolean,
    onPlayAll: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (playlist != null) {
            Text(
                playlist.title.ifBlank { stringResource(R.string.video_untitled) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            val channel = playlist.channelTitle.ifBlank { stringResource(R.string.channel_unknown) }
            val count = playlist.itemCount
            val details = if (count != null) {
                val shown = count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                "$channel · " + pluralStringResource(R.plurals.playlist_videos, shown, shown)
            } else {
                channel
            }
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(onClick = onPlayAll, enabled = canPlay) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.playlist_play_all))
        }
    }
}
