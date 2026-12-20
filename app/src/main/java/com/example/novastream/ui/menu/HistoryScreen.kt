package com.example.novastream.ui.menu

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.data.RecentSite
import com.example.novastream.data.WatchEntry
import com.example.novastream.sites.displayHost
import com.example.novastream.ui.common.ChannelAvatar
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.NovaChip
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SiteIcon
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.displayThumbnail
import com.example.novastream.youtube.youTubePlaceholder
import com.example.novastream.youtube.youTubeThumbnail

private const val TAB_VIDEOS = 0
private const val TAB_SEARCHES = 1
private const val TAB_SITES = 2

/**
 * Historique : vidéos YouTube ouvertes dans NovaStream, recherches récentes et sites ouverts récemment. Chaque ligne
 * se retire d'un appui sur la croix, et « Tout effacer » vide l'onglet affiché. Tout reste sur le téléphone.
 */
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    searches: List<String>,
    sites: List<RecentSite>,
    onOpenVideo: (YouTubeVideo, List<YouTubeVideo>) -> Unit,
    onSearch: (String) -> Unit,
    onOpenSite: (title: String, url: String) -> Unit,
    onRemoveSearch: (String) -> Unit,
    onClearSearches: () -> Unit,
    onRemoveSite: (url: String) -> Unit,
    onClearSites: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val details by viewModel.details.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(TAB_VIDEOS) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.history_title), onBack = onBack)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NovaChip(
                label = stringResource(R.string.history_tab_videos),
                onClick = { tab = TAB_VIDEOS },
                selected = tab == TAB_VIDEOS
            )
            NovaChip(
                label = stringResource(R.string.history_tab_searches),
                onClick = { tab = TAB_SEARCHES },
                selected = tab == TAB_SEARCHES
            )
            NovaChip(
                label = stringResource(R.string.history_tab_sites),
                onClick = { tab = TAB_SITES },
                selected = tab == TAB_SITES
            )
        }

        val listModifier = Modifier.weight(1f).fillMaxWidth()
        when (tab) {
            TAB_VIDEOS -> VideosTab(
                entries = entries,
                details = details,
                failed = failed,
                onOpen = { entry ->
                    onOpenVideo(
                        details[entry.videoId] ?: youTubePlaceholder(entry.videoId),
                        // « À suivre » reprend les autres vidéos de l'historique dont on connaît déjà les détails.
                        entries.mapNotNull { details[it.videoId] }
                    )
                },
                onRemove = viewModel::remove,
                onClear = viewModel::clear,
                onRetry = viewModel::retry,
                modifier = listModifier
            )
            TAB_SEARCHES -> SearchesTab(
                searches = searches,
                onSearch = onSearch,
                onRemove = onRemoveSearch,
                onClear = onClearSearches,
                modifier = listModifier
            )
            else -> SitesTab(
                sites = sites,
                onOpen = onOpenSite,
                onRemove = onRemoveSite,
                onClear = onClearSites,
                modifier = listModifier
            )
        }
    }
}

@Composable
private fun VideosTab(
    entries: List<WatchEntry>,
    details: Map<String, YouTubeVideo>,
    failed: Boolean,
    onOpen: (WatchEntry) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (entries.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.history_videos_empty_title),
                    message = stringResource(R.string.history_videos_empty_message)
                )
            }
        } else {
            item(key = "clear") { ClearAllButton(onClear) }
            if (failed) {
                item(key = "offline") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.history_videos_offline),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
            items(entries, key = { it.videoId }) { entry ->
                HistoryVideoRow(
                    videoId = entry.videoId,
                    video = details[entry.videoId],
                    onOpen = { onOpen(entry) },
                    onRemove = { onRemove(entry.videoId) }
                )
            }
            item(key = "note") {
                Text(
                    stringResource(R.string.history_videos_note),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SearchesTab(
    searches: List<String>,
    onSearch: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (searches.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.history_searches_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item(key = "clear") { ClearAllButton(onClear) }
            items(searches, key = { it }) { query ->
                HistoryLineRow(
                    title = query,
                    subtitle = null,
                    onClick = { onSearch(query) },
                    onRemove = { onRemove(query) },
                    leading = {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun SitesTab(
    sites: List<RecentSite>,
    onOpen: (title: String, url: String) -> Unit,
    onRemove: (url: String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (sites.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.history_sites_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item(key = "clear") { ClearAllButton(onClear) }
            items(sites, key = { it.url }) { site ->
                HistoryLineRow(
                    title = site.title,
                    subtitle = displayHost(site.url),
                    onClick = { onOpen(site.title, site.url) },
                    onRemove = { onRemove(site.url) },
                    leading = {
                        SiteIcon(siteUrl = site.url, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                    }
                )
            }
        }
    }
}

/** « Tout effacer », à droite, au-dessus de la liste. */
@Composable
private fun ClearAllButton(onClear: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = {
                onClear()
                Toast.makeText(context, R.string.history_cleared, Toast.LENGTH_SHORT).show()
            }
        ) {
            Text(stringResource(R.string.history_clear_all))
        }
    }
}

/** Une vidéo de l'historique : même présentation que les vidéos enregistrées de « Mes dossiers ». */
@Composable
private fun HistoryVideoRow(
    videoId: String,
    video: YouTubeVideo?,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = video?.displayThumbnail() ?: youTubeThumbnail(videoId),
                contentDescription = null,
                modifier = Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    video?.title?.ifBlank { null } ?: stringResource(R.string.video_untitled),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelAvatar(
                        photoUrl = video?.channelThumbnailUrl.orEmpty(),
                        channelName = video?.channelTitle.orEmpty(),
                        size = 20.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        video?.channelTitle?.ifBlank { null } ?: stringResource(R.string.channel_unknown),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            RemoveButton(onRemove)
        }
    }
}

/** Une recherche ou un site : une icône, un titre, une ligne d'explication facultative et la croix pour le retirer. */
@Composable
private fun HistoryLineRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    leading: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            RemoveButton(onRemove)
        }
    }
}

@Composable
private fun RemoveButton(onRemove: () -> Unit) {
    IconButton(onClick = onRemove) {
        Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.history_remove_item),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
