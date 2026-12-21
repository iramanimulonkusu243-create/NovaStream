package com.example.novastream.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.common.ChannelAvatar
import com.example.novastream.ui.common.NovaChip
import com.example.novastream.ui.common.rememberVideoAge
import com.example.novastream.util.formatCount
import com.example.novastream.youtube.CommentOrder
import com.example.novastream.youtube.FeedError
import com.example.novastream.youtube.YouTubeComment
import kotlinx.coroutines.launch

/** Au plus ce nombre de lignes pour un commentaire replié ; « Lire la suite » dévoile le reste. */
private const val COLLAPSED_LINES = 4

/** On charge la page suivante quand il reste au plus ce nombre d'éléments à faire défiler. */
private const val LOAD_MORE_MARGIN = 4

/** Tout ce dont l'interface des commentaires a besoin : l'état affiché et les actions possibles. */
@Immutable
class CommentsController(
    val state: CommentsState,
    val replies: Map<String, RepliesState>,
    val onOrderChange: (CommentOrder) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onToggleReplies: (YouTubeComment) -> Unit,
    val onLoadMoreReplies: (String) -> Unit
)

@Composable
private fun errorText(error: FeedError): String = stringResource(
    when (error) {
        FeedError.OFFLINE -> R.string.feed_error_offline
        FeedError.SERVICE -> R.string.feed_error_service
        FeedError.RATE_LIMITED -> R.string.feed_error_rate_limited
        FeedError.QUOTA -> R.string.comments_error_quota
        FeedError.EMPTY -> R.string.comments_empty
        FeedError.UNAVAILABLE -> R.string.comments_unavailable
    }
)

/**
 * Carte « Commentaires » sous les actions de la vidéo, comme sur YouTube : le titre, le nombre de commentaires et un
 * aperçu du premier. Un appui ouvre la liste complète ([onOpen]).
 */
