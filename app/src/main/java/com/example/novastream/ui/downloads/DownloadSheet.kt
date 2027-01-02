package com.example.novastream.ui.downloads

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.novastream.NovaApp
import com.example.novastream.R
import com.example.novastream.download.AnalyzedFile
import com.example.novastream.download.AuthorizedDownload
import com.example.novastream.download.DownloadMeta
import com.example.novastream.download.DownloadRequest
import com.example.novastream.download.FileKind
import com.example.novastream.download.HlsJobs
import com.example.novastream.download.HlsUnsupported
import com.example.novastream.download.SAVE_SUBFOLDER
import com.example.novastream.download.SaveFolder
import com.example.novastream.download.defaultSelection
import com.example.novastream.download.downloadFileName
import com.example.novastream.download.downloadHeaders
import com.example.novastream.download.formatEta
import com.example.novastream.download.isHlsPlaylist
import com.example.novastream.download.rowLabel
import com.example.novastream.download.sectionOrder
import com.example.novastream.download.shouldAddQualityToName
import java.io.File
import kotlinx.coroutines.launch

/**
 * Feuille de choix de qualité du navigateur. Elle s'ouvre tout de suite avec le titre et la miniature, montre un
 * chargement le temps que le serveur réponde (environ une seconde), puis liste les versions disponibles : sons, vidéos
 * (de la plus basse à la plus haute qualité), images et autres fichiers, chacune avec sa taille. Un appui sur
 * « Télécharger » lance le fichier choisi et ouvre « Mes fichiers » ; rien ne part avant.
 *
 * [onOpenDownloads] : ouvre « Mes fichiers » une fois le téléchargement lancé.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadSheet(flow: DownloadFlow, onOpenDownloads: () -> Unit) {
    val state = flow.state
    if (state !is DownloadSheetState.Hidden) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = flow::dismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            // Un seul appel à DownloadBody : en passant de « chargement » à « prêt », la feuille reste telle quelle.
            val request = when (state) {
                is DownloadSheetState.Analyzing -> state.request
                is DownloadSheetState.Ready -> state.request
                else -> null
            }
            if (request != null) {
                DownloadBody(flow, request, (state as? DownloadSheetState.Ready)?.files, onOpenDownloads)
            } else if (state is DownloadSheetState.Message) {
                MessageBody(state.text, report = flow.report, onClose = flow::dismiss)
            }
        }
    }
}

@Composable
private fun MessageBody(@StringRes text: Int, report: String, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        CopyReportButton(report)
        OutlinedButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CopyReportButton(report: String) {
    val clipboard = LocalClipboardManager.current
    TextButton(onClick = { clipboard.setText(AnnotatedString(report)) }) {
        Text(stringResource(R.string.download_copy_report))
    }
}

@Composable
private fun DownloadBody(
    flow: DownloadFlow,
    request: DownloadRequest,
    files: List<AnalyzedFile>?,
    onOpenDownloads: () -> Unit
) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as NovaApp).container }
    val store = container.downloadMeta

    // Nom proposé par la page ; « Renommer » le change (il devient le nom du fichier enregistré).
    var title by remember(request) { mutableStateOf(request.title) }
    var selectedUrl by remember(files) { mutableStateOf<String?>(null) }
    val chosen = files?.firstOrNull { it.url == selectedUrl } ?: files?.let { defaultSelection(it) }
    var folder by remember(chosen?.kind) { mutableStateOf(store.folderFor(chosen?.kind ?: FileKind.OTHER)) }
    var renaming by remember { mutableStateOf(false) }
    var pickingFolder by remember { mutableStateOf(false) }

    val toast: (Int) -> Unit = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
    val scope = rememberCoroutineScope()

    // Vidéo diffusée en morceaux (HLS) : NovaStream assemble lui-même les morceaux ; flux protégé, direct ou à son séparé : message clair.
    fun enqueueStream(file: AnalyzedFile, name: String) {
        val params = HlsJobs.Params(
            playlistUrl = file.url,
            pageUrl = request.pageUrl,
            userAgent = flow.userAgent,
            fileName = name,
            folder = folder,
            cookieFor = { address -> CookieManager.getInstance().getCookie(address) }
        )
        scope.launch {
            when (val prepared = HlsJobs.prepare(params)) {
                is HlsJobs.Preparation.Ready -> {
                    val id = HlsJobs.enqueue(context, params, prepared.plan)
                    store.setFolder(file.kind, folder)
                    store.put(
                        DownloadMeta(
                            id = id,
                            title = title.trim().ifBlank { request.title },
                            kind = file.kind,
                            quality = file.quality,
                            posterUrl = request.posterUrl.orEmpty(),
                            pageUrl = request.pageUrl,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    flow.dismiss()
                    onOpenDownloads()
                }
                is HlsJobs.Preparation.Unsupported -> toast(
                    when (prepared.reason) {
                        HlsUnsupported.ENCRYPTED -> R.string.hls_unsupported_encrypted
                        HlsUnsupported.LIVE -> R.string.hls_unsupported_live
                        HlsUnsupported.SEPARATE_AUDIO -> R.string.hls_unsupported_separate_audio
                        else -> R.string.hls_unsupported_other
                    }
                )
                HlsJobs.Preparation.Unreachable -> toast(R.string.hls_unreachable)
            }
        }
    }

    fun enqueueMerge(file: AnalyzedFile, audioUrl: String, name: String) {
        val params = HlsJobs.Params(
            playlistUrl = file.url,
            pageUrl = request.pageUrl,
            userAgent = flow.userAgent,
            fileName = name,
            folder = folder,
            cookieFor = { address -> CookieManager.getInstance().getCookie(address) }
        )
        val id = HlsJobs.enqueueMerge(context, params, audioUrl)
        store.setFolder(file.kind, folder)
        store.put(
            DownloadMeta(
                id = id,
                title = title.trim().ifBlank { request.title },
                kind = file.kind,
                quality = file.quality,
                posterUrl = request.posterUrl.orEmpty(),
                pageUrl = request.pageUrl,
                createdAt = System.currentTimeMillis()
            )
        )
        flow.dismiss()
        onOpenDownloads()
    }

    fun enqueueNow(file: AnalyzedFile) {
        val list = files ?: return
        val name = downloadFileName(title, file.quality, file.extension, shouldAddQualityToName(list, file))
        val audioUrl = file.audioUrl
        if (audioUrl != null) {
            enqueueMerge(file, audioUrl, name)
            return
        }
        if (isHlsPlaylist(file.mimeType, file.url)) {
            enqueueStream(file, name)
            return
        }
        val cookie = CookieManager.getInstance().getCookie(file.url)
        val prepared = AuthorizedDownload.Prepared(
            uri = Uri.parse(file.url),
            fileName = name,
            mimeType = file.mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" },
            headers = downloadHeaders(request.pageUrl, file.url, flow.userAgent, cookie),
            folder = folder
        )
        // Menu Notifications : avancement puis fin du téléchargement, ou seulement la fin.
        val showProgress = container.preferences.downloadProgressNotification.value
        when (val outcome = AuthorizedDownload.enqueue(context, prepared, showProgress)) {
            is AuthorizedDownload.Outcome.Queued -> {
                store.setFolder(file.kind, folder)
                store.put(
                    DownloadMeta(
                        id = outcome.downloadId,
                        title = title.trim().ifBlank { request.title },
                        kind = file.kind,
                        quality = file.quality,
                        posterUrl = request.posterUrl.orEmpty(),
                        pageUrl = request.pageUrl,
                        createdAt = System.currentTimeMillis()
                    )
                )
                flow.dismiss()
                onOpenDownloads()
            }
            AuthorizedDownload.Outcome.PermissionDenied -> toast(R.string.download_permission_denied)
            AuthorizedDownload.Outcome.Failed -> toast(R.string.download_failed)
        }
    }

    // Android 9 et inférieur : autorisation d'écriture demandée au moment du téléchargement.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val file = chosen
        if (granted && file != null) enqueueNow(file) else toast(R.string.download_permission_denied)
    }
    val onStart: () -> Unit = {
        val file = chosen
        if (file != null) {
            if (AuthorizedDownload.needsLegacyStoragePermission(context)) {
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                enqueueNow(file)
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Poster(
                url = request.posterUrl,
                kind = chosen?.kind ?: request.sources.firstOrNull()?.kind ?: FileKind.OTHER,
                durationSeconds = request.durationSeconds
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = { renaming = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.download_sheet_rename))
                }
            }
        }

        val folderPath = remember(folder) { folderDisplayPath(folder) }
        val freeSpace = remember { freeSpaceText(context) }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.download_sheet_path, folderPath),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (freeSpace != null) {
                    Text(
                        stringResource(R.string.download_sheet_free_space, freeSpace),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // « Modifier » seulement s'il y a un vrai choix : dès Android 10 Téléchargements est le seul dossier accepté.
            if (chosen != null && SaveFolder.optionsFor(chosen.kind, Build.VERSION.SDK_INT).size > 1) {
                TextButton(onClick = { pickingFolder = true }) { Text(stringResource(R.string.download_sheet_change)) }
            }
        }

        CopyReportButton(flow.report)

        HorizontalDivider(Modifier.padding(top = 4.dp))

        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (files == null) {
                AnalyzingRows()
            } else {
                val groups = files.groupBy { sectionOrder(it.kind) }
                for ((section, group) in groups) {
                    SectionTitle(stringResource(sectionTitle(section)))
                    for (file in group) {
                        FileRow(file = file, selected = file.url == chosen?.url, onSelect = { selectedUrl = file.url })
                    }
                }
            }
        }

        Button(
            onClick = onStart,
            enabled = chosen != null,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(52.dp),
            shape = RoundedCornerShape(26.dp)
        ) {
            Text(
                stringResource(R.string.download_sheet_start),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (renaming) {
        var draft by remember { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(stringResource(R.string.download_sheet_rename_title)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_TITLE_CHARS) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.download_sheet_rename_hint)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = draft.trim()
                        if (clean.isNotEmpty()) title = clean
                        renaming = false
                    }
                ) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (pickingFolder && chosen != null) {
        val options = SaveFolder.optionsFor(chosen.kind, Build.VERSION.SDK_INT)
        AlertDialog(
            onDismissRequest = { pickingFolder = false },
            title = { Text(stringResource(R.string.download_sheet_folder_title)) },
            text = {
                Column {
                    for (option in options) {
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(
                                    selected = option == folder,
                                    onClick = {
                                        folder = option
                                        pickingFolder = false
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = option == folder, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(stringResource(folderName(option)), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    folderDisplayPath(option),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingFolder = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

@Composable
private fun Poster(url: String?, kind: FileKind, durationSeconds: Long) {
    Box(
        Modifier.width(120.dp).height(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        // L'icône du type de fichier est dessous : elle reste visible tant que l'image n'est pas là (ou si elle échoue).
        Icon(
            kindIcon(kind),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (durationSeconds > 0L) {
            Text(
                formatEta(durationSeconds),
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun FileRow(file: AnalyzedFile, selected: Boolean, onSelect: () -> Unit) {
    val context = LocalContext.current
    val label = rowLabel(file).ifBlank { stringResource(R.string.download_file_generic) }
    val size = if (file.sizeBytes > 0L) {
        Formatter.formatShortFileSize(context, file.sizeBytes)
    } else {
        stringResource(R.string.download_size_unknown)
    }
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        Text(size, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Lignes grises qui clignotent doucement pendant que le serveur répond. */
@Composable
private fun AnalyzingRows() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 800), repeatMode = RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.download_analyzing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        repeat(3) {
            Box(
                Modifier.fillMaxWidth().height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha))
            )
        }
    }
}

