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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.ui.theme.LiveColor
import com.example.novastream.util.formatCount
import com.example.novastream.util.formatDuration
import com.example.novastream.youtube.LiveStatus
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.displayThumbnail
import com.example.novastream.youtube.lighterThumbnail

/**
 * Carte d'une vidéo : grande miniature (appuyer la lit dans NovaStream), puis la photo de la chaîne, le titre
 * et « chaîne · vues · âge ». Utilisée sur l'accueil et sous le lecteur.
 *
 * Un direct en cours porte le badge rouge « EN DIRECT » et le nombre de spectateurs à la place de la durée ;
 * un direct programmé porte « Programmé ». Dans les deux cas le sous-titre se limite au nom de la chaîne.
 */
@Composable
fun VideoCard(
    video: YouTubeVideo,
    saved: Boolean,
    onOpen: () -> Unit,
    onToggleSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dataSaver = LocalDataSaver.current
    // Économie de données : miniature de 320 × 180 au lieu de 480 × 360 (environ 3 fois plus légère).
    val thumbnail = remember(video.id, video.thumbnailUrl, dataSaver) {
        val url = video.displayThumbnail()
        if (dataSaver) lighterThumbnail(url) else url
    }
    val isLive = video.live == LiveStatus.LIVE
    val isUpcoming = video.live == LiveStatus.UPCOMING

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onOpen)
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            when {
                isLive -> LiveBadge(Modifier.align(Alignment.BottomEnd).padding(8.dp))
                isUpcoming -> ThumbnailLabel(stringResource(R.string.live_upcoming), Modifier.align(Alignment.BottomEnd).padding(8.dp))
                else -> ThumbnailLabel(formatDuration(video.durationSeconds), Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
            val viewers = video.liveViewers
            if (isLive && viewers != null) {
                ThumbnailLabel(
                    pluralStringResource(
                        R.plurals.live_viewers,
                        viewers.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        formatCount(viewers)
                    ),
                    Modifier.align(Alignment.BottomStart).padding(8.dp)
                )
            }
            IconButton(
                onClick = onToggleSaved,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(40.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(
                        if (saved) R.string.action_unsave else R.string.action_save
                    ),
                    tint = Color.White
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpen),
            verticalAlignment = Alignment.Top
        ) {
            ChannelAvatar(
                photoUrl = video.channelThumbnailUrl,
                channelName = video.channelTitle,
                size = 40.dp,
                live = isLive
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    video.title.ifBlank { stringResource(R.string.video_untitled) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (isLive || isUpcoming) channelNameOf(video) else videoSubtitle(video),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Petite étiquette noire posée sur une miniature (durée, spectateurs, « Programmé », nombre de vidéos). */
@Composable
fun ThumbnailLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
    )
}

/** Badge rouge « EN DIRECT » avec son point blanc. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LiveColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).background(Color.White, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(
            stringResource(R.string.live_badge),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