@Composable
fun CommentsCard(
    commentCount: Long?,
    controller: CommentsController,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = controller.state
    val first = state.items.firstOrNull()
    val error = state.error
    val openLabel = stringResource(R.string.comments_open)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .then(if (state.disabled) Modifier else Modifier.clickable(onClickLabel = openLabel, onClick = onOpen))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.comments_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (commentCount != null && commentCount > 0L) {
                Spacer(Modifier.width(8.dp))
                Text(
                    formatCount(commentCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            if (state.loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        }
        when {
            state.disabled -> Text(
                stringResource(R.string.comments_disabled),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            first != null -> Row(verticalAlignment = Alignment.Top) {
                ChannelAvatar(photoUrl = first.authorImageUrl, channelName = first.author, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    first.text,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            error != null -> Text(
                errorText(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.loaded -> Text(
                stringResource(R.string.comments_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Fenêtre « Commentaires » : tri Populaires / Récents, liste qui se charge au fil du défilement, réponses dépliables. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    commentCount: Long?,
    controller: CommentsController,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.comments_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (commentCount != null && commentCount > 0L) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        formatCount(commentCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = close) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NovaChip(
                    label = stringResource(R.string.comments_sort_top),
                    onClick = { controller.onOrderChange(CommentOrder.TOP) },
                    selected = controller.state.order == CommentOrder.TOP
                )
                NovaChip(
                    label = stringResource(R.string.comments_sort_new),
                    onClick = { controller.onOrderChange(CommentOrder.NEWEST) },
                    selected = controller.state.order == CommentOrder.NEWEST
                )
            }
            Text(
                stringResource(R.string.comments_note),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CommentsList(controller, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun CommentsList(controller: CommentsController, modifier: Modifier = Modifier) {
    val state = controller.state
    val listState = rememberLazyListState()

    // Presque au bout de la liste : on charge la page suivante, sans que la personne ait à appuyer.
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - LOAD_MORE_MARGIN
        }
    }
    LaunchedEffect(nearEnd, state.items.size, state.nextPageToken, state.error) {
        if (nearEnd && state.nextPageToken != null && !state.loading && !state.loadingMore && state.error == null) {
            controller.onLoadMore()
        }
    }

    LazyColumn(state = listState, modifier = modifier, contentPadding = PaddingValues(bottom = 24.dp)) {
        val comments = state.items
        val error = state.error
        when {
            state.disabled -> item(key = "disabled") { CenteredMessage(stringResource(R.string.comments_disabled)) }
            comments.isEmpty() && state.loading -> item(key = "loading") { LoadingRow() }
            comments.isEmpty() && error != null -> item(key = "error") {
                ErrorRow(errorText(error), controller.onRetry)
            }
            comments.isEmpty() && state.loaded -> item(key = "empty") { CenteredMessage(stringResource(R.string.comments_empty)) }
        }
        comments.forEach { comment ->
            val replyState = controller.replies[comment.id]
            item(key = comment.id) {
                CommentRow(
                    comment = comment,
                    repliesExpanded = replyState != null && replyState.expanded,
                    onToggleReplies = { controller.onToggleReplies(comment) }
                )
            }
            if (replyState != null && replyState.expanded) repliesItems(comment.id, replyState, controller)
        }
        if (comments.isNotEmpty()) {
            if (state.loadingMore) {
                item(key = "loading-more") { LoadingRow() }
            } else if (error != null) {
                item(key = "error-more") { ErrorRow(errorText(error), controller.onRetry) }
            }
        }
    }
}

/** Les réponses dépliées d'un commentaire, légèrement en retrait, suivies de « Afficher plus de réponses » s'il y en a d'autres. */
private fun LazyListScope.repliesItems(commentId: String, state: RepliesState, controller: CommentsController) {
    items(state.items, key = { "r:" + it.id }) { reply ->
        CommentRow(comment = reply, isReply = true)
    }
    val error = state.error
    when {
        state.loading -> item(key = "r-loading:$commentId") { LoadingRow() }
        error != null -> item(key = "r-error:$commentId") {
            ErrorRow(errorText(error), onRetry = { controller.onLoadMoreReplies(commentId) }, startPadding = 68.dp)
        }
        state.nextPageToken != null -> item(key = "r-more:$commentId") {
            Row(
                Modifier.fillMaxWidth().padding(start = 60.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.comments_more_replies),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { controller.onLoadMoreReplies(commentId) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

/**
 * Un commentaire, comme sur YouTube : photo, « auteur · âge », texte (4 lignes, puis « Lire la suite »), nombre de
 * « J'aime » (lecture seule) et, s'il y en a, le bouton qui déplie ses réponses. Une réponse est plus petite et en retrait.
 */
@Composable
private fun CommentRow(
    comment: YouTubeComment,
    modifier: Modifier = Modifier,
    isReply: Boolean = false,
    repliesExpanded: Boolean = false,
    onToggleReplies: () -> Unit = {}
) {
    val avatarSize: Dp = if (isReply) 28.dp else 40.dp
    val age = rememberVideoAge(comment.publishedAt)
    Row(
        modifier.fillMaxWidth().padding(start = if (isReply) 56.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        ChannelAvatar(photoUrl = comment.authorImageUrl, channelName = comment.author, size = avatarSize)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.author,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (age != null) {
                    Text(
                        " · $age",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            ExpandableText(comment.text, MaterialTheme.typography.bodyMedium)
            if (comment.likeCount > 0L) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.ThumbUp,
                        contentDescription = stringResource(R.string.watch_likes),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        formatCount(comment.likeCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isReply && comment.replyCount > 0L) {
                val count = comment.replyCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                Row(
                    Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleReplies)
                        .padding(end = 10.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (repliesExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (repliesExpanded) {
                            stringResource(R.string.comments_hide_replies)
                        } else {
                            pluralStringResource(R.plurals.comments_replies, count, count)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

/** Texte limité à [COLLAPSED_LINES] lignes, avec « Lire la suite » / « Réduire » quand il est plus long. */
@Composable
private fun ExpandableText(text: String, style: TextStyle) {
    var expanded by remember(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text,
        style = style,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result -> if (!expanded) overflows = result.hasVisualOverflow }
    )
    if (overflows || expanded) {
        Text(
            stringResource(if (expanded) R.string.comments_read_less else R.string.comments_read_more),
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { expanded = !expanded }.padding(vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun LoadingRow() {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun CenteredMessage(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ErrorRow(message: String, onRetry: () -> Unit, startPadding: Dp = 16.dp) {
    Column(
        Modifier.fillMaxWidth().padding(start = startPadding, end = 16.dp, top = 12.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}
