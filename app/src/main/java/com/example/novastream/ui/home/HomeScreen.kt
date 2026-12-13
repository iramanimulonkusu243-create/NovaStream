package com.example.novastream.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.util.formatDuration
import com.example.novastream.util.formatViews
import com.example.novastream.util.isWebAddressInput
import com.example.novastream.util.resolveWebAddress
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.displayThumbnail

private data class QuickLink(val name: String, val iconUrl: String, val url: String)

// Logos récupérés directement sur les sites officiels.
private val quickLinks = listOf(
    QuickLink("YouTube", "https://www.youtube.com/favicon.ico", "https://www.youtube.com/"),
    QuickLink("Facebook", "https://www.facebook.com/favicon.ico", "https://www.facebook.com/"),
    QuickLink("Snapchat", "https://www.snapchat.com/favicon.ico", "https://www.snapchat.com/"),
    QuickLink("1XBET", "https://1xbet.com/favicon.ico", "https://1xbet.com/"),
    QuickLink("WeScore", "https://wescore.com/favicon.ico", "https://wescore.com/")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: FeedViewModel,
    savedIds: Set<String>,
    onToggleSaved: (YouTubeVideo) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenSite: (title: String, url: String) -> Unit,
    onOpenSites: () -> Unit,
    onOpenShorts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var searchText by rememberSaveable { mutableStateOf("") }

    // Charge la page suivante quand on approche de la fin de la liste (flux populaire seulement).
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 1 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, state.videos.size, state.nextPageToken, state.autoLoadMore) {
        if (nearEnd && state.autoLoadMore) viewModel.loadMore()
    }

    val submitSearch: () -> Unit = {
        val value = searchText.trim()
        if (value.isNotEmpty()) {
            if (isWebAddressInput(value)) {
                onOpenSite(value, resolveWebAddress(value))
            } else {
                viewModel.submitQuery(value)
            }
        }
    }

    val error = state.error

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.refresh() },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item(key = "header") {
                HomeHeader(
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    onSubmit = submitSearch,
                    selectedCategory = state.category,
                    onSelectCategory = viewModel::selectCategory,
                    activeQuery = state.query,
                    onClearQuery = {
                        searchText = ""
                        viewModel.clearQuery()
                    },
                    onOpenSite = onOpenSite,
                    onOpenSites = onOpenSites,
                    onOpenShorts = onOpenShorts
                )
            }
            if (state.loading && state.videos.isEmpty()) {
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
                        OutlinedButton(onClick = { viewModel.retry() }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
            if (error != null && state.videos.isNotEmpty()) {
                item(key = "banner") {
                    Text(
                        stringResource(R.string.feed_stale_banner),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.videos, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    saved = video.id in savedIds,
                    onOpen = { onOpenVideo(video.id) },
                    onToggleSaved = { onToggleSaved(video) }
                )
            }
            item(key = "footer") {
                FeedFooter(state = state, onLoadMore = { viewModel.loadMore() })
            }
        }
    }
}

@Composable
private fun HomeHeader(
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    selectedCategory: FeedCategory,
    onSelectCategory: (FeedCategory) -> Unit,
    activeQuery: String,
    onClearQuery: () -> Unit,
    onOpenSite: (title: String, url: String) -> Unit,
    onOpenSites: () -> Unit,
    onOpenShorts: () -> Unit
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchText,
                onValueChange = onSearchTextChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        stringResource(R.string.search_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = { onSearchTextChange("") }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_clear)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(30.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                )
            )
            IconButton(onClick = onSubmit) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "shorts") {
                AssistChip(
                    onClick = onOpenShorts,
                    label = { Text(stringResource(R.string.category_shorts)) }
                )
            }
            items(FeedCategory.entries.toList(), key = { it.id }) { category ->
                FilterChip(
                    selected = category == selectedCategory,
                    onClick = { onSelectCategory(category) },
                    label = { Text(stringResource(category.label)) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        QuickLinks(onOpenSite = onOpenSite, onOpenSites = onOpenSites)
        Spacer(Modifier.height(16.dp))

        if (activeQuery.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.feed_results_for, activeQuery),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = onClearQuery) { Text(stringResource(R.string.feed_clear_search)) }
            }
        } else {
            SectionTitle(
                stringResource(R.string.feed_popular_title),
                Modifier.padding(horizontal = 16.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun QuickLinks(
    onOpenSite: (title: String, url: String) -> Unit,
    onOpenSites: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        quickLinks.forEach { link ->
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenSite(link.name, link.url) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(
                    model = link.iconUrl,
                    contentDescription = link.name,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    link.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenSites)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "•••",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.quick_links_more),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VideoCard(
    video: YouTubeVideo,
    saved: Boolean,
    onOpen: () -> Unit,
    onToggleSaved: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onOpen)
        ) {
            AsyncImage(
                model = video.displayThumbnail(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Text(
                formatDuration(video.durationSeconds),
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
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
        Spacer(Modifier.height(8.dp))
        Text(
            video.title.ifBlank { stringResource(R.string.video_untitled) },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val channel = video.channelTitle.ifBlank { stringResource(R.string.channel_unknown) }
        Text(
            if (video.viewCount > 0) {
                stringResource(R.string.video_subtitle_views, channel, formatViews(video.viewCount))
            } else {
                channel
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
        } else if (state.videos.isNotEmpty() && state.nextPageToken != null && !state.autoLoadMore) {
            OutlinedButton(onClick = onLoadMore) { Text(stringResource(R.string.feed_more_results)) }
        }
        if (state.videos.isNotEmpty()) {
            Text(
                stringResource(R.string.youtube_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
