package com.example.novastream.ui.browser

import android.content.Context
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import com.example.novastream.download.isFacebookHost
import com.example.novastream.download.parseDownloadRequest
import com.example.novastream.download.requestForLink
import com.example.novastream.download.showsFloatingDownload
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.FitText
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.downloads.DownloadFlow
import com.example.novastream.ui.downloads.DownloadSheet
import com.example.novastream.util.BrowsingData
import com.example.novastream.util.ExternalLinks
import com.example.novastream.util.displayUrl
import com.example.novastream.util.isHttpsUrl
import com.example.novastream.util.isOutdatedWebView
import com.example.novastream.util.resolveWebAddress
import com.example.novastream.util.webViewMajorVersion
import androidx.webkit.WebViewCompat
import kotlinx.coroutines.delay

/**
 * Navigateur intégré : les adresses saisies dans NovaStream s'ouvrent ici, jamais automatiquement dans un autre navigateur.
 * Il démarre sur la page d'accueil de Google (avec son logo) ; la barre du haut accepte une adresse ou une recherche.
 *
 * Sites qui refusent les navigateurs intégrés (connexion Google, par exemple) : un bandeau explique la règle du site, sans
 * cacher la page, et la personne peut choisir d'ouvrir la page dans le navigateur du téléphone (icône de la barre du bas).
 * Les fenêtres de connexion ouvertes par une page (window.open) s'affichent par-dessus le navigateur ([BrowserPopupOverlay]).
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

    // Moteur Web (Android System WebView) ancien : un avertissement par lancement de l'application, jamais répété.
    val engine = remember { currentWebEngine(context) }
    var engineNoticePending by remember {
        mutableStateOf(!engineNoticeShownThisRun && isOutdatedWebView(engine?.major))
    }
    LaunchedEffect(Unit) { if (engineNoticePending) engineNoticeShownThisRun = true }

    // Diagnostic Facebook (provisoire) : version d'Android et du moteur Web, et test avec un WebView « nu ».
    val engineLine = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · moteur ${engine?.packageName ?: "?"} ${engine?.version.orEmpty()}"
    var bareTest by remember { mutableStateOf(false) }

    // Sortir du navigateur intégré n'arrive que sur un appui explicite de la personne (jamais automatiquement).
    val openInBrowser: (String?) -> Unit = { address ->
        if (!ExternalLinks.openInBrowser(context, address ?: state.url)) {
            Toast.makeText(context, R.string.browser_open_external_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val clearSiteData: (String) -> Unit = { address -> BrowsingData.clearSite(address) }

    // Feuille de téléchargement : la page envoie sa liste de fichiers, NovaStream interroge le serveur puis propose les qualités.
    val scope = rememberCoroutineScope()
    val downloadFlow = remember { DownloadFlow(scope) { address -> CookieManager.getInstance().getCookie(address) } }
    val downloadLabel = stringResource(R.string.download_button_label)
    val downloadsEnabled = onOpenDownloads != null
    val downloadHooks = remember(downloadLabel, downloadsEnabled) {
        if (!downloadsEnabled) {
            null
        } else {
            DownloadHooks(
                buttonLabel = downloadLabel,
                onRequest = { json, page ->
                    downloadFlow.show(parseDownloadRequest(json, page), state.webView?.settings?.userAgentString.orEmpty())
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
                }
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
        val web = state.webView
        if (web != null && web.canGoBack()) web.goBack() else onClose()
    }

    val submit: () -> Unit = {
        val text = field.text.trim()
        if (text.isNotEmpty()) {
            state.error = null
            state.webView?.loadChecked(resolveWebAddress(text))
        }
        focusManager.clearFocus()
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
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

            val pageNotice = state.notice
            val engineMajor = engine?.major
            val notice = pageNotice
                ?: if (engineNoticePending && engineMajor != null) BrowserNotice.OldEngine(engineMajor) else null
            if (notice != null) {
                BrowserNoticeBar(
                    notice = notice,
                    onDismiss = { if (pageNotice != null) state.notice = null else engineNoticePending = false },
                    onRetry = {
                        state.notice = null
                        state.error = null
                        state.webView?.reload()
                    },
                    onOpenInBrowser = openInBrowser,
                    onClearSiteData = {
                        clearSiteData(state.url)
                        state.notice = null
                        state.error = null
                        state.webView?.reload()
                    },
                    onUpdateEngine = {
                        engine?.let { ExternalLinks.openStorePage(context, it.packageName) }
                        engineNoticePending = false
                    }
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                NovaWebView(
                    startUrl = startUrl,
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                    fullscreen = fullscreen,
                    allowPopups = true,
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
                if (isFacebookHost(Uri.parse(state.url).host)) {
                    // Diagnostic provisoire : lignes défilables, bouton Copier, test avec un WebView sans réglage de NovaStream.
                    FacebookDiagnosticsPanel(
                        state = state,
                        engineLine = engineLine,
                        onBareTest = { bareTest = true },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                val error = state.error
                if (error != null) {
                    BrowserErrorOverlay(
                        error = error,
                        detail = state.errorDetail,
                        onRetry = {
                            state.error = null
                            state.webView?.reload()
                        }
                    )
                }
                if (bareTest) {
                    BareWebViewTest(
                        startUrl = "https://m.facebook.com/",
                        engineLine = engineLine,
                        onClose = { bareTest = false }
                    )
                }
            }

            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { state.webView?.goBack() }, enabled = state.canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.browser_back))
                    }
                    IconButton(onClick = { state.webView?.goForward() }, enabled = state.canGoForward) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.browser_forward)
                        )
                    }
                    IconButton(
                        onClick = {
                            state.error = null
                            state.webView?.loadChecked(BROWSER_HOME_URL)
                        }
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.browser_home))
                    }
                    IconButton(
                        onClick = {
                            if (state.loading) {
                                state.webView?.stopLoading()
                                state.loading = false
                            } else {
                                state.error = null
                                state.webView?.reload()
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
                    IconButton(onClick = { openInBrowser(null) }, enabled = isHttpsUrl(state.url)) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.browser_open_external)
                        )
                    }
                }
            }
        }
        state.popup?.let { popup ->
            BrowserPopupOverlay(popup = popup, onOpenInBrowser = openInBrowser, onClearSiteData = clearSiteData)
        }
    }

    if (onOpenDownloads != null) DownloadSheet(flow = downloadFlow, onOpenDownloads = onOpenDownloads)
}

/**
 * Message plein écran quand la page ne peut pas s'afficher (hors ligne, certificat invalide), avec un bouton pour réessayer.
 * [detail] : détail technique de l'erreur (par exemple net::ERR_NAME_NOT_RESOLVED), montré en petit sous le message.
 * Les erreurs HTTP, elles, ne cachent jamais la page : voir [BrowserNoticeBar].
 */
