package com.example.novastream.ui.whatsapp

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.data.SavedMediaStore
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ImagePreviewDialog
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.VideoFrameThumbnail
import com.example.novastream.whatsapp.StatusFile
import com.example.novastream.whatsapp.StatusFolderStore
import com.example.novastream.whatsapp.StatusFolders
import com.example.novastream.whatsapp.StatusSaver
import com.example.novastream.whatsapp.WhatsAppApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Où en est la lecture du dossier des statuts. */
private sealed interface StatusList {
    data object Loading : StatusList

    /** Le système n'autorise plus (ou pas encore) NovaStream à lire ce dossier. */
    data object Inaccessible : StatusList

    data class Ready(val files: List<StatusFile>) : StatusList
}

/**
 * Enregistrement des statuts WhatsApp déjà regardés. NovaStream n'a aucun lien avec le compte WhatsApp : l'utilisateur
 * autorise lui-même, avec le sélecteur de dossiers d'Android, la lecture du seul dossier « .Statuses » où WhatsApp
 * garde les statuts vus ; un appui sur le bouton de téléchargement copie le statut dans la galerie.
 */
@Composable
fun StatusScreen(
    savedMedia: SavedMediaStore,
    folderStore: StatusFolderStore,
    onPlay: (uri: String, title: String) -> Unit,
    onOpenDownloads: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedItems by savedMedia.items.collectAsStateWithLifecycle()
    val savedSources = remember(savedItems) { savedItems.mapTo(HashSet()) { it.source } }

    var treeUri by remember { mutableStateOf(folderStore.read()) }
    var list by remember { mutableStateOf<StatusList>(StatusList.Loading) }
    var reload by remember { mutableIntStateOf(0) }
    var wrongFolder by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Uri?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pendingSave by remember { mutableStateOf<StatusFile?>(null) }

    fun toast(message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // De nouveaux statuts ont pu arriver pendant qu'on était dans WhatsApp : on relit le dossier à chaque retour.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reload++ }

    val tree = treeUri
    LaunchedEffect(tree, reload) {
        if (tree != null) {
            val files = withContext(Dispatchers.IO) { StatusFolders.list(context, tree) }
            list = if (files == null) StatusList.Inaccessible else StatusList.Ready(files)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { chosen ->
        if (chosen != null) {
            if (StatusFolders.isStatusesTree(chosen)) {
                try {
                    context.contentResolver.takePersistableUriPermission(chosen, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: SecurityException) {
                    // L'accès reste valable jusqu'à la fermeture de l'app ; il sera redemandé ensuite.
                }
                folderStore.write(chosen)
                wrongFolder = false
                list = StatusList.Loading
                treeUri = chosen
            } else {
                wrongFolder = true
            }
        }
    }

    fun runSave(file: StatusFile) {
        scope.launch {
            when (StatusSaver.save(context, file, savedMedia)) {
                is StatusSaver.Result.Saved -> toast(R.string.whatsapp_saved)
                is StatusSaver.Result.AlreadySaved -> toast(R.string.whatsapp_already_saved)
                is StatusSaver.Result.Failed -> toast(R.string.whatsapp_save_failed)
            }
        }
    }

    // Android 9 et moins : l'écriture dans le stockage se demande avant le premier enregistrement.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val file = pendingSave
        pendingSave = null
        if (!granted) {
            toast(R.string.whatsapp_permission_denied)
        } else if (file != null) {
            runSave(file)
        }
    }

    fun save(file: StatusFile) {
        if (StatusSaver.needsLegacyPermission(context)) {
            pendingSave = file
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            runSave(file)
        }
    }

    fun openWhatsApp() {
        if (!StatusFolders.openWhatsApp(context)) toast(R.string.whatsapp_not_installed)
    }

    fun changeFolder() {
        folderStore.clear(context)
        list = StatusList.Loading
        wrongFolder = false
        treeUri = null
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.whatsapp_title), onBack = onBack)

        if (tree == null) {
            SetupContent(
                wrongFolder = wrongFolder,
                onChoose = { app -> folderPicker.launch(StatusFolders.initialUri(app)) },
                onOpenWhatsApp = { openWhatsApp() }
            )
        } else {
            val current = list
            val files = (current as? StatusList.Ready)?.files.orEmpty()
            val images = remember(files) { files.filter { it.isImage } }
            val videos = remember(files) { files.filter { it.isVideo } }
            val shown = if (tab == 0) images else videos

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "tabs", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            label = { Text(stringResource(R.string.whatsapp_tab_images, images.size)) }
                        )
                        FilterChip(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            label = { Text(stringResource(R.string.whatsapp_tab_videos, videos.size)) }
                        )
                    }
                }

                when {
                    current is StatusList.Loading -> item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    current is StatusList.Inaccessible -> item(key = "inaccessible", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = stringResource(R.string.whatsapp_inaccessible_title),
                            message = stringResource(R.string.whatsapp_inaccessible_message)
                        ) {
                            Button(onClick = { changeFolder() }) {
                                Text(stringResource(R.string.whatsapp_choose_again))
                            }
                        }
                    }

                    shown.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            icon = Icons.Outlined.Folder,
                            title = stringResource(R.string.whatsapp_empty_title),
                            message = stringResource(R.string.whatsapp_empty_message)
                        ) {
                            OutlinedButton(onClick = { openWhatsApp() }) {
                                Text(stringResource(R.string.whatsapp_open_app))
                            }
                        }
                    }

                    else -> items(shown, key = { it.uri.toString() }) { file ->
                        StatusCell(
                            file = file,
                            saved = file.name in savedSources,
                            onOpen = {
                                if (file.isVideo) onPlay(file.uri.toString(), file.name) else preview = file.uri
                            },
                            onSave = { save(file) }
                        )
                    }
                }

                item(key = "footer", span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TextButton(onClick = { reload++ }) { Text(stringResource(R.string.whatsapp_refresh)) }
                        TextButton(onClick = { openWhatsApp() }) { Text(stringResource(R.string.whatsapp_open_app)) }
                        TextButton(onClick = onOpenDownloads) { Text(stringResource(R.string.whatsapp_see_saved)) }
                        TextButton(onClick = { changeFolder() }) { Text(stringResource(R.string.whatsapp_change_folder)) }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.whatsapp_disclaimer),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    preview?.let { uri -> ImagePreviewDialog(uri = uri, onDismiss = { preview = null }) }
}

