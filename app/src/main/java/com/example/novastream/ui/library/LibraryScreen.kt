package com.example.novastream.ui.library

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.NovaApp
import com.example.novastream.R
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.download.AuthorizedDownload
import com.example.novastream.ui.common.ChannelAvatar
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.NovaChip
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.theme.FavoriteColor
import com.example.novastream.util.isHttpsUrl
import com.example.novastream.util.resumeLabel
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.displayThumbnail
import com.example.novastream.youtube.youTubePlaceholder
import com.example.novastream.youtube.youTubeThumbnail
import kotlinx.coroutines.launch

private enum class LocalFilter(@StringRes val label: Int) {
    ALL(R.string.filter_all),
    FAVORITES(R.string.filter_favorites),
    HISTORY(R.string.filter_history)
}

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenVideo: (video: YouTubeVideo, pool: List<YouTubeVideo>) -> Unit,
    onPlayLocal: (LocalVideoEntity) -> Unit,
    onPlayDirectLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val local by viewModel.local.collectAsStateWithLifecycle()
    val details by viewModel.details.collectAsStateWithLifecycle()

    var filter by rememberSaveable { mutableStateOf(LocalFilter.ALL) }
    var linkText by rememberSaveable { mutableStateOf("") }
    var pendingDownload by remember { mutableStateOf<AuthorizedDownload.Prepared?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshDetails() }

    fun toast(@StringRes message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun startDownload(prepared: AuthorizedDownload.Prepared) {
        // Menu Notifications : avancement puis fin du téléchargement, ou seulement la fin.
        val showProgress = (context.applicationContext as NovaApp).container.preferences.downloadProgressNotification.value
        when (AuthorizedDownload.enqueue(context, prepared, showProgress)) {
            is AuthorizedDownload.Outcome.Queued -> {
                toast(R.string.download_queued)
                linkText = ""
            }
            AuthorizedDownload.Outcome.PermissionDenied -> toast(R.string.download_permission_denied)
            AuthorizedDownload.Outcome.Failed -> toast(R.string.download_failed)
        }
    }

    // Android 9 et inférieur : autorisation d'écriture demandée au moment du téléchargement.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val prepared = pendingDownload
        pendingDownload = null
        if (granted && prepared != null) startDownload(prepared) else toast(R.string.download_permission_denied)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val title = displayName(context, uri) ?: context.getString(R.string.local_video_default_title)
            viewModel.importLocal(uri, title)
        }
    }

    val visibleLocal = remember(local, filter) {
        when (filter) {
            LocalFilter.ALL -> local
            LocalFilter.FAVORITES -> local.filter { it.isFavorite }
            LocalFilter.HISTORY -> local.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Le titre « Mes dossiers » est celui de l'écran qui contient cet onglet (voir DownloadsScreen).
        item(key = "count") {
            Text(
                stringResource(R.string.library_count, saved.size + local.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (saved.isEmpty() && local.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Outlined.Folder,
                    title = stringResource(R.string.library_empty_title),
                    message = stringResource(R.string.library_empty_message)
                )
            }
        }

        if (saved.isNotEmpty()) {
            item(key = "saved_title") { SectionTitle(stringResource(R.string.library_saved_section)) }
            items(saved, key = { "saved_${it.videoId}" }) { entry ->
                SavedVideoRow(
                    videoId = entry.videoId,
                    video = details[entry.videoId],
                    // La vidéo s'ouvre dans le lecteur de NovaStream ; « À suivre » reprend les autres vidéos enregistrées.
                    onOpen = {
                        onOpenVideo(
                            details[entry.videoId] ?: youTubePlaceholder(entry.videoId),
                            saved.mapNotNull { details[it.videoId] }
                        )
                    },
                    onRemove = { viewModel.removeSaved(entry.videoId) }
                )
            }
        }

        item(key = "local_title") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.library_local_section))
                Button(
                    onClick = { picker.launch(arrayOf("video/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.library_import))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LocalFilter.entries.forEach { option ->
                        NovaChip(
                            label = stringResource(option.label),
                            onClick = { filter = option },
                            selected = filter == option
                        )
                    }
                }
            }
        }
        if (visibleLocal.isEmpty()) {
            item(key = "local_empty") {
                Text(
                    stringResource(R.string.library_local_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(visibleLocal, key = { "local_${it.uri}" }) { video ->
                LocalVideoRow(
                    video = video,
                    onOpen = { onPlayLocal(video) },
                    onToggleFavorite = { viewModel.toggleFavorite(video.uri) },
                    onDelete = { viewModel.deleteLocal(video.uri) }
                )
            }
        }

        item(key = "link_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.link_card_title))
                    Text(
                        stringResource(R.string.link_card_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.link_placeholder)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (isHttpsUrl(linkText)) onPlayDirectLink(linkText.trim()) else toast(R.string.link_invalid_https)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.link_play))
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val prepared = AuthorizedDownload.prepare(linkText)
                                    if (prepared == null) {
                                        toast(R.string.link_invalid_https)
                                    } else if (AuthorizedDownload.needsLegacyStoragePermission(context)) {
                                        pendingDownload = prepared
                                        permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    } else {
                                        startDownload(prepared)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.link_download))
                        }
                    }
                }
            }
        }

        item(key = "note") {
            Text(
                stringResource(R.string.library_storage_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SavedVideoRow(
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
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun LocalVideoRow(
    video: LocalVideoEntity,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val resume = resumeLabel(video.lastPositionMs, video.durationMs)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    if (resume != null) stringResource(R.string.local_resume_at, resume) else stringResource(R.string.local_video_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (video.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = FavoriteColor
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** Nom d'affichage d'un fichier choisi avec le sélecteur Android, ou null s'il est introuvable. */
private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()?.takeIf { it.isNotBlank() }