@Composable
internal fun BrowserErrorOverlay(
    error: BrowserError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String = ""
) {
    val security = error == BrowserError.SECURITY
    val explanation = stringResource(
        if (security) R.string.browser_error_security_message else R.string.browser_error_network_message
    )
    val technical = if (detail.isBlank()) "" else "\n\n" + stringResource(R.string.browser_error_detail, detail)
    Box(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        EmptyState(
            icon = if (security) Icons.Outlined.Lock else Icons.Outlined.CloudOff,
            title = stringResource(
                if (security) R.string.browser_error_security_title else R.string.browser_error_network_title
            ),
            message = explanation + technical
        ) {
            OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

/** Moteur Web du téléphone : paquet (Android System WebView, ou Chrome selon l'appareil) et numéro de version majeur. */
private class WebEngine(val packageName: String, val major: Int?, val version: String)

private fun currentWebEngine(context: Context): WebEngine? = runCatching {
    val info = WebViewCompat.getCurrentWebViewPackage(context) ?: return@runCatching null
    WebEngine(info.packageName, webViewMajorVersion(info.versionName), info.versionName.orEmpty())
}.getOrNull()

/** Vrai dès que l'avertissement « moteur Web ancien » a été montré : une seule fois par lancement de l'application. */
private var engineNoticeShownThisRun = false
