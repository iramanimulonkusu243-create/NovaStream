package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.novastream.download.canOfferDownloads
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.util.NavigationDecision
import com.example.novastream.util.canOpenSecurePopup
import com.example.novastream.util.decideNavigation

/** Pourquoi la page n'a pas pu s'afficher. Le texte vu par l'utilisateur est choisi par l'interface. */
enum class BrowserError { NETWORK, SECURITY, HTTP }

/** État observable d'un navigateur intégré : adresse, avancement, historique, erreur. */
class BrowserState {
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var error by mutableStateOf<BrowserError?>(null)
    var httpStatusCode by mutableIntStateOf(0)
    /** Change de clé pour recréer une WebView après l’arrêt de son processus de rendu. */
    var webViewGeneration by mutableIntStateOf(0)

    /** Fichiers téléchargeables que la page annonce contenir, et boutons ronds qu'elle affiche (remis à zéro à chaque page). */
    var pageFiles by mutableIntStateOf(0)
    var pageButtons by mutableIntStateOf(0)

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
    val onFile: (url: String, mimeType: String?, disposition: String?, pageUrl: String?) -> Unit,
    /** La page annonce combien de fichiers elle contient et combien de boutons ronds sont affichés (bouton flottant de secours). */
    val onStatus: (files: Int, buttons: Int) -> Unit = { _, _ -> }
)

/**
 * Au début de chaque document et dans tous les cadres (lecteurs et fichiers intégrés d'autres sites compris), le script du
 * bouton est en place avant même que la page ne s'exécute. Réservé aux WebView récents ; sans cette fonction, ou en cas de
 * refus, les lancements après chargement (voir [NovaWebView]) prennent le relais : le script ne s'installe qu'une fois.
 */
