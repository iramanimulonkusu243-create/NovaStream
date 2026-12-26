package com.example.novastream.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.data.SiteFavorites
import com.example.novastream.sites.PopularSite
import com.example.novastream.sites.displayHost
import com.example.novastream.sites.popularSites
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.common.SiteIcon
import com.example.novastream.ui.theme.FavoriteColor

/**
 * Favoris : les sites marqués d'une étoile dans « Sites populaires » et les vidéos du téléphone marquées d'une étoile
 * dans « Mes vidéos ». Une étoile se retire ici aussi, d'un appui.
 */
@Composable
fun FavoritesScreen(
    localFavorites: List<LocalVideoEntity>,
    onOpenSite: (title: String, url: String) -> Unit,
    onBrowseSites: () -> Unit,
    onPlayLocal: (LocalVideoEntity) -> Unit,
    onToggleLocalFavorite: (uri: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var names by remember { mutableStateOf(SiteFavorites.read(context)) }
    val favoriteSites = remember(names) { popularSites.filter { it.name in names } }

    MenuScreenScaffold(
        title = stringResource(R.string.favorites_title),
        onBack = onBack,
        modifier = modifier
    ) {
        SectionTitle(stringResource(R.string.favorites_sites_section))
        if (favoriteSites.isEmpty()) {
            MenuCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.favorites_sites_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onBrowseSites) {
                        Text(stringResource(R.string.favorites_browse_sites))
                    }
                }
            }
        } else {
            MenuCard {
                favoriteSites.forEachIndexed { index, site ->
                    if (index > 0) HorizontalDivider()
                    FavoriteSiteRow(
                        site = site,
                        onOpen = { onOpenSite(site.name, site.url) },
                        onRemove = {
                            val updated = names - site.name
                            SiteFavorites.write(context, updated)
                            names = updated
                        }
                    )
                }
            }
        }

        SectionTitle(stringResource(R.string.favorites_videos_section))
        if (localFavorites.isEmpty()) {
            Text(
                stringResource(R.string.favorites_videos_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            MenuCard {
                localFavorites.forEachIndexed { index, video ->
                    if (index > 0) HorizontalDivider()
                    FavoriteVideoRow(
                        video = video,
                        onOpen = { onPlayLocal(video) },
                        onUnfavorite = { onToggleLocalFavorite(video.uri) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteSiteRow(site: PopularSite, onOpen: () -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SiteIcon(siteUrl = site.url, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                site.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                displayHost(site.url),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(R.string.sites_remove_favorite),
                tint = FavoriteColor
            )
        }
    }
}

@Composable
private fun FavoriteVideoRow(video: LocalVideoEntity, onOpen: () -> Unit, onUnfavorite: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen)
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.SmartDisplay,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp)
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                video.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                stringResource(R.string.local_video_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onUnfavorite) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(R.string.action_favorite),
                tint = FavoriteColor
            )
        }
    }
}
