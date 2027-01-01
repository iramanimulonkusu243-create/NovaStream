package com.example.novastream.ui.browser

import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.download.FLOATING_DOWNLOAD_DELAY_MS
import com.example.novastream.download.SeenMedia
import com.example.novastream.download.parseDownloadRequestWithSeen
import com.example.novastream.download.requestForLink
import com.example.novastream.download.showsFloatingDownload
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.FitText
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.downloads.DownloadFlow
import com.example.novastream.ui.downloads.DownloadSheet
import com.example.novastream.util.displayUrl
import com.example.novastream.util.resolveWebAddress
import kotlinx.coroutines.delay

/**
 * Navigateur intégré : les adresses saisies dans NovaStream s'ouvrent ici, jamais dans un autre navigateur.
 * Il démarre sur la page d'accueil de Google (avec son logo) ; la barre du haut accepte une adresse ou une recherche.
 *
 * Téléchargements : sur toutes les pages sauf YouTube, un bouton rond et rouge profond apparaît en bas à droite de chaque
 * image, vidéo, son ou fichier. Un appui ouvre la feuille de choix de qualité ; [onOpenDownloads] ouvre « Mes dossiers » une
 * fois le téléchargement lancé. Quand la page contient un fichier mais qu'aucun bouton de la page n'est visible à l'écran,
 * un bouton rond flottant de l'application, en bas à droite, prend le relais (voir [DownloadFab]). Sans [onOpenDownloads]
 * (lien lu avant d'accepter la politique de confidentialité), il n'y a aucun bouton de téléchargement.
 */
