package com.example.novastream.ui.downloads

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.download.ActiveItem
import com.example.novastream.download.ActiveStatus
import com.example.novastream.download.FileItem
import com.example.novastream.download.FileKind
import com.example.novastream.download.activeStatusOf
import com.example.novastream.download.fileDateText
import com.example.novastream.download.fileInfoLine
import com.example.novastream.download.formatEta
import com.example.novastream.download.privateId
import com.example.novastream.ui.common.VideoFrameThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Une entrée du menu à trois points d'une ligne. */
internal class RowAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/** Miniature d'un fichier : qualité en haut à gauche, durée en bas à droite ; l'icône du type reste visible si l'image manque. */
@Composable
internal fun FileThumb(
    kind: FileKind,
    uri: Uri?,
    posterUrl: String,
    quality: String,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    Box(
        modifier.size(width = 96.dp, height = 64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            kindIcon(kind),
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            uri != null && kind == FileKind.IMAGE -> AsyncImage(
                model = uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            uri != null && kind == FileKind.VIDEO -> VideoFrameThumbnail(uri, Modifier.fillMaxSize())
            posterUrl.isNotBlank() -> AsyncImage(
                model = posterUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        if (quality.isNotBlank()) Pill(quality, Modifier.align(Alignment.TopStart).padding(4.dp))
        if (durationMs > 0L) Pill(formatEta(durationMs / 1000L), Modifier.align(Alignment.BottomEnd).padding(4.dp))
    }
}

@Composable
private fun Pill(text: String, modifier: Modifier) {
    Text(
        text,
        modifier = modifier.background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1
    )
}

/** Le bouton à trois points d'une ligne et son menu. */
@Composable
internal fun RowMenuButton(actions: List<RowAction>) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.files_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (action in actions) {
                val color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(action.label, color = color) },
                    leadingIcon = { Icon(action.icon, contentDescription = null, tint = color) },
                    onClick = {
                        open = false
                        action.onClick()
                    }
                )
            }
        }
    }
}

/**
 * Un fichier terminé : miniature, nom, « taille | TYPE | date » et menu. Un appui l'ouvre ; un appui long démarre la
 * sélection. En sélection, une case remplace le menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileRow(
    item: FileItem,
    resolveUri: (FileItem) -> Uri?,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    actions: List<RowAction>
) {
    val context = LocalContext.current
    // L'adresse d'un téléchargement se demande au gestionnaire de téléchargements (requête locale, très rapide).
    val uri = remember(item.key) { resolveUri(item) }
    val size = remember(item.key, item.sizeBytes) { if (item.sizeBytes > 0L) item.sizeBytes else fileSize(context, uri) }
    val durationMs by produceState(0L, uri, item.kind) {
        value = if (uri != null && (item.kind == FileKind.VIDEO || item.kind == FileKind.AUDIO)) {
            withContext(Dispatchers.IO) { readDurationMs(context, uri) }
        } else {
            0L
        }
    }
    val sizeText = if (size > 0L) Formatter.formatShortFileSize(context, size) else ""
    val background = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileThumb(item.kind, uri, item.posterUrl, item.quality, durationMs)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title.ifBlank { stringResource(R.string.downloads_untitled) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    kindIcon(item.kind),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    fileInfoLine(sizeText, item.extension, item.modifiedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
        } else {
            RowMenuButton(actions)
        }
    }
}

/** Un téléchargement qui n'est pas terminé : avancement, vitesse et temps restant. */
@Composable
internal fun ActiveRow(item: ActiveItem, actions: List<RowAction>) {
    val context = LocalContext.current
    val status = activeStatusOf(item)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // « M4A » en coin de miniature pour un téléchargement « son seulement », sinon la qualité choisie.
        FileThumb(item.kind, null, item.posterUrl, item.badge, 0L)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title.ifBlank { stringResource(R.string.downloads_untitled) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (status != ActiveStatus.Failed) {
                Spacer(Modifier.height(2.dp))
                Text(
                    if (item.totalBytes > 0L) {
                        stringResource(
                            R.string.files_progress,
                            Formatter.formatShortFileSize(context, item.bytes),
                            Formatter.formatShortFileSize(context, item.totalBytes)
                        )
                    } else {
                        Formatter.formatShortFileSize(context, item.bytes)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                val progress = item.progress
                if (status is ActiveStatus.Running && progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(4.dp))
            }
            when (status) {
                ActiveStatus.Waiting -> StatusText(stringResource(R.string.downloads_state_pending))
                ActiveStatus.Paused -> StatusText(stringResource(R.string.downloads_state_paused))
                ActiveStatus.Failed -> StatusText(stringResource(R.string.downloads_state_failed), error = true)
                is ActiveStatus.Running -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (status.bytesPerSecond > 0L) {
                        StatusText(
                            stringResource(
                                R.string.files_speed,
                                Formatter.formatShortFileSize(context, status.bytesPerSecond)
                            )
                        )
                    }
                    status.etaSeconds?.let { StatusText(stringResource(R.string.files_eta, formatEta(it))) }
                }
            }
        }
        RowMenuButton(actions)
    }
}

@Composable
private fun StatusText(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Fiche d'un fichier : nom, type, taille, date, qualité, page d'origine et emplacement. */
@Composable
internal fun FileInfoDialog(item: FileItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uri = remember(item.key) { item.uri?.let(Uri::parse) }
    val size = remember(item.key, item.sizeBytes) { if (item.sizeBytes > 0L) item.sizeBytes else fileSize(context, uri) }
    val privateWhere = stringResource(R.string.files_info_private_where)
    val rows = buildList {
        add(stringResource(R.string.files_info_name) to item.title)
        val type = listOf(item.extension.uppercase(), item.mimeType).filter { it.isNotBlank() }.joinToString(" · ")
        if (type.isNotBlank()) add(stringResource(R.string.files_info_type) to type)
        if (size > 0L) add(stringResource(R.string.files_info_size) to Formatter.formatFileSize(context, size))
        val date = fileDateText(item.modifiedAt)
        if (date.isNotBlank()) add(stringResource(R.string.files_info_date) to date)
        if (item.quality.isNotBlank()) add(stringResource(R.string.files_info_quality) to item.quality)
        if (item.pageUrl.isNotBlank()) add(stringResource(R.string.files_info_source) to item.pageUrl)
        val where = if (item.privateId != null) privateWhere else item.path
        if (where.isNotBlank()) add(stringResource(R.string.files_info_path) to where)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.files_info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((label, value) in rows) {
                    Column {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )
}
