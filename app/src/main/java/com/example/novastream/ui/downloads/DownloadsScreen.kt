package com.example.novastream.ui.downloads

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.data.SavedMediaStore
import com.example.novastream.download.DownloadEntry
import com.example.novastream.download.DownloadState
import com.example.novastream.download.DownloadsRepository
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ImagePreviewDialog
import com.example.novastream.ui.common.NovaChip
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.VideoFrameThumbnail
import com.example.novastream.ui.library.LibraryScreen
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.youtube.YouTubeVideo
import java.io.File

/** Une ligne de l'onglet « Enregistrés » : un téléchargement terminé ou un statut WhatsApp enregistré. */
private data class SavedRow(
    val key: String,
    val title: String,
    val mimeType: String?,
    val timestamp: Long,
    /** Numéro du téléchargement (DownloadManager) ; null pour un statut WhatsApp. */
    val downloadId: Long?,
    /** Adresse du fichier d'un statut enregistré ; null pour un téléchargement (elle se demande à l'ouverture). */
    val uri: String?
)

/**
 * Onglets de « Mes dossiers ». [DOWNLOADS_TAB_AUTO] : aucun onglet choisi, « En cours » s'ouvre s'il y a des
 * téléchargements, sinon « Enregistrés ». L'onglet choisi est tenu par l'écran parent, pour que les entrées
 * « Enregistrés » et « Téléchargements » du menu latéral puissent ouvrir chacune le bon onglet.
 */
const val DOWNLOADS_TAB_AUTO = -1
const val DOWNLOADS_TAB_ACTIVE = 0
const val DOWNLOADS_TAB_SAVED = 1
const val DOWNLOADS_TAB_VIDEOS = 2

/**
 * « Mes dossiers » : l'écran unique que l'onglet du bas et l'icône Téléchargements de l'accueil ouvrent tous les deux.
 * Trois onglets : « En cours » (téléchargements, avec avancement), « Enregistrés » (fichiers terminés et statuts
 * WhatsApp) et « Mes vidéos » (vidéos YouTube enregistrées, vidéos du téléphone, lien direct).
 * Un fichier vidéo ou audio se lit dans NovaStream, une image s'affiche en grand, le reste s'ouvre avec une autre
 * application.
 *
 * Les vidéos YouTube ne se téléchargent pas ici : les règles de YouTube l'interdisent.
 */