@Composable
fun BrowserScreen(
    startUrl: String,
    onClose: () -> Unit,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenDownloads: (() -> Unit)? = null,
    fullscreen: FullscreenController? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val state = remember { BrowserState() }

    // Feuille de téléchargement : la page envoie sa liste de fichiers, NovaStream interroge le serveur puis propose les qualités.
    val scope = rememberCoroutineScope()
    val downloadFlow = remember { DownloadFlow(scope) { address -> CookieManager.getInstance().getCookie(address) } }
    val seenMedia = remember { SeenMedia() }
    val downloadLabel = stringResource(R.string.download_button_label)
    val downloadsEnabled = onOpenDownloads != null
    val downloadHooks = remember(downloadLabel, downloadsEnabled) {
        if (!downloadsEnabled) {
            null
        } else {
            DownloadHooks(
                buttonLabel = downloadLabel,
                onRequest = { json, page ->
                    downloadFlow.show(parseDownloadRequestWithSeen(json, page, seenMedia.snapshot()), state.webView?.settings?.userAgentString.orEmpty())
                },
                onFile = { fileUrl, mimeType, disposition, page ->
                    downloadFlow.show(
                        requestForLink(page, fileUrl, mimeType, disposition),
                        state.webView?.settings?.userAgentString.orEmpty()
                    )
                },
                onStatus = { files, buttons ->
                    state.pageFiles = files
                    state.pageButtons = buttons
                },
                onMediaSeen = { address -> seenMedia.record(address) },
                onPageStart = { seenMedia.clear() }
            )
        }
    }

    // Bouton flottant de secours : seulement si la page a un fichier et qu'aucun de ses boutons n'est visible, et seulement
    // après une courte pause (pendant un défilement, les boutons de la page passent d'un fichier à l'autre sans vide durable).
    val wantsFloatingDownload = downloadsEnabled &&
        showsFloatingDownload(state.url, state.pageFiles, state.pageButtons, state.error != null)
    var floatingDownloadVisible by remember { mutableStateOf(false) }
    LaunchedEffect(wantsFloatingDownload) {
        if (wantsFloatingDownload) {
            delay(FLOATING_DOWNLOAD_DELAY_MS)
            floatingDownloadVisible = true
        } else {
            floatingDownloadVisible = false
        }
    }

    var field by remember { mutableStateOf(TextFieldValue(displayUrl(startUrl))) }
    var focused by remember { mutableStateOf(false) }

    // Hors saisie, la barre montre l'adresse de la page affichée.
    LaunchedEffect(state.url, focused) {
        if (!focused && state.url.isNotBlank()) field = TextFieldValue(displayUrl(state.url))
    }

    // Retour : page précédente tant qu'il y en a une, puis fermeture du navigateur.
    BackHandler {
        val popup = state.popupWebView
        val web = popup ?: state.webView
        when {
            popup != null && popup.canGoBack() -> popup.goBack()
            popup != null -> state.closePopup()
            web != null && web.canGoBack() -> web.goBack()
            else -> onClose()
        }
    }

    val submit: () -> Unit = {
        val text = field.text.trim()
        if (text.isNotEmpty()) {
            state.error = null
            state.navigate(resolveWebAddress(text))
        }
        focusManager.clearFocus()
    }

    Column(modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (state.popupWebView != null) state.closePopup() else onClose() }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.browser_close))
                }
                BasicTextField(
                    value = field,
                    onValueChange = { field = it },
                    modifier = Modifier.weight(1f).height(42.dp).onFocusChanged { focusState ->
                        if (focusState.isFocused && !focused) {
                            // À la prise de focus : l'adresse complète, sélectionnée pour être remplacée d'un geste.
                            val full = state.url.ifBlank { startUrl }
                            field = TextFieldValue(full, TextRange(0, full.length))
                        }
                        focused = focusState.isFocused
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    decorationBox = { innerTextField ->
                        Row(
                            Modifier.fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (state.url.startsWith("https://")) Icons.Filled.Lock else Icons.Filled.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (field.text.isEmpty()) {
                                    // Jamais coupé : la police rétrécit si la place manque.
                                    FitText(
                                        text = stringResource(R.string.browser_address_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                innerTextField()
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
            }
        }

        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (state.loading) {
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            NovaWebView(
                startUrl = startUrl,
                state = state,
                modifier = Modifier.fillMaxSize(),
                fullscreen = fullscreen,
                allowUserInitiatedPopups = true,
                onExternalLink = onOpenExternal,
                onDownloadBlocked = {
                    Toast.makeText(context, R.string.browser_download_unsupported, Toast.LENGTH_SHORT).show()
                },
                downloads = downloadHooks
            )
            DownloadFab(
                visible = floatingDownloadVisible,
                onClick = { state.webView?.evaluateJavascript("window.__novaPick&&window.__novaPick()", null) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)
            )
            val error = state.error
            if (error != null) {
                BrowserErrorOverlay(
                    error = error,
                    onRetry = {
                        state.error = null
                        state.webView?.reload()
                    }
                )
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { (state.popupWebView ?: state.webView)?.goBack() },
                    enabled = (state.popupWebView ?: state.webView)?.canGoBack() == true
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.browser_back))
                }
                IconButton(
                    onClick = { (state.popupWebView ?: state.webView)?.goForward() },
                    enabled = (state.popupWebView ?: state.webView)?.canGoForward() == true
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.browser_forward)
                    )
                }
                IconButton(
                    onClick = {
                        state.error = null
                        state.closePopup()
                        state.navigate(BROWSER_HOME_URL)
                    }
                ) {
                    Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.browser_home))
                }
                IconButton(
                    onClick = {
                        if (state.loading) {
                            (state.popupWebView ?: state.webView)?.stopLoading()
                            state.loading = false
                        } else {
                            state.error = null
                            (state.popupWebView ?: state.webView)?.reload()
                        }
                    }
                ) {
                    Icon(
                        if (state.loading) Icons.Filled.Close else Icons.Filled.Refresh,
                        contentDescription = stringResource(
                            if (state.loading) R.string.browser_stop else R.string.browser_reload
                        )
                    )
                }
            }
        }
    }

    if (onOpenDownloads != null) DownloadSheet(flow = downloadFlow, onOpenDownloads = onOpenDownloads)
}

/** Message plein écran quand la page ne peut pas s'afficher (hors ligne, certificat invalide), avec un bouton pour réessayer. */
@Composable
internal fun BrowserErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val security = error == BrowserError.SECURITY
    Box(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        EmptyState(
            icon = if (security) Icons.Outlined.Lock else Icons.Outlined.CloudOff,
            title = stringResource(
                if (security) R.string.browser_error_security_title else R.string.browser_error_network_title
            ),
            message = stringResource(
                if (security) R.string.browser_error_security_message else R.string.browser_error_network_message
            )
        ) {
            OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}
