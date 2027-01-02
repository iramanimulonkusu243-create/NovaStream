package com.example.novastream.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.novastream.R
import com.example.novastream.ui.common.CollapsingHeader
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.FitText
import com.example.novastream.ui.common.NovaChip
import com.example.novastream.ui.common.PlaylistCard
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.common.SiteIcon
import com.example.novastream.ui.common.VideoCard
import com.example.novastream.ui.common.WHATSAPP_ICON_OVERRIDE
import com.example.novastream.ui.common.WHATSAPP_PACKAGES
import com.example.novastream.ui.common.rememberAppIcon
import com.example.novastream.ui.common.rememberCollapsingHeaderState
import com.example.novastream.ui.common.shortcutsGap
import com.example.novastream.youtube.SearchScope
import com.example.novastream.youtube.YouTubePlaylist
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.delay

/** Raccourci de l'accueil. Les icônes viennent de SiteIconStore (téléchargées une fois, visibles hors connexion). */
private data class QuickLink(val name: String, val url: String)

private val quickLinks = listOf(
    QuickLink("Google", "https://www.google.com/"),
    QuickLink("YouTube", "https://www.youtube.com/"),
    QuickLink("Facebook", "https://www.facebook.com/"),
    QuickLink("Snapchat", "https://www.snapchat.com/"),
    QuickLink("Netflix", "https://www.netflix.com/")
)

/**
 * Raccourci « Status » (statuts WhatsApp) : on affiche d'abord l'icône de WhatsApp telle que le téléphone la montre (celle
 * de l'application installée, jamais redessinée par NovaStream). Sans WhatsApp installé, repli sur l'icône de ce site,
 * téléchargée une fois comme celles des autres raccourcis. Le raccourci ouvre l'écran des statuts de NovaStream.
 */
private const val WHATSAPP_ICON_URL = "https://www.whatsapp.com/"

/** Toutes les adresses dont l'icône est à télécharger dès la première ouverture (raccourcis de l'accueil). */
val quickLinkUrls: List<String> = quickLinks.map { it.url } + WHATSAPP_ICON_URL

/** Vert de la pastille de remplacement du raccourci « Status », tant que l'icône du site n'est pas téléchargée. */
private val MessagingGreen = Color(0xFF25D366)

