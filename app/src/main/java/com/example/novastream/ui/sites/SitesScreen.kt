package com.example.novastream.ui.sites

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.data.RecentSitesStore
import com.example.novastream.sites.SiteCategory
import com.example.novastream.sites.displayHost
import com.example.novastream.sites.faviconUrl
import com.example.novastream.sites.popularSites
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.theme.FavoriteColor

private const val PREFS_NAME = "novastream_sites"
private const val KEY_FAVORITES = "favorites"

/**
 * Catalogue de sites populaires. Un clic ouvre le site dans un onglet du navigateur du téléphone
 * (il garde donc ses propres connexions, mots de passe et protections) ; NovaStream n'affiche jamais ces sites lui-même.
 */
@Composable
fun SitesScreen(
    recentSites: RecentSitesStore,
    onBack: () -> Unit,
    onOpenSite: (title: String, url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(SiteCategory.ALL) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()) }
    var recents by remember { mutableStateOf(recentSites.read()) }

    val visible = remember(query, category, favoritesOnly, favorites) {
        val needle = query.trim()
        popularSites.filter { site ->
            (category == SiteCategory.ALL || site.category == category) &&
                (needle.isEmpty() || site.name.contains(needle, ignoreCase = true) || site.url.contains(needle, ignoreCase = true)) &&
                (!favoritesOnly || site.name in favorites)
        }
    }
    val showRecents = query.isBlank() && category == SiteCategory.ALL && !favoritesOnly && recents.isNotEmpty()

    fun open(title: String, url: String) {
        onOpenSite(title, url)
        // L'ajout aux récents est immédiat : on relit la liste pour l'afficher au retour.
        recents = recentSites.read()
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.sites_title), onBack = onBack)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.sites_search_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.action_clear))
                    }
                }
            }
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "favorites") {
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text(stringResource(R.string.filter_favorites)) },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, tint = FavoriteColor) }
                )
            }
            items(SiteCategory.entries, key = { it.name }) { option ->
                FilterChip(
                    selected = category == option,
                    onClick = { category = option },
                    label = { Text(stringResource(option.label)) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showRecents) {
                item(key = "recents_title") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(stringResource(R.string.sites_recent), Modifier.weight(1f))
                        TextButton(onClick = {
                            recentSites.clear()
                            recents = emptyList()
                        }) { Text(stringResource(R.string.action_clear)) }
                    }
                }
                items(recents, key = { "recent_${it.url}" }) { site ->
                    SiteRow(
                        name = site.title,
                        url = site.url,
                        favorite = null,
                        onOpen = { open(site.title, site.url) },
                        onToggleFavorite = {}
                    )
                }
                item(key = "all_title") { SectionTitle(stringResource(R.string.sites_all)) }
            }

            items(visible, key = { it.name }) { site ->
                val isFavorite = site.name in favorites
                SiteRow(
                    name = site.name,
                    url = site.url,
                    favorite = isFavorite,
                    onOpen = { open(site.name, site.url) },
                    onToggleFavorite = {
                        favorites = if (isFavorite) favorites - site.name else favorites + site.name
                        prefs.edit().putStringSet(KEY_FAVORITES, favorites).apply()
                    }
                )
            }

            if (visible.isEmpty()) {
                item(key = "none") {
                    Text(
                        stringResource(R.string.sites_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Ligne d'un site ; `favorite = null` pour les sites récents (pas d'étoile). */
@Composable
private fun SiteRow(
    name: String,
    url: String,
    favorite: Boolean?,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = faviconUrl(url),
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(CircleShape)
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    displayHost(url),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (favorite != null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(
                            if (favorite) R.string.sites_remove_favorite else R.string.sites_add_favorite
                        ),
                        tint = FavoriteColor
                    )
                }
            }
        }
    }
}
