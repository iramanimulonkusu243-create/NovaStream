package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.novastream.download.canOfferDownloads
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.util.NavigationDecision
import com.example.novastream.util.decideNavigation

/** Pourquoi la page n'a pas pu s'afficher. Le texte vu par l'utilisateur est choisi par l'interface. */
enum class BrowserError { NETWORK, SECURITY }

/** État observable d'un navigateur intégré : adresse, avancement, historique, erreur. */
class BrowserState {
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var error by mutableStateOf<BrowserError?>(null)

    /** Le WebView affiché (null quand l'écran n'est plus à l'écran). */
    var webView: WebView? = null
}

/**
 * Ce que le navigateur fait des téléchargements. Sans ces fonctions (onglet Shorts) tout téléchargement est refusé.
 * Jamais utilisé sur YouTube : le navigateur n'y pose pas de bouton et refuse les fichiers.
 */
class DownloadHooks(
    /** Texte du bouton rond posé sur la page (info-bulle). */
    val buttonLabel: String,
    /** Un bouton de la page a été touché : message de la page et adresse de la page lue par l'application. */
    val onRequest: (json: String, pageUrl: String?) -> Unit,
    /** La page elle-même a demandé un téléchargement (lien vers un fichier) : adresse, type, nom annoncé, page. */
    val onFile: (url: String, mimeType: String?, disposition: String?, pageUrl: String?) -> Unit
)

/** Charge une adresse après la vérification de sécurité de l'application : https seulement (http est passé en https). */
fun WebView.loadChecked(rawUrl: String) {
    when (val decision = decideNavigation(rawUrl)) {
        NavigationDecision.Load -> loadUrl(rawUrl.trim())
        is NavigationDecision.Upgrade -> loadUrl(decision.httpsUrl)
        else -> Unit
    }
}

/**
 * Navigateur intégré (WebView). Règles de sécurité : JavaScript autorisé pour que les sites fonctionnent, mais ni accès
 * aux fichiers de l'app, ni contenu mixte, ni cookies tiers, ni certificat invalide, ni http, ni liens vers d'autres
 * applications (intent:, market:…). La caméra, le micro et la position sont refusés ; les téléchargements ne passent que par [downloads] (feuille de choix, jamais en automatique).
 *
 * [allowAutoplay] : par défaut une page ne peut pas lancer un son ou une vidéo toute seule (il faut un appui). Seul l'onglet
 * Shorts l'autorise : sans cela YouTube y lance les vidéos muettes, sans le son.
 * [unmuteMedia] : onglet Shorts seulement, retire le mode muet des vidéos de la page (voir [UNMUTE_MEDIA_SCRIPT]) : même avec
 * la lecture automatique permise, YouTube démarre ses Shorts muets tant qu'on n'a pas touché au haut-parleur.
 * [downloads] : navigateur intégré seulement. Pose un bouton de téléchargement rond et rouge sur les images, vidéos, sons et
 * fichiers de la page (jamais sur YouTube) et transmet les téléchargements demandés par la page ; voir [DownloadHooks].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NovaWebView(
    startUrl: String,
    state: BrowserState,
    modifier: Modifier = Modifier,
    fullscreen: FullscreenController? = null,
    allowAutoplay: Boolean = false,
    unmuteMedia: Boolean = false,
    onExternalLink: (String) -> Unit = {},
    onDownloadBlocked: () -> Unit = {},
    downloads: DownloadHooks? = null
) {
    val externalLink by rememberUpdatedState(onExternalLink)
    val downloadBlocked by rememberUpdatedState(onDownloadBlocked)
    val downloadHooks by rememberUpdatedState(downloads)

    // Une page qui passe en arrière-plan n'a pas à continuer à jouer du son.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { state.webView?.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.webView?.onResume() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                val web = this
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(false)
                    mediaPlaybackRequiresUserGesture = !allowAutoplay
                    setGeolocationEnabled(false)
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
                }
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                if (downloadHooks != null) {
                    // Le pont ne fait qu'ouvrir la feuille de choix ; l'adresse de la page est lue ici, jamais prise dans le message.
                    addJavascriptInterface(
                        DownloadBridge { json -> downloadHooks?.onRequest?.invoke(json, web.url) },
                        DOWNLOAD_BRIDGE_NAME
                    )
                }
                setDownloadListener { fileUrl, _, disposition, mimeType, _ ->
                    val hooks = downloadHooks
                    val page = web.url
                    if (hooks != null && canOfferDownloads(page)) {
                        hooks.onFile(fileUrl, mimeType, disposition, page)
                    } else {
                        downloadBlocked()
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val req = request ?: return true
                        val decision = decideNavigation(req.url.toString())
                        // Sous-cadres (iframes) : on ne bloque que ce qui est interdit, on ne redirige jamais la page.
                        if (!req.isForMainFrame) return decision != NavigationDecision.Load
                        return when (decision) {
                            NavigationDecision.Load -> false
                            is NavigationDecision.Upgrade -> {
                                view?.loadUrl(decision.httpsUrl)
                                true
                            }
                            is NavigationDecision.External -> {
                                externalLink(decision.url)
                                true
                            }
                            NavigationDecision.Block -> true
                        }
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        state.loading = true
                        state.error = null
                        if (url != null) state.url = url
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        state.loading = false
                        if (url != null) state.url = url
                        if (unmuteMedia) view?.evaluateJavascript(UNMUTE_MEDIA_SCRIPT, null)
                        // Boutons de téléchargement : sur toutes les pages sauf YouTube.
                        val hooks = downloadHooks
                        if (hooks != null && canOfferDownloads(url)) {
                            view?.evaluateJavascript(downloadButtonsScript(hooks.buttonLabel), null)
                        }
                        state.canGoBack = view?.canGoBack() == true
                        state.canGoForward = view?.canGoForward() == true
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        if (url != null) state.url = url
                        state.canGoBack = view?.canGoBack() == true
                        state.canGoForward = view?.canGoForward() == true
                    }

                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        if (request?.isForMainFrame == true) {
                            state.loading = false
                            state.error = BrowserError.NETWORK
                        }
                    }

                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                        handler?.cancel() // jamais de « continuer quand même »
                        if (error?.url == view?.url) {
                            state.loading = false
                            state.error = BrowserError.SECURITY
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        state.progress = newProgress
                    }

                    override fun onShowCustomView(view: View?, callback: WebChromeClient.CustomViewCallback?) {
                        if (fullscreen == null || view == null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        fullscreen.enter(view) { callback?.onCustomViewHidden() }
                    }

                    override fun onHideCustomView() {
                        fullscreen?.clear()
                    }
                }

                state.webView = this
                loadChecked(startUrl)
            }
        },
        onRelease = { webView ->
            state.webView = null
            webView.stopLoading()
            webView.removeJavascriptInterface(DOWNLOAD_BRIDGE_NAME)
            webView.destroy()
        }
    )
}