private const val MAX_TITLE_CHARS = 120

internal fun kindIcon(kind: FileKind): ImageVector = when (kind) {
    FileKind.VIDEO -> Icons.Outlined.Movie
    FileKind.AUDIO -> Icons.Outlined.MusicNote
    FileKind.IMAGE -> Icons.Outlined.Image
    FileKind.DOCUMENT -> Icons.Outlined.Description
    FileKind.ARCHIVE, FileKind.APP, FileKind.OTHER -> Icons.Outlined.Download
}

@StringRes
private fun sectionTitle(section: Int): Int = when (section) {
    0 -> R.string.download_section_music
    1 -> R.string.download_section_videos
    2 -> R.string.download_section_images
    else -> R.string.download_section_files
}

@StringRes
private fun folderName(folder: SaveFolder): Int = when (folder) {
    SaveFolder.DOWNLOADS -> R.string.download_folder_downloads
    SaveFolder.MOVIES -> R.string.download_folder_movies
    SaveFolder.MUSIC -> R.string.download_folder_music
    SaveFolder.PICTURES -> R.string.download_folder_pictures
    SaveFolder.DOCUMENTS -> R.string.download_folder_documents
}

/** Chemin complet du dossier d'enregistrement, tel que le montre le gestionnaire de fichiers du téléphone. */
@Suppress("DEPRECATION")
private fun folderDisplayPath(folder: SaveFolder): String =
    File(Environment.getExternalStoragePublicDirectory(folder.publicDir), SAVE_SUBFOLDER).path + "/"

/** Place libre dans le stockage du téléphone (« 11,2 Go »), ou null si elle ne peut pas être lue. */
@Suppress("DEPRECATION")
private fun freeSpaceText(context: Context): String? = try {
    val directory = context.getExternalFilesDir(null) ?: Environment.getExternalStorageDirectory()
    Formatter.formatShortFileSize(context, StatFs(directory.path).availableBytes)
} catch (failure: Exception) {
    null
}
