package com.example.novastream.ui.downloads

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.novastream.NovaApp
import com.example.novastream.R
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.data.SavedMediaStore
import com.example.novastream.download.ActiveItem
import com.example.novastream.download.AudioExtractor
import com.example.novastream.download.DownloadMeta
import com.example.novastream.download.DownloadMetaStore
import com.example.novastream.download.DownloadState
import com.example.novastream.download.DownloadsRepository
import com.example.novastream.download.FileFilter
import com.example.novastream.download.FileItem
import com.example.novastream.download.FileKind
import com.example.novastream.download.PrivateStore
import com.example.novastream.download.SortOrder
import com.example.novastream.download.SpeedTracker
import com.example.novastream.download.EXTRACT_SOURCE_PREFIX
import com.example.novastream.download.activeItemOf
import com.example.novastream.download.extractSourceKey
import com.example.novastream.download.fileItemOf
import com.example.novastream.download.matches
import com.example.novastream.download.pendingExtractions
import com.example.novastream.download.privateFileItemOf
import com.example.novastream.download.privateId
import com.example.novastream.download.savedStatusItemOf
import com.example.novastream.download.sortItems
import com.example.novastream.ui.common.CollapsingHeader
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ImagePreviewDialog
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.rememberCollapsingHeaderState
import com.example.novastream.ui.library.LibraryScreen
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.util.findActivity
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Onglets de « Mes dossiers », tels que les ouvre le reste de l'appli. [DOWNLOADS_TAB_AUTO] : aucun onglet choisi, c'est
 * « Téléchargements » qui s'ouvre. L'onglet choisi est tenu par l'écran parent, pour que les entrées « Enregistrés » et
 * « Téléchargements » du menu latéral puissent ouvrir chacune le bon onglet.
 */
const val DOWNLOADS_TAB_AUTO = -1

/** Téléchargements en cours, fichiers téléchargés et statuts WhatsApp enregistrés. */
const val DOWNLOADS_TAB_ACTIVE = 0
const val DOWNLOADS_TAB_SAVED = 0

/** Les vidéos YouTube enregistrées, les vidéos du téléphone et le lien direct (l'ancien écran « Mes vidéos »). */
const val DOWNLOADS_TAB_LIBRARY = 4

private const val TAB_DOWNLOADS = 0
private const val TAB_VIDEOS = 1
private const val TAB_MUSIC = 2
private const val TAB_PRIVATE = 3
private const val TAB_LIBRARY = DOWNLOADS_TAB_LIBRARY

/** Lignes montrées avant « Afficher plus » (en cours) et avant « Tous les fichiers » (terminés). */
private const val ACTIVE_PREVIEW = 3
private const val DONE_PREVIEW = 8

/** Sans nouvel octet pendant ce délai, un téléchargement est jugé bloqué : sa vitesse n'est plus affichée. */
private const val STALL_MS = 4_000L
private const val MAX_NAME_CHARS = 120

private class TabSpec(val label: String, val icon: ImageVector? = null)

/**
 * Une extraction du son en cours : le titre montré dans la fenêtre, le numéro du téléchargement « son seulement » dont elle
 * vient (null pour une extraction demandée sur une vidéo déjà là) et la tâche, pour pouvoir l'annuler.
 */
private class AudioJob(val title: String, val downloadId: Long?) {
    var job: Job? = null
}

/**
 * « Mes dossiers » : l'écran unique que l'onglet du bas et l'icône Téléchargements de l'accueil ouvrent tous les deux.
 *
 * - « Téléchargements » : les téléchargements en cours (avancement, vitesse, temps restant) puis les fichiers terminés
 *   et les statuts WhatsApp enregistrés. « Vidéos » et « Musique » filtrent les fichiers terminés.
 * - « Privé » : des fichiers cachés de la galerie, ouverts par le code, le schéma ou l'empreinte du téléphone.
 * - « Bibliothèque » : les vidéos YouTube enregistrées, les vidéos du téléphone et le lien direct.
 *
 * Un fichier vidéo ou audio se lit dans NovaStream, une image s'affiche en grand, le reste s'ouvre avec une autre
 * application. Les vidéos YouTube ne se téléchargent pas ici : les règles de YouTube l'interdisent.
 */