@Composable
fun DownloadsScreen(
    repository: DownloadsRepository,
    savedMedia: SavedMediaStore,
    library: LibraryViewModel,
    onPlay: (uri: String, title: String) -> Unit,
    onOpenVideo: (video: YouTubeVideo, pool: List<YouTubeVideo>) -> Unit,
    onPlayLocal: (LocalVideoEntity) -> Unit,
    onPlayDirectLink: (String) -> Unit,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val entriesFlow = remember(repository) { repository.entries() }
    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val statuses by savedMedia.items.collectAsStateWithLifecycle()

    var preview by remember { mutableStateOf<Uri?>(null) }
    var toDelete by remember { mutableStateOf<SavedRow?>(null) }

    val activeRows = remember(entries) { entries.filter { it.state != DownloadState.COMPLETED } }
    // Tant que personne n'a choisi d'onglet : « En cours » s'il y a des téléchargements, sinon « Enregistrés ».
    val tab = if (selectedTab != DOWNLOADS_TAB_AUTO) selectedTab
    else if (activeRows.isNotEmpty()) DOWNLOADS_TAB_ACTIVE else DOWNLOADS_TAB_SAVED
    val savedRows = remember(entries, statuses) {
        val files = entries.filter { it.state == DownloadState.COMPLETED }
            .map { SavedRow("d${it.id}", it.title, it.mimeType, it.modifiedAt, it.id, null) }
        val saved = statuses.map { SavedRow("s${it.uri}", it.name, it.mimeType, it.savedAt, null, it.uri) }
        (files + saved).sortedByDescending { it.timestamp }
    }

    fun toast(message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun open(row: SavedRow) {
        val uri = row.uri?.let { Uri.parse(it) } ?: row.downloadId?.let { repository.uriFor(it) }
        if (uri == null || !fileExists(context, uri)) {
            toast(R.string.downloads_file_missing)
            if (row.uri != null) savedMedia.remove(row.uri)
            return
        }
        val mime = row.mimeType?.takeIf { it.isNotBlank() } ?: context.contentResolver.getType(uri).orEmpty()
        when {
            mime.startsWith("video/") || mime.startsWith("audio/") -> onPlay(uri.toString(), row.title)
            mime.startsWith("image/") -> preview = uri
            else -> openWithOtherApp(context, uri, mime)
        }
    }

    fun delete(row: SavedRow) {
        val downloadId = row.downloadId
        val uri = row.uri
        if (downloadId != null) {
            repository.remove(downloadId)
        } else if (uri != null) {
            deleteSavedFile(context, uri)
            savedMedia.remove(uri)
        }
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.library_title), onMenu = onOpenMenu)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NovaChip(
                label = if (activeRows.isEmpty()) stringResource(R.string.downloads_tab_active)
                else stringResource(R.string.downloads_tab_active_count, activeRows.size),
                onClick = { onSelectTab(DOWNLOADS_TAB_ACTIVE) },
                selected = tab == DOWNLOADS_TAB_ACTIVE
            )
            NovaChip(
                label = stringResource(R.string.downloads_tab_saved),
                onClick = { onSelectTab(DOWNLOADS_TAB_SAVED) },
                selected = tab == DOWNLOADS_TAB_SAVED
            )
            NovaChip(
                label = stringResource(R.string.downloads_tab_videos),
                onClick = { onSelectTab(DOWNLOADS_TAB_VIDEOS) },
                selected = tab == DOWNLOADS_TAB_VIDEOS
            )
        }

        if (tab == DOWNLOADS_TAB_VIDEOS) {
            LibraryScreen(
                viewModel = library,
                onOpenVideo = onOpenVideo,
                onPlayLocal = onPlayLocal,
                onPlayDirectLink = onPlayDirectLink,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tab == DOWNLOADS_TAB_ACTIVE) {
                    if (activeRows.isEmpty()) {
                        item(key = "empty_active") {
                            EmptyState(
                                icon = Icons.Outlined.Download,
                                title = stringResource(R.string.downloads_active_empty_title),
                                message = stringResource(R.string.downloads_active_empty_message)
                            )
                        }
                    }
                    items(activeRows, key = { "a${it.id}" }) { entry ->
                        ActiveRow(
                            entry = entry,
                            onCancel = { repository.remove(entry.id) }
                        )
                    }
                } else {
                    if (savedRows.isEmpty()) {
                        item(key = "empty_saved") {
                            EmptyState(
                                icon = Icons.Outlined.Folder,
                                title = stringResource(R.string.downloads_saved_empty_title),
                                message = stringResource(R.string.downloads_saved_empty_message)
                            )
                        }
                    }
                    items(savedRows, key = { it.key }) { row ->
                        SavedFileRow(
                            row = row,
                            repository = repository,
                            onOpen = { open(row) },
                            onDelete = { toDelete = row }
                        )
                    }
                }
                item(key = "youtube_note") {
                    Text(
                        stringResource(R.string.downloads_youtube_note),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    preview?.let { uri -> ImagePreviewDialog(uri = uri, onDismiss = { preview = null }) }

    toDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.downloads_delete_title)) },
            text = { Text(stringResource(R.string.downloads_delete_message, row.title)) },
            confirmButton = {
                TextButton(onClick = {
                    delete(row)
                    toDelete = null
                }) { Text(stringResource(R.string.downloads_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

/** Un téléchargement en attente, en cours, en pause ou échoué. */
@Composable
private fun ActiveRow(entry: DownloadEntry, onCancel: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.title.ifBlank { stringResource(R.string.downloads_untitled) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            if (entry.state != DownloadState.FAILED) {
                val progress = entry.progress
                if (progress != null && entry.state == DownloadState.RUNNING) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(4.dp))
            }
            val status = when (entry.state) {
                DownloadState.PENDING -> stringResource(R.string.downloads_state_pending)
                DownloadState.PAUSED -> stringResource(R.string.downloads_state_paused)
                DownloadState.FAILED -> stringResource(R.string.downloads_state_failed)
                else -> if (entry.totalBytes > 0L) {
                    stringResource(
                        R.string.downloads_state_progress,
                        Formatter.formatShortFileSize(context, entry.bytes),
                        Formatter.formatShortFileSize(context, entry.totalBytes)
                    )
                } else {
                    Formatter.formatShortFileSize(context, entry.bytes)
                }
            }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.state == DownloadState.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onCancel) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = stringResource(R.string.downloads_cancel),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Un fichier terminé : aperçu, nom, appui pour l'ouvrir, corbeille pour le supprimer. */
@Composable
private fun SavedFileRow(
    row: SavedRow,
    repository: DownloadsRepository,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val mime = row.mimeType.orEmpty()
    // L'adresse d'un téléchargement se demande au gestionnaire de téléchargements (requête locale, très rapide).
    val uri = remember(row.key) {
        row.uri?.let { Uri.parse(it) } ?: row.downloadId?.let { repository.uriFor(it) }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen).padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                uri != null && mime.startsWith("image/") -> AsyncImage(
                    model = uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                uri != null && mime.startsWith("video/") -> {
                    VideoFrameThumbnail(uri, Modifier.fillMaxSize())
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                }
                mime.startsWith("audio/") -> Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> Icon(
                    Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.title.ifBlank { stringResource(R.string.downloads_untitled) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val size = remember(row.key) { fileSize(context, uri) }
            if (size > 0L) {
                Text(
                    Formatter.formatShortFileSize(context, size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = stringResource(R.string.downloads_delete_confirm),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun fileExists(context: Context, uri: Uri): Boolean = try {
    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
} catch (e: Exception) {
    false
}

private fun fileSize(context: Context, uri: Uri?): Long {
    if (uri == null) return 0L
    return try {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
    } catch (e: Exception) {
        0L
    }
}

private fun openWithOtherApp(context: Context, uri: Uri, mime: String) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime.ifBlank { "*/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.error_cannot_open, Toast.LENGTH_LONG).show()
    }
}

/** Supprime un fichier enregistré dans la galerie (MediaStore) ou, sur Android 9 et inférieur, un simple fichier. */
private fun deleteSavedFile(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    try {
        if (uri.scheme == "file") {
            uri.path?.let { File(it).delete() }
        } else {
            context.contentResolver.delete(uri, null, null)
        }
    } catch (e: Exception) {
        // Le fichier n'existe plus ou n'est plus à nous : la ligne disparaît quand même de la liste.
    }
}