/** Vérifie une fois par minute (tant que l'accueil est affiché) si la liste a plus d'une heure. */
private const val STALE_CHECK_INTERVAL_MS = 60_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: FeedViewModel,
    savedIds: Set<String>,
    downloadBadge: Int,
    onToggleSaved: (YouTubeVideo) -> Unit,
    onOpenVideo: (video: YouTubeVideo, pool: List<YouTubeVideo>) -> Unit,
    onOpenPlaylist: (YouTubePlaylist) -> Unit,
    onOpenSite: (title: String, url: String) -> Unit,
    onOpenSites: () -> Unit,
    onOpenShorts: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenQuotaFallback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val videos = remember(state.items) { state.items.filterIsInstance<YouTubeVideo>() }

    LaunchedEffect(state.quotaFallbackUrl) {
        viewModel.consumeQuotaFallback()?.let(onOpenQuotaFallback)
    }

    // Le retour (bouton ou geste) quitte d'abord les résultats de recherche avant de quitter l'accueil.
    BackHandler(enabled = state.searching) { viewModel.clearQuery() }

    // Les vidéos se renouvellent toutes les heures : au retour dans l'app, puis une fois par minute tant que
    // l'accueil est affiché. Pas de renouvellement pendant que l'utilisateur lit plus bas dans la liste.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.refreshIfStale()
            while (true) {
                delay(STALE_CHECK_INTERVAL_MS)
                if (listState.firstVisibleItemIndex <= 2) viewModel.refreshIfStale()
            }
        }
    }

    // Charge la page suivante quand on approche de la fin de la liste (fil de l'accueil seulement).
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 1 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, state.items.size, state.nextPageToken, state.autoLoadMore) {
        if (nearEnd && state.autoLoadMore) viewModel.loadMore()
    }

    val error = state.error

    // L'en-tête (recherche, catégories, raccourcis) défile avec les vidéos jusqu'à disparaître, et redescend dès qu'on
    // remonte, même au milieu de la liste. Une nouvelle recherche ou une autre catégorie le remet en place.
    val header = rememberCollapsingHeaderState()
    LaunchedEffect(state.searching, state.category, state.query) { header.expand() }
    val gapBelowShortcuts = shortcutsGap()

    Column(modifier.fillMaxSize().nestedScroll(header.connection)) {
        CollapsingHeader(header) {
            Column {
                HomeTopBar(
                    query = state.query,
                    downloadBadge = downloadBadge,
                    onOpenSearch = onOpenSearch,
                    onClearQuery = viewModel::clearQuery,
                    onOpenDownloads = onOpenDownloads,
                    onOpenMenu = onOpenMenu
                )
                if (state.searching) {
                    SearchFilters(state = state, viewModel = viewModel)
                    Spacer(Modifier.height(6.dp))
                } else {
                    CategoryChips(
                        selected = state.category,
                        onSelect = viewModel::selectCategory,
                        onOpenShorts = onOpenShorts
                    )
                    Spacer(Modifier.height(10.dp))
                    QuickLinks(
                        onOpenSite = onOpenSite,
                        onOpenSites = onOpenSites,
                        onOpenWhatsApp = onOpenWhatsApp
                    )
                    // Environ 0,67 cm (deux tiers d'un centimètre mesuré sur l'écran) entre les raccourcis et la fin de l'en-tête.
                    Spacer(Modifier.height(gapBelowShortcuts))
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (!state.searching) {
                    item(key = "section_title") {
                        Column {
                            SectionTitle(
                                stringResource(state.category.label),
                                Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
                if (state.loading && state.items.isEmpty()) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                if (error != null && state.items.isEmpty() && !state.loading) {
                    item(key = "error") {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = stringResource(error.messageRes())
                        ) {
                            OutlinedButton(onClick = { viewModel.retry() }) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
                if (error != null && state.items.isNotEmpty()) {
                    item(key = "banner") {
                        Text(
                            stringResource(R.string.feed_stale_banner),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(state.items, key = { it.id }) { item ->
                    when (item) {
                        is YouTubeVideo -> VideoCard(
                            video = item,
                            saved = item.id in savedIds,
                            onOpen = { onOpenVideo(item, videos) },
                            onToggleSaved = { onToggleSaved(item) }
                        )
                        is YouTubePlaylist -> PlaylistCard(
                            playlist = item,
                            onOpen = { onOpenPlaylist(item) }
                        )
                    }
                }
                item(key = "footer") {
                    FeedFooter(state = state, onLoadMore = { viewModel.loadMore() })
                }
            }
        }
    }
}

/**
 * Barre du haut, fine : flèche retour (pendant une recherche), barre de recherche (un appui ouvre l'écran de
 * recherche) et icône Téléchargements avec le nombre de téléchargements en cours.
 */
@Composable
private fun HomeTopBar(
    query: String,
    downloadBadge: Int,
    onOpenSearch: () -> Unit,
    onClearQuery: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (query.isNotEmpty()) {
            IconButton(onClick = onClearQuery) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        } else {
            // Bouton du menu latéral, en haut à gauche (pendant une recherche, la flèche retour prend sa place).
            IconButton(onClick = onOpenMenu) {
                Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu_open))
            }
        }
        Row(
            modifier = Modifier.weight(1f).height(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onOpenSearch)
                .padding(start = 14.dp, end = if (query.isNotEmpty()) 4.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (query.isEmpty()) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                // Texte d'invite jamais tronqué : il rétrécit si la place manque.
                FitText(
                    text = stringResource(R.string.search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    query,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onClearQuery, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.feed_clear_search),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        IconButton(onClick = onOpenDownloads) {
            BadgedBox(
                badge = {
                    if (downloadBadge > 0) {
                        Badge { Text(if (downloadBadge > 99) "99+" else downloadBadge.toString()) }
                    }
                }
            ) {
                Icon(
                    Icons.Outlined.Download,
                    contentDescription = stringResource(R.string.downloads_title),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

/** Raccourci vers Shorts, puis les catégories : « Pour vous », « Tendances », musique… */
@Composable
private fun CategoryChips(
    selected: FeedCategory,
    onSelect: (FeedCategory) -> Unit,
    onOpenShorts: () -> Unit
) {
    LazyRow(
        modifier = Modifier.padding(top = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "shorts") {
            // Puce d'action : elle ouvre l'onglet Shorts (selected = null : pas d'état « choisi »).
            NovaChip(
                label = stringResource(R.string.category_shorts),
                onClick = onOpenShorts,
                selected = null
            )
        }
        items(FeedCategory.entries.toList(), key = { it.id }) { category ->
            NovaChip(
                label = stringResource(category.label),
                onClick = { onSelect(category) },
                selected = category == selected
            )
        }
    }
}

/** Pendant une recherche : « Tout », « Listes de lecture », puis les catégories pour ne garder que les vidéos d'un type. */
@Composable
private fun SearchFilters(state: FeedUiState, viewModel: FeedViewModel) {
    LazyRow(
        modifier = Modifier.padding(top = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "scope_all") {
            NovaChip(
                label = stringResource(R.string.search_filter_all),
                onClick = { viewModel.selectScope(SearchScope.ALL) },
                selected = state.searchCategory == null && state.scope == SearchScope.ALL
            )
        }
        item(key = "scope_playlists") {
            NovaChip(
                label = stringResource(R.string.search_filter_playlists),
                onClick = { viewModel.selectScope(SearchScope.PLAYLISTS) },
                selected = state.searchCategory == null && state.scope == SearchScope.PLAYLISTS
            )
        }
        items(FeedCategory.topics, key = { it.id }) { category ->
            NovaChip(
                label = stringResource(category.label),
                onClick = { viewModel.selectSearchCategory(category) },
                selected = state.searchCategory == category
            )
        }
    }
}

/**
 * Raccourcis vers des sites (ouverts dans le navigateur intégré), vers l'enregistrement des statuts WhatsApp
 * et vers le catalogue. Les libellés peuvent passer sur deux lignes : aucun n'est coupé.
 */
@Composable
private fun QuickLinks(
    onOpenSite: (title: String, url: String) -> Unit,
    onOpenSites: () -> Unit,
    onOpenWhatsApp: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Les quatre premiers raccourcis, puis « Status » (statuts WhatsApp), puis Netflix.
        quickLinks.take(4).forEach { link ->
            QuickLinkTile(label = link.name, onClick = { onOpenSite(link.name, link.url) }, modifier = Modifier.weight(1f)) {
                SiteIcon(
                    siteUrl = link.url,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                    contentDescription = link.name
                )
            }
        }
        val whatsAppIcon = rememberAppIcon(WHATSAPP_PACKAGES, WHATSAPP_ICON_OVERRIDE)
        QuickLinkTile(
            label = stringResource(R.string.quick_link_status),
            onClick = onOpenWhatsApp,
            modifier = Modifier.weight(1f)
        ) {
            if (whatsAppIcon != null) {
                // L'icône de WhatsApp telle que le téléphone l'affiche : le libellé « Status » est écrit dessous.
                Image(
                    bitmap = whatsAppIcon,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                SiteIcon(
                    siteUrl = WHATSAPP_ICON_URL,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                    // Tant que l'icône n'est pas téléchargée (premier lancement hors connexion) : pastille verte générique.
                    placeholder = {
                        Box(Modifier.fillMaxSize().background(MessagingGreen), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                )
            }
        }
        quickLinks.drop(4).forEach { link ->
            QuickLinkTile(label = link.name, onClick = { onOpenSite(link.name, link.url) }, modifier = Modifier.weight(1f)) {
                SiteIcon(
                    siteUrl = link.url,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)),
                    contentDescription = link.name
                )
            }
        }
        QuickLinkTile(label = stringResource(R.string.quick_links_more), onClick = onOpenSites, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "•••",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun QuickLinkTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun FeedFooter(state: FeedUiState, onLoadMore: () -> Unit) {
    val moreError = state.moreError
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.loadingMore) {
            CircularProgressIndicator()
        } else if (moreError != null) {
            Text(
                stringResource(moreError.messageRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onLoadMore) { Text(stringResource(R.string.action_retry)) }
        } else if (state.items.isNotEmpty() && state.nextPageToken != null && !state.autoLoadMore) {
            OutlinedButton(onClick = onLoadMore) { Text(stringResource(R.string.feed_more_results)) }
        }
        if (state.items.isNotEmpty()) {
            Text(
                stringResource(R.string.youtube_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