@Composable
fun DownloadsScreen(
    repository: DownloadsRepository,
    savedMedia: SavedMediaStore,
    downloadMeta: DownloadMetaStore,
    privateStore: PrivateStore,
    library: LibraryViewModel,
    onPlay: (uri: String, title: String) -> Unit,
    onOpenVideo: (video: YouTubeVideo, pool: List<YouTubeVideo>) -> Unit,
    onPlayLocal: (LocalVideoEntity) -> Unit,
    onPlayDirectLink: (String) -> Unit,
    onOpenPage: (String) -> Unit,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }

    val entriesFlow = remember(repository) { repository.entries() }
    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val statuses by savedMedia.items.collectAsStateWithLifecycle()
    val metaList by downloadMeta.items.collectAsStateWithLifecycle()
    val privateItems by privateStore.items.collectAsStateWithLifecycle()
    val unlocked by privateStore.unlocked.collectAsStateWithLifecycle()

    val tab = if (selectedTab in TAB_DOWNLOADS..TAB_LIBRARY) selectedTab else TAB_DOWNLOADS

    var sort by rememberSaveable { mutableStateOf(SortOrder.DATE) }
    var sortMenu by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf(emptySet<String>()) }
    var activeExpanded by remember { mutableStateOf(false) }
    var doneExpanded by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Uri?>(null) }
    var toDelete by remember { mutableStateOf(emptyList<FileItem>()) }
    var renaming by remember { mutableStateOf<FileItem?>(null) }
    var info by remember { mutableStateOf<FileItem?>(null) }
    var moving by remember { mutableStateOf<FileItem?>(null) }
    var extraction by remember { mutableStateOf<AudioJob?>(null) }
    // Android 9 et inférieur : la clé de la vidéo dont l'extraction attend l'autorisation d'écrire dans le stockage. Elle est
    // sauvegardée : si l'écran est recréé pendant que la fenêtre d'autorisation est ouverte, l'extraction repart quand même.
    var pendingExtractKey by rememberSaveable { mutableStateOf<String?>(null) }
    val afterStoragePermission = remember { arrayOfNulls<(FileItem) -> Unit>(1) }

    // --- Les listes -------------------------------------------------------------------------------------------------

    val metaById = remember(metaList) { metaList.associateBy { it.id } }

    // Vitesse : déduite des relevés successifs d'octets reçus. Sans nouvel octet pendant STALL_MS, elle retombe à zéro.
    val tracker = remember { SpeedTracker() }
    val speeds by produceState(emptyMap<Long, Long>(), entries) {
        val received = entries.filter { it.state == DownloadState.RUNNING }.associate { it.id to it.bytes }
        value = tracker.observe(received, System.currentTimeMillis())
        if (received.isNotEmpty()) {
            delay(STALL_MS)
            value = emptyMap()
        }
    }
    val activeItems = remember(entries, metaById, speeds) {
        entries.filter { it.state != DownloadState.COMPLETED }
            .map { activeItemOf(it, metaById[it.id], speeds[it.id] ?: 0L) }
    }
    val doneItems = remember(entries, metaById, statuses) {
        val files = entries.filter { it.state == DownloadState.COMPLETED }.map { fileItemOf(it, metaById[it.id]) }
        val saved = statuses.map { savedStatusItemOf(it.uri, it.name, it.mimeType, it.savedAt) }
        files + saved
    }
    val privateFileItems = remember(privateItems) {
        privateItems.map { privateFileItemOf(it, Uri.fromFile(privateStore.fileOf(it)).toString()) }
    }
    val listItems = remember(tab, doneItems, privateFileItems, sort) {
        when (tab) {
            TAB_PRIVATE -> sortItems(privateFileItems, sort)
            TAB_LIBRARY -> emptyList()
            else -> {
                val filter = when (tab) {
                    TAB_VIDEOS -> FileFilter.VIDEOS
                    TAB_MUSIC -> FileFilter.MUSIC
                    else -> FileFilter.ALL
                }
                sortItems(doneItems.filter { it.kind.matches(filter) }, sort)
            }
        }
    }
    val shown = if (tab == TAB_DOWNLOADS && !doneExpanded) listItems.take(DONE_PREVIEW) else listItems
    val selectedItems = remember(shown, selectedKeys) { shown.filter { it.key in selectedKeys } }

    // --- L'espace privé : code du téléphone ---------------------------------------------------------------------------

    val keyguard = remember { context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager }
    var deviceSecure by remember { mutableStateOf(keyguard?.isDeviceSecure == true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { deviceSecure = keyguard?.isDeviceSecure == true }
    var prompting by remember { mutableStateOf(false) }
    val unlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        prompting = false
        if (result.resultCode == Activity.RESULT_OK) privateStore.unlock()
    }
    val promptTitle = stringResource(R.string.files_private_prompt_title)
    val promptMessage = stringResource(R.string.files_private_prompt_message)
    fun askUnlock() {
        if (prompting) return
        val intent = keyguard?.createConfirmDeviceCredentialIntent(promptTitle, promptMessage) ?: return
        prompting = true
        unlockLauncher.launch(intent)
    }

    // Se referme en quittant l'onglet ; l'ouverture est proposée dès qu'on arrive sur l'onglet (ou qu'on y revient).
    LaunchedEffect(tab) {
        selecting = false
        selectedKeys = emptySet()
        if (tab != TAB_PRIVATE) privateStore.lock()
    }
    LaunchedEffect(tab, unlocked, deviceSecure) {
        if (tab == TAB_PRIVATE && !unlocked && deviceSecure) askUnlock()
    }
    // Se referme aussi en quittant l'écran, sauf pour lire un fichier privé : le retour du lecteur retrouve l'espace ouvert.
    val keepUnlocked = remember { BooleanArray(1) }
    DisposableEffect(privateStore) {
        onDispose {
            if (!keepUnlocked[0] && activity?.isChangingConfigurations != true) privateStore.lock()
        }
    }
    // Pas de capture d'écran ni d'aperçu dans les applications récentes tant que l'espace privé est ouvert (sans toucher
    // au réglage « Sécurité », qui bloque déjà les captures partout).
    val showingPrivate = tab == TAB_PRIVATE && unlocked
    DisposableEffect(showingPrivate) {
        val window = activity?.window
        if (showingPrivate) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            val alwaysSecure = (context.applicationContext as NovaApp).container.preferences.secureScreen.value
            if (showingPrivate && !alwaysSecure) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    BackHandler(enabled = selecting) {
        selecting = false
        selectedKeys = emptySet()
    }

    // --- Les gestes -------------------------------------------------------------------------------------------------

    fun toast(@StringRes message: Int) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun uriOf(item: FileItem): Uri? {
        val privateId = item.privateId
        if (privateId != null) {
            val entry = privateItems.firstOrNull { it.id == privateId } ?: return null
            return Uri.fromFile(privateStore.fileOf(entry))
        }
        item.uri?.let { return Uri.parse(it) }
        return item.downloadId?.let { repository.uriFor(it) }
    }

    /** L'adresse à prêter à une autre application : celle du fichier, ou celle du FileProvider pour un fichier privé. */
    fun lendableUri(item: FileItem, uri: Uri): Uri? =
        if (item.privateId != null) uri.path?.let { privateShareUri(context, File(it)) } else uri

    fun mimeOf(item: FileItem, uri: Uri): String =
        item.mimeType.ifBlank { context.contentResolver.getType(uri).orEmpty() }

    fun open(item: FileItem) {
        val uri = uriOf(item)
        if (uri == null || !fileExists(context, uri)) {
            toast(R.string.downloads_file_missing)
            // Un statut enregistré dont le fichier a disparu quitte la liste ; un téléchargement reste (la corbeille le retire).
            val saved = item.uri
            if (saved != null && item.privateId == null) savedMedia.remove(saved)
            return
        }
        when (item.kind) {
            FileKind.VIDEO, FileKind.AUDIO -> {
                if (item.privateId != null) keepUnlocked[0] = true
                onPlay(uri.toString(), item.title)
            }
            FileKind.IMAGE -> preview = uri
            else -> {
                val target = lendableUri(item, uri)
                if (target == null) toast(R.string.error_cannot_open) else openWithOtherApp(context, target, mimeOf(item, uri))
            }
        }
    }

    fun share(item: FileItem) {
        val uri = uriOf(item)
        if (uri == null || !fileExists(context, uri)) {
            toast(R.string.downloads_file_missing)
            return
        }
        val target = lendableUri(item, uri)
        if (target == null) toast(R.string.error_cannot_open) else shareFile(context, target, mimeOf(item, uri))
    }

    fun deleteItem(item: FileItem) {
        val privateId = item.privateId
        val downloadId = item.downloadId
        val savedUri = item.uri
        when {
            privateId != null -> privateStore.remove(privateId)
            downloadId != null -> {
                repository.remove(downloadId)
                downloadMeta.remove(downloadId)
            }
            savedUri != null -> {
                deleteSavedFile(context, savedUri)
                savedMedia.remove(savedUri)
            }
        }
    }

    fun renameItem(item: FileItem, newTitle: String) {
        val privateId = item.privateId
        val downloadId = item.downloadId
        when {
            privateId != null -> privateStore.rename(privateId, newTitle)
            downloadId != null -> if (downloadMeta.get(downloadId) != null) {
                downloadMeta.rename(downloadId, newTitle)
            } else {
                downloadMeta.put(
                    DownloadMeta(downloadId, newTitle, item.kind, item.quality, item.posterUrl, item.pageUrl, System.currentTimeMillis())
                )
            }
        }
    }

    // Copie dans l'espace privé d'abord ; l'original n'est supprimé qu'après une copie réussie.
    fun moveToPrivate(item: FileItem) {
        val uri = uriOf(item)
        if (uri == null || !fileExists(context, uri)) {
            toast(R.string.downloads_file_missing)
            return
        }
        scope.launch {
            val added = privateStore.add(uri, item.title, item.kind, mimeOf(item, uri), item.extension, item.quality)
            if (added == null) {
                toast(R.string.files_private_failed)
            } else {
                deleteItem(item)
                toast(R.string.files_private_moved)
            }
        }
    }

    fun restoreFromPrivate(item: FileItem) {
        val entry = privateItems.firstOrNull { it.id == item.privateId } ?: return
        scope.launch {
            val restored = privateStore.restore(entry)
            toast(if (restored) R.string.files_private_restored else R.string.files_private_restore_failed)
        }
    }

    // --- Extraction du son (M4A) ---------------------------------------------------------------------------------------

    // Android 9 et inférieur : écrire dans Musique demande l'autorisation de stockage, demandée ici au premier besoin.
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val waitingKey = pendingExtractKey
        pendingExtractKey = null
        if (!granted) {
            toast(R.string.download_permission_denied)
        } else {
            // Autorisation accordée : on relance l'extraction de la vidéo qui l'attendait (retrouvée par sa clé).
            doneItems.firstOrNull { it.key == waitingKey }?.let { waiting -> afterStoragePermission[0]?.invoke(waiting) }
        }
    }

    /** Remet la case « son seulement » à faux : la vidéo reste dans « Mes dossiers » comme un téléchargement ordinaire. */
    fun keepVideo(downloadId: Long) {
        downloadMeta.get(downloadId)?.let { downloadMeta.put(it.copy(extractAudio = false)) }
    }

    /**
     * Copie le son AAC de [uri] dans Musique/NovaStream (M4A). [downloadId] est le téléchargement « son seulement » d'où vient
     * la vidéo : elle est supprimée une fois le M4A enregistré, et gardée si l'extraction échoue ou est annulée.
     */
    fun extractAudio(uri: Uri, title: String, sourceKey: String, downloadId: Long?) {
        if (extraction != null) return
        val current = AudioJob(title, downloadId)
        extraction = current
        current.job = scope.launch {
            val outcome = try {
                // Le M4A est inscrit dans la liste dès qu'il est écrit (rappel « onSaved ») : même annulée au dernier moment,
                // l'extraction ne peut pas laisser un fichier que la liste ne connaît pas.
                AudioExtractor.extractToMusic(context, uri, title, sourceKey, onSaved = { media -> savedMedia.add(media) })
            } finally {
                // Seulement si c'est encore elle : après une annulation, une nouvelle extraction a pu démarrer entre-temps.
                if (extraction === current) extraction = null
            }
            when (outcome) {
                is AudioExtractor.Outcome.Saved -> {
                    if (downloadId != null) {
                        repository.remove(downloadId)
                        downloadMeta.remove(downloadId)
                    }
                    toast(R.string.audio_extract_done)
                }
                AudioExtractor.Outcome.NoAac -> {
                    if (downloadId != null) keepVideo(downloadId)
                    toast(R.string.audio_extract_no_aac)
                }
                AudioExtractor.Outcome.NeedsPermission -> {
                    if (downloadId != null) keepVideo(downloadId)
                    toast(R.string.download_permission_denied)
                }
                AudioExtractor.Outcome.Failed -> {
                    if (downloadId != null) keepVideo(downloadId)
                    toast(R.string.audio_extract_failed)
                }
            }
        }
    }

    /** L'action « Extraire le son (M4A) » d'une vidéo déjà dans « Mes dossiers » : la vidéo est conservée. */
    fun extractFromItem(item: FileItem) {
        val uri = uriOf(item)
        if (uri == null || !fileExists(context, uri)) {
            toast(R.string.downloads_file_missing)
            return
        }
        if (extraction != null) {
            toast(R.string.audio_extract_busy)
            return
        }
        if (AudioExtractor.needsLegacyPermission(context)) {
            pendingExtractKey = item.key
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        extractAudio(uri, item.title, EXTRACT_SOURCE_PREFIX + item.key, null)
    }
    afterStoragePermission[0] = { waiting -> extractFromItem(waiting) }

    fun cancelExtraction() {
        val current = extraction ?: return
        current.job?.cancel()
        extraction = null
        current.downloadId?.let { keepVideo(it) }
    }

    // Les téléchargements « son seulement » terminés : leur son est extrait dès que « Mes dossiers » est ouvert (une
    // extraction interrompue reprend à la prochaine ouverture). Un seul à la fois.
    val completedIds = remember(entries) {
        entries.filter { it.state == DownloadState.COMPLETED }.map { it.id }.toSet()
    }
    val nextExtraction = remember(metaList, completedIds) {
        pendingExtractions(metaList, completedIds).firstOrNull()
    }
    LaunchedEffect(nextExtraction?.id, extraction == null) {
        val meta = nextExtraction
        if (meta == null || extraction != null) return@LaunchedEffect
        if (savedMedia.isSaved(extractSourceKey(meta.id))) {
            // Le son était déjà enregistré (l'application s'est arrêtée avant le nettoyage) : il ne reste qu'à retirer la vidéo.
            repository.remove(meta.id)
            downloadMeta.remove(meta.id)
            return@LaunchedEffect
        }
        val uri = repository.uriFor(meta.id)
        if (uri == null || !fileExists(context, uri)) {
            keepVideo(meta.id)
            return@LaunchedEffect
        }
        extractAudio(uri, meta.title, extractSourceKey(meta.id), meta.id)
    }

    fun toggle(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    fun exitSelection() {
        selecting = false
        selectedKeys = emptySet()
    }

    val labelOpen = stringResource(R.string.files_action_open)
    val labelRename = stringResource(R.string.files_action_rename)
    val labelShare = stringResource(R.string.files_action_share)
    val labelPrivate = stringResource(R.string.files_action_private)
    val labelUnprivate = stringResource(R.string.files_action_unprivate)
    val labelInfo = stringResource(R.string.files_action_info)
    val labelExtract = stringResource(R.string.files_action_extract_audio)
    val labelPage = stringResource(R.string.files_action_page)
    val labelDelete = stringResource(R.string.downloads_delete_confirm)
    val labelCancel = stringResource(R.string.downloads_cancel)

    fun actionsFor(item: FileItem): List<RowAction> = buildList {
        add(RowAction(labelOpen, Icons.Filled.PlayArrow) { open(item) })
        if (item.privateId != null || item.downloadId != null) {
            add(RowAction(labelRename, Icons.Outlined.Edit) { renaming = item })
        }
        add(RowAction(labelShare, Icons.Outlined.Share) { share(item) })
        // Le son d'une vidéo se copie en M4A (jamais depuis l'espace privé : le M4A serait lisible par toutes les applications).
        if (item.kind == FileKind.VIDEO && item.privateId == null && (item.downloadId != null || item.uri != null)) {
            add(RowAction(labelExtract, Icons.Outlined.MusicNote) { extractFromItem(item) })
        }
        if (item.privateId != null) {
            add(RowAction(labelUnprivate, Icons.Outlined.LockOpen) { restoreFromPrivate(item) })
        } else {
            add(
                RowAction(labelPrivate, Icons.Outlined.Lock) {
                    // Sans verrouillage d'écran, rien ne protégerait l'espace privé : on n'y cache pas de fichier.
                    if (deviceSecure) moving = item else toast(R.string.files_private_no_lock_message)
                }
            )
        }
        add(RowAction(labelInfo, Icons.Outlined.Info) { info = item })
        if (item.pageUrl.isNotBlank()) add(RowAction(labelPage, Icons.Outlined.Public) { onOpenPage(item.pageUrl) })
        add(RowAction(labelDelete, Icons.Outlined.Delete, destructive = true) { toDelete = listOf(item) })
    }

    fun activeActionsFor(item: ActiveItem): List<RowAction> = buildList {
        val page = metaById[item.id]?.pageUrl.orEmpty()
        if (page.isNotBlank()) add(RowAction(labelPage, Icons.Outlined.Public) { onOpenPage(page) })
        add(
            RowAction(
                if (item.state == DownloadState.FAILED) labelDelete else labelCancel,
                Icons.Outlined.Close,
                destructive = true
            ) {
                repository.remove(item.id)
                downloadMeta.remove(item.id)
            }
        )
    }

    // --- L'écran -----------------------------------------------------------------------------------------------------

    val privateLocked = tab == TAB_PRIVATE && !unlocked
    val tabs = listOf(
        TabSpec(stringResource(R.string.files_tab_downloads)),
        TabSpec(stringResource(R.string.files_tab_videos)),
        TabSpec(stringResource(R.string.files_tab_music)),
        TabSpec(stringResource(R.string.files_tab_private), Icons.Outlined.Lock),
        TabSpec(stringResource(R.string.files_tab_library))
    )

    // Le titre et les onglets défilent avec la liste, comme l'en-tête de l'accueil : ils remontent quand on descend dans les
    // fichiers et reviennent dès qu'on remonte. Ils restent en place pendant une sélection (le compteur et la corbeille
    // doivent rester atteignables) et tant que l'espace privé est verrouillé (rien à faire défiler).
    val header = rememberCollapsingHeaderState()
    val pinHeader = selecting || privateLocked
    LaunchedEffect(pinHeader) { header.pin(pinHeader) }
    LaunchedEffect(tab) { header.expand() }

    Column(modifier.fillMaxSize().nestedScroll(header.connection)) {
        CollapsingHeader(header) {
            Column(Modifier.fillMaxWidth()) {
                if (selecting) {
                    ScreenHeader(
                        title = if (selectedItems.isEmpty()) {
                            stringResource(R.string.files_select_title)
                        } else {
                            pluralStringResource(R.plurals.files_selected, selectedItems.size, selectedItems.size)
                        },
                        onBack = { exitSelection() },
                        actions = {
                            TextButton(onClick = { selectedKeys = shown.map { it.key }.toSet() }) {
                                Text(stringResource(R.string.files_select_all))
                            }
                            IconButton(onClick = { toDelete = selectedItems }, enabled = selectedItems.isNotEmpty()) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.downloads_delete_confirm)
                                )
                            }
                        }
                    )
                } else {
                    ScreenHeader(
                        title = stringResource(R.string.library_title),
                        onMenu = onOpenMenu,
                        actions = {
                            if (tab != TAB_LIBRARY && !privateLocked) {
                                // La corbeille ouvre la sélection (puis supprime) ; les trois points ouvrent le choix du tri.
                                IconButton(onClick = { selecting = true }, enabled = shown.isNotEmpty()) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = stringResource(R.string.files_select)
                                    )
                                }
                                Box {
                                    IconButton(onClick = { sortMenu = true }) {
                                        Icon(
                                            Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.files_sort)
                                        )
                                    }
                                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                        for (order in SortOrder.entries) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(sortLabel(order))) },
                                                trailingIcon = {
                                                    if (order == sort) Icon(Icons.Filled.Check, contentDescription = null)
                                                },
                                                onClick = {
                                                    sort = order
                                                    sortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )
                }

                FileTabs(tabs = tabs, selected = tab, onSelect = { if (it != tab) onSelectTab(it) })
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                tab == TAB_LIBRARY -> LibraryScreen(
                    viewModel = library,
                    onOpenVideo = onOpenVideo,
                    onPlayLocal = onPlayLocal,
                    onPlayDirectLink = onPlayDirectLink,
                    modifier = Modifier.fillMaxSize()
                )
                privateLocked -> PrivateLocked(
                    deviceSecure = deviceSecure,
                    onUnlock = { askUnlock() },
                    modifier = Modifier.fillMaxSize()
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tab == TAB_PRIVATE) {
                        item(key = "private_bar") { PrivateBar(onLock = { privateStore.lock() }) }
                    }
                    if (tab == TAB_DOWNLOADS && activeItems.isNotEmpty()) {
                        item(key = "active_header") {
                            SectionHeader(stringResource(R.string.files_section_active, activeItems.size))
                        }
                        items(
                            if (activeExpanded) activeItems else activeItems.take(ACTIVE_PREVIEW),
                            key = { "a${it.id}" }
                        ) { active ->
                            ActiveRow(item = active, actions = activeActionsFor(active))
                        }
                        if (activeItems.size > ACTIVE_PREVIEW) {
                            item(key = "active_more") {
                                ShowMoreButton(expanded = activeExpanded, onClick = { activeExpanded = !activeExpanded })
                            }
                        }
                    }
                    if (tab == TAB_DOWNLOADS && listItems.isNotEmpty()) {
                        item(key = "done_header") {
                            SectionHeader(
                                title = stringResource(R.string.files_section_done, listItems.size),
                                actionLabel = if (listItems.size > DONE_PREVIEW) {
                                    stringResource(if (doneExpanded) R.string.files_show_less else R.string.files_all_files)
                                } else {
                                    null
                                },
                                onAction = { doneExpanded = !doneExpanded }
                            )
                        }
                    }
                    items(shown, key = { it.key }) { file ->
                        FileRow(
                            item = file,
                            resolveUri = { uriOf(it) },
                            selecting = selecting,
                            selected = file.key in selectedKeys,
                            onClick = { if (selecting) toggle(file.key) else open(file) },
                            onLongClick = {
                                if (selecting) {
                                    toggle(file.key)
                                } else {
                                    selecting = true
                                    selectedKeys = setOf(file.key)
                                }
                            },
                            actions = actionsFor(file)
                        )
                    }
                    if (listItems.isEmpty() && (tab != TAB_DOWNLOADS || activeItems.isEmpty())) {
                        item(key = "empty") { EmptyForTab(tab) }
                    }
                    item(key = "note") {
                        Text(
                            stringResource(if (tab == TAB_PRIVATE) R.string.files_private_note else R.string.downloads_youtube_note),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    // --- Les fenêtres ------------------------------------------------------------------------------------------------

    preview?.let { uri -> ImagePreviewDialog(uri = uri, onDismiss = { preview = null }) }

    info?.let { item -> FileInfoDialog(item = item, onDismiss = { info = null }) }

    renaming?.let { item ->
        RenameDialog(
            initial = item.title,
            note = if (item.downloadId != null) stringResource(R.string.files_rename_note) else null,
            onDismiss = { renaming = null },
            onConfirm = { name ->
                renameItem(item, name)
                renaming = null
            }
        )
    }

    moving?.let { item ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text(stringResource(R.string.files_private_move_title)) },
            text = { Text(stringResource(R.string.files_private_move_message, item.title)) },
            confirmButton = {
                TextButton(onClick = {
                    moveToPrivate(item)
                    moving = null
                }) { Text(stringResource(R.string.files_private_move_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { moving = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    // Extraction du son : l'attente est courte (une copie, sans recompression) ; « Annuler » garde la vidéo telle quelle.
    extraction?.let { current ->
        AlertDialog(
            onDismissRequest = { cancelExtraction() },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(stringResource(R.string.audio_extract_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.audio_extract_working, current.title))
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = { cancelExtraction() }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (toDelete.isNotEmpty()) {
        val doomed = toDelete
        AlertDialog(
            onDismissRequest = { toDelete = emptyList() },
            title = {
                Text(
                    if (doomed.size == 1) {
                        stringResource(R.string.downloads_delete_title)
                    } else {
                        pluralStringResource(R.plurals.files_delete_many_title, doomed.size, doomed.size)
                    }
                )
            },
            text = {
                Text(
                    if (doomed.size == 1) {
                        stringResource(R.string.downloads_delete_message, doomed[0].title)
                    } else {
                        stringResource(R.string.files_delete_many_message)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    doomed.forEach { deleteItem(it) }
                    toDelete = emptyList()
                    exitSelection()
                }) { Text(stringResource(R.string.downloads_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = emptyList() }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@StringRes
private fun sortLabel(order: SortOrder): Int = when (order) {
    SortOrder.DATE -> R.string.files_sort_date
    SortOrder.NAME -> R.string.files_sort_name
    SortOrder.SIZE -> R.string.files_sort_size
}

/** Les onglets, sous la barre de titre : le texte de l'onglet choisi est en couleur, souligné ; la rangée défile s'il le faut. */
@Composable
private fun FileTabs(tabs: List<TabSpec>, selected: Int, onSelect: (Int) -> Unit) {
    val listState = rememberLazyListState()
    // Un onglet choisi depuis l'extérieur (menu latéral) et caché hors de l'écran est ramené dans la rangée.
    LaunchedEffect(selected) {
        val layout = listState.layoutInfo
        val current = layout.visibleItemsInfo.firstOrNull { it.index == selected }
        val visible = current != null &&
            current.offset >= layout.viewportStartOffset &&
            current.offset + current.size <= layout.viewportEndOffset
        if (!visible) listState.animateScrollToItem(selected)
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        itemsIndexed(tabs) { index, spec ->
            val isSelected = index == selected
            val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                Modifier.selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icon = spec.icon
                    if (icon != null) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = color)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        spec.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = color,
                        maxLines = 1
                    )
                }
                Box(
                    Modifier.height(3.dp).fillMaxWidth().clip(RoundedCornerShape(2.dp))
                        .background(if (isSelected) color else Color.Transparent)
                )
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun SectionHeader(title: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun ShowMoreButton(expanded: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = onClick) {
            Text(stringResource(if (expanded) R.string.files_show_less else R.string.files_show_more))
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun EmptyForTab(tab: Int) {
    val (icon, title, message) = when (tab) {
        TAB_VIDEOS -> Triple(Icons.Outlined.Movie, R.string.files_empty_videos_title, R.string.files_empty_videos_message)
        TAB_MUSIC -> Triple(Icons.Outlined.MusicNote, R.string.files_empty_music_title, R.string.files_empty_music_message)
        TAB_PRIVATE -> Triple(Icons.Outlined.Lock, R.string.files_empty_private_title, R.string.files_empty_private_message)
        else -> Triple(Icons.Outlined.Download, R.string.files_empty_title, R.string.files_empty_message)
    }
    EmptyState(icon = icon, title = stringResource(title), message = stringResource(message))
}

/** L'onglet « Privé » tant qu'il est fermé : explication, et bouton pour ouvrir avec le code du téléphone. */
@Composable
private fun PrivateLocked(deviceSecure: Boolean, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.files_private_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                if (deviceSecure) R.string.files_private_locked_message else R.string.files_private_no_lock_message
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (deviceSecure) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onUnlock) { Text(stringResource(R.string.files_private_unlock)) }
        }
    }
}

/** La barre en tête de l'espace privé ouvert, avec le bouton pour le refermer tout de suite. */
@Composable
private fun PrivateBar(onLock: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.LockOpen,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.files_private_unlocked),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(onClick = onLock) { Text(stringResource(R.string.files_private_lock)) }
    }
}

@Composable
private fun RenameDialog(initial: String, note: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.download_sheet_rename_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(MAX_NAME_CHARS) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.download_sheet_rename_hint)) }
                )
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = draft.trim()
                if (clean.isNotEmpty()) onConfirm(clean) else onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