private fun installDocumentStartScript(web: WebView, script: String) {
    try {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(web, script, setOf("*"))
        }
    } catch (unsupported: Throwable) {
        // WebView trop ancien ou règle refusée : pas de script de départ, les autres lancements suffisent.
    }
}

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
 * aux fichiers de l'app, ni contenu mixte, cookies tiers autorisés pour les connexions fédérées dans ce WebView, ni certificat invalide, ni http, ni liens vers d'autres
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

    key(state.webViewGeneration) {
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
                    // Les sites modernes utilisent target=_blank et window.open pour OAuth et les connexions.
                    // Les demandes de fenêtres sont ensuite filtrées dans onCreateWindow (geste utilisateur + HTTPS).
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(true)
                    mediaPlaybackRequiresUserGesture = !allowAutoplay
                    setGeolocationEnabled(false)
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
                }
                // Certains sites et fournisseurs de connexion compatibles avec les navigateurs intégrés peuvent dépendre de cookies tiers
                // dans leurs redirections et fenêtres d'authentification. Le réglage est limité à ce WebView.
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                // Boutons de téléchargement : le pont vers l'application, puis le script (au début de chaque document quand le
                // WebView le permet, et après chaque chargement : le script ne s'installe qu'une fois par page).
                val downloadScript = downloadHooks?.let { downloadButtonsScript(it.buttonLabel) }
                val bridge = if (downloadScript == null) null else DownloadBridge(
                    // Le pont ne fait qu'ouvrir la feuille de choix ; l'adresse de la page est lue ici, jamais prise dans le message.
                    onMessage = { json -> downloadHooks?.onRequest?.invoke(json, web.url) },
                    onStatus = { files, buttons -> downloadHooks?.onStatus?.invoke(files, buttons) }
                )
                if (bridge != null && downloadScript != null) {
                    addJavascriptInterface(bridge, DOWNLOAD_BRIDGE_NAME)
                    installDocumentStartScript(web, downloadScript)
                }
                // Lance le script sur la page affichée (sans effet s'il y est déjà, et jamais sur YouTube).
                fun injectDownloadButtons(view: WebView?, pageUrl: String?) {
                    val code = downloadScript ?: return
                    val target = view ?: return
                    if (!canOfferDownloads(pageUrl ?: target.url)) return
                    target.evaluateJavascript(code, null)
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
                        if (req.isForMainFrame) {
                            CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
                            web.settings.setSupportMultipleWindows(true)
                        }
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
                        if (url != null) {
                            CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
                            web.settings.setSupportMultipleWindows(true)
                        }
                        state.loading = true
                        state.error = null
                        state.httpStatusCode = 0
                        state.pageFiles = 0
                        state.pageButtons = 0
                        if (url != null) state.url = url
                    }

                    // Premier affichage de la page : le script du bouton se lance déjà, sans attendre la fin du chargement.
                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                        injectDownloadButtons(view, url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        state.loading = false
                        if (url != null) state.url = url
                        if (unmuteMedia) view?.evaluateJavascript(UNMUTE_MEDIA_SCRIPT, null)
                        // Boutons de téléchargement : sur toutes les pages sauf YouTube, puis deux relances pour les pages qui
                        // se construisent après leur « fin » (applications à une page, contenus différés).
                        injectDownloadButtons(view, url)
                        if (downloadScript != null && view != null) {
                            view.postDelayed({ if (state.webView === view) injectDownloadButtons(view, null) }, 1500L)
                            view.postDelayed({ if (state.webView === view) injectDownloadButtons(view, null) }, 4500L)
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

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: android.webkit.WebResourceResponse?
                    ) {
                        // Les erreurs HTTP de ressources secondaires sont normales (images, scripts, publicités).
                        // Seule une réponse d'erreur de la page principale doit remplacer l'écran par un diagnostic.
                        if (request?.isForMainFrame == true && errorResponse != null && errorResponse.statusCode >= 400) {
                            state.loading = false
                            state.httpStatusCode = errorResponse.statusCode
                            state.error = BrowserError.HTTP
                        }
                    }

                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                        handler?.cancel() // jamais de « continuer quand même »
                        if (error?.url == view?.url) {
                            state.loading = false
                            state.error = BrowserError.SECURITY
                        }
                    }

                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        val failedView = view ?: return true
                        // Android interdit de réutiliser une WebView dont le processus de rendu est mort.
                        (failedView.parent as? ViewGroup)?.removeView(failedView)
                        failedView.removeJavascriptInterface(DOWNLOAD_BRIDGE_NAME)
                        failedView.destroy()
                        if (state.webView === failedView) {
                            state.webView = null
                            state.loading = false
                            state.progress = 0
                            state.canGoBack = false
                            state.canGoForward = false
                            state.error = null
                            // La nouvelle instance rechargera l'adresse courante mémorisée dans state.url.
                            state.webViewGeneration += 1
                        }
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    /**
                     * Facebook et certains fournisseurs de connexion compatibles avec les navigateurs intégrés peuvent ouvrir une fenêtre secondaire.
                     * Android WebView les ignore si l'application ne fournit pas onCreateWindow. On accepte uniquement
                     * les demandes issues d'une page HTTPS et déclenchées par un geste utilisateur, puis on redirige
                     * la destination après validation NavigationDecision dans le WebView principal.
                     */
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        val source = view ?: return false
                        val message = resultMsg ?: return false
                        // Autoriser les popups des sites HTTPS après un geste utilisateur : les fournisseurs OAuth
                        // utilisent souvent une fenêtre distincte. Ne jamais accepter un popup sans origine HTTPS.
                        if (!canOpenSecurePopup(source.url, isUserGesture)) return false
                        val container = source.parent as? ViewGroup ?: return false
                        val transport = message.obj as? WebView.WebViewTransport ?: return false
                        val popup = WebView(source.context).apply {
                            visibility = View.INVISIBLE
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        }
                        CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true)

                        fun disposePopup() {
                            (popup.parent as? ViewGroup)?.removeView(popup)
                            popup.stopLoading()
                            popup.destroy()
                        }

                        fun forwardPopupUrl(rawUrl: String) {
                            when (val decision = decideNavigation(rawUrl)) {
                                NavigationDecision.Load -> source.loadUrl(rawUrl)
                                is NavigationDecision.Upgrade -> source.loadUrl(decision.httpsUrl)
                                is NavigationDecision.External -> externalLink(decision.url)
                                NavigationDecision.Block -> Unit
                            }
                            disposePopup()
                        }

                        popup.webViewClient = object : WebViewClient() {
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                val failedPopup = view ?: return true
                                (failedPopup.parent as? ViewGroup)?.removeView(failedPopup)
                                failedPopup.destroy()
                                return true
                            }

                            override fun shouldOverrideUrlLoading(
                                popupView: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val req = request ?: return true
                                if (!req.isForMainFrame) return false
                                forwardPopupUrl(req.url.toString())
                                return true
                            }
                        }
                        container.addView(
                            popup,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        transport.webView = popup
                        message.sendToTarget()
                        return true
                    }

                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        state.progress = newProgress
                    }

                    // Message de secours du bouton de téléchargement quand le pont n'est pas disponible (même confiance que le pont).
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        val text = consoleMessage?.message()
                        if (bridge != null && text != null && text.startsWith(DOWNLOAD_CONSOLE_PREFIX)) {
                            bridge.accept(text.removePrefix(DOWNLOAD_CONSOLE_PREFIX))
                            return true
                        }
                        return super.onConsoleMessage(consoleMessage)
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
                // Après un redémarrage du renderer, reprendre la page visible plutôt que revenir à Google.
                loadChecked(state.url.ifBlank { startUrl })
            }
        },
        onRelease = { webView ->
            if (state.webView === webView) {
                state.webView = null
                webView.stopLoading()
                webView.removeJavascriptInterface(DOWNLOAD_BRIDGE_NAME)
                webView.destroy()
            }
        }
    )
    }
}