/** Première utilisation : expliquer, puis ouvrir le sélecteur de dossiers d'Android directement sur « .Statuses ». */
@Composable
private fun SetupContent(
    wrongFolder: Boolean,
    onChoose: (WhatsAppApp) -> Unit,
    onOpenWhatsApp: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.whatsapp_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.whatsapp_setup_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                stringResource(R.string.whatsapp_step_1),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.whatsapp_step_2),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.whatsapp_step_3),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (wrongFolder) {
            Text(
                stringResource(R.string.whatsapp_wrong_folder),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        Button(onClick = { onChoose(WhatsAppApp.STANDARD) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.whatsapp_choose_standard))
        }
        OutlinedButton(onClick = { onChoose(WhatsAppApp.BUSINESS) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.whatsapp_choose_business))
        }
        TextButton(onClick = onOpenWhatsApp, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.whatsapp_open_app))
        }
        Text(
            stringResource(R.string.whatsapp_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Un statut : aperçu (image, ou première image de la vidéo), appui pour le voir, bouton pour l'enregistrer. */
@Composable
private fun StatusCell(
    file: StatusFile,
    saved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit
) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpen)
    ) {
        if (file.isVideo) {
            VideoFrameThumbnail(file.uri, Modifier.fillMaxSize())
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(36.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)).padding(4.dp)
            )
        } else {
            AsyncImage(
                model = file.uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(6.dp).size(36.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(enabled = !saved, onClick = onSave),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (saved) Icons.Filled.Check else Icons.Outlined.Download,
                contentDescription = stringResource(
                    if (saved) R.string.whatsapp_saved_marker else R.string.whatsapp_save
                ),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
