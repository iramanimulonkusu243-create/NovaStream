package com.example.novastream.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.youtube.YouTubePlaylist
import com.example.novastream.youtube.lighterThumbnail
import com.example.novastream.youtube.videoIdFromThumbnailUrl

/**
 * Carte d'une liste de lecture dans les résultats de recherche : la miniature est surmontée de deux bandes plus
 * étroites (l'effet de pile de YouTube), avec le nombre de vidéos. Appuyer ouvre la liste.
 */
@Composable
fun PlaylistCard(
    playlist: YouTubePlaylist,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dataSaver = LocalDataSaver.current
    val thumbnail = remember(playlist.thumbnailUrl, dataSaver) {
        if (dataSaver) lighterThumbnail(playlist.thumbnailUrl) else playlist.thumbnailUrl
    }
    // La miniature d'une liste est celle de sa première vidéo : on la retrouve pour l'afficher en haute définition.
    val thumbnailVideoId = remember(playlist.thumbnailUrl) { videoIdFromThumbnailUrl(playlist.thumbnailUrl) }
    val stackColor = MaterialTheme.colorScheme.outline

    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth(0.84f).height(5.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(stackColor.copy(alpha = 0.45f))
            )
            Spacer(Modifier.height(2.dp))
            Box(
                Modifier.fillMaxWidth(0.92f).height(5.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(stackColor.copy(alpha = 0.7f))
            )
            Spacer(Modifier.height(2.dp))
            Box(
                Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (thumbnailVideoId != null) {
                    VideoThumbnail(videoId = thumbnailVideoId, modifier = Modifier.fillMaxSize())
                } else if (thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = thumbnail,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                val count = playlist.itemCount
                if (count != null) {
                    ThumbnailLabel(
                        pluralStringResource(
                            R.plurals.playlist_videos,
                            count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        ),
                        Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            ChannelAvatar(photoUrl = playlist.channelThumbnailUrl, channelName = playlist.channelTitle, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.title.ifBlank { stringResource(R.string.video_untitled) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val channel = playlist.channelTitle.ifBlank { stringResource(R.string.channel_unknown) }
                Text(
                    stringResource(R.string.playlist_subtitle, channel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
