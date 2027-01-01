package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.util.Log
import android.os.Build
import android.os.Message
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.novastream.util.DIAGNOSTIC_PREFIX
import com.example.novastream.util.MAX_DIAGNOSTIC_TEXT
import com.example.novastream.util.NavigationDecision
import com.example.novastream.util.allowsSubFrameLoad
import com.example.novastream.util.appendDiagnostic
import com.example.novastream.util.canOpenSecurePopup
import com.example.novastream.util.classifyHttpStatus
import com.example.novastream.util.decideNavigation
import com.example.novastream.util.diagnosticAddress
import com.example.novastream.util.diagnosticNavigation
import com.example.novastream.util.isGoogleSignInUrl
import com.example.novastream.util.scrubDiagnosticText

/** Pourquoi la page n'a pas pu s'afficher (écran plein). Le texte vu par l'utilisateur est choisi par l'interface. */
enum class BrowserError { NETWORK, SECURITY }

/** Information affichée en bandeau au-dessus de la page, sans la cacher (contrairement à [BrowserError]). */
sealed interface BrowserNotice {
    /** La page affichée a répondu par une erreur HTTP : son contenu reste visible et utilisable. */
    data class Http(val code: Int, val host: String) : BrowserNotice

    /** Google refuse les connexions dans un navigateur intégré ; [siteUrl] est la page du site qui proposait « Continuer avec Google ». */
    data class GoogleSignIn(val siteUrl: String?) : BrowserNotice

    /** Le moteur Web du téléphone (Android System WebView) est ancien. */
    data class OldEngine(val major: Int) : BrowserNotice
}

/** État observable d'un navigateur intégré : adresse, avancement, historique, erreur. */
class BrowserState {
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var error by mutableStateOf<BrowserError?>(null)

    /** Détail technique de l'erreur (par exemple net::ERR_NAME_NOT_RESOLVED), montré en petit sous le message : il aide à comprendre ce qui échoue. */
    var errorDetail by mutableStateOf("")

    /**
     * Diagnostics temporaires Facebook : adresses sans paramètres, statuts, messages JS expurgés. Les 20 premières lignes
     * (souvent la cause) et les 40 dernières sont gardées.
     */
    var diagnostics by mutableStateOf(listOf<String>())
    fun recordDiagnostic(message: String) {
        diagnostics = appendDiagnostic(diagnostics, message)
        Log.w("NovaWebView", message.take(MAX_DIAGNOSTIC_TEXT))
    }

    /** Nombre de fois où le processus de rendu de la page est mort (page blanche possible) et ce qu'Android en dit. */
    var renderGoneCount by mutableIntStateOf(0)
    var renderGoneInfo by mutableStateOf("")

    /** Bandeau d'information de la page affichée (erreur HTTP, connexion Google refusée), ou null. */
    var notice by mutableStateOf<BrowserNotice?>(null)

    /** Dernière page qui n'était pas une page de connexion Google : celle qu'on propose d'ouvrir dans le navigateur du téléphone. */
    var lastSiteUrl: String? = null

    /** Fenêtre secondaire ouverte par la page (connexion Facebook, Apple, GitHub…), ou null. Voir [BrowserPopup]. */
    var popup by mutableStateOf<BrowserPopup?>(null)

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
private val FACEBOOK_DIAGNOSTIC_DOMAINS = setOf(
    "facebook.com", "fb.com", "fb.watch", "fbcdn.net", "fbsbx.com", "fbsbx.net", "messenger.com", "m.me"
)

private fun isFacebookDiagnosticUrl(rawUrl: String?): Boolean {
    val host = runCatching { Uri.parse(rawUrl).host?.lowercase()?.removeSuffix(".") }.getOrNull() ?: return false
    return FACEBOOK_DIAGNOSTIC_DOMAINS.any { host == it || host.endsWith(".$it") }
}

private fun safeDiagnosticMessage(raw: String): String {
    val secrets = Regex("(?i)(access_token|auth_token|token|session|fb_dtsg|jazoest|oauth_token|code|state)=([^&\\s]+)")
    val redacted = secrets.replace(raw) { "${it.groupValues[1]}=[redacted]" }
    return Regex("https?://[^\\s\\\"'<>]+", RegexOption.IGNORE_CASE).replace(redacted) { match ->
        val uri = Uri.parse(match.value)
        (uri.host ?: "url") + uri.path.orEmpty()
    }.take(MAX_DIAGNOSTIC_TEXT)
}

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

/** Sélecteur de fichiers de la page en attente de réponse (un seul à la fois). */
private class FileChooserHolder {
    var pending: ValueCallback<Array<Uri>>? = null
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
 * [allowPopups] : navigateur intégré seulement. Les fenêtres demandées par un geste de la personne depuis une page https
 * s'ouvrent : fenêtre visible reliée à la page pour les connexions ([BrowserState.popup]), ou adresse chargée dans la page
 * pour un lien target=_blank. Sans cela (onglet Shorts), toute demande de fenêtre est refusée.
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
    allowPopups: Boolean = false,
    onExternalLink: (String) -> Unit = {},
    onDownloadBlocked: () -> Unit = {},
    downloads: DownloadHooks? = null
) {
    val externalLink by rememberUpdatedState(onExternalLink)
    val downloadBlocked by rememberUpdatedState(onDownloadBlocked)
    val downloadHooks by rememberUpdatedState(downloads)

    // Une page qui passe en arrière-plan n'a pas à continuer à jouer du son ; ses cookies sont écrits sur le disque
    // (sinon une session ouverte peut être perdue si Android arrête l'application).
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        state.webView?.onPause()
        state.popup?.webView?.onPause()
        CookieManager.getInstance().flush()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        state.webView?.onResume()
        state.popup?.webView?.onResume()
    }

    // Envoi de fichiers (photo de profil, publication…) : sans ce sélecteur, les boutons « Choisir un fichier » restent sans effet.
    val chooser = remember { FileChooserHolder() }
    val chooserLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = chooser.pending
        chooser.pending = null
        callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
    }
    DisposableEffect(chooser) {
        onDispose {
            // Une page ne doit pas rester en attente d'un sélecteur disparu.
            chooser.pending?.onReceiveValue(null)
            chooser.pending = null
        }
    }

    key(state.webViewGeneration) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                val web = this
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    // Les sites modernes utilisent target=_blank et window.open pour OAuth et les connexions. Une fenêtre n'est jamais
                    // ouverte sans geste de la personne (réglage à faux) ; les demandes sont filtrées dans onCreateWindow.
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(allowPopups)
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
                // dans leurs redirections et fenêtres d'authentification (Chrome les accepte ; Android les refuse par défaut dans un WebView).
                // Le réglage est limité à ce WebView.
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(web, true)
                }
                val activeUserAgent = settings.userAgentString.orEmpty()
                val engineVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WebView.getCurrentWebViewPackage()?.versionName ?: "inconnue"
                } else "version Android non exposée"
                val userAgentDiagnostic = "Moteur Web $engineVersion · marqueur ; wv=${activeUserAgent.contains("; wv", ignoreCase = true)} · UA natif conservé"
                // Diagnostic passif (facebook.com seulement) : pile d'appels des erreurs de la page et fichiers non chargés.
                installFacebookDiagnostics(web)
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

                // Diagnostic Facebook : instant du début de chargement, pour dater le premier affichage et la fin.
                var diagnosticStartedAt = 0L
                var lastHistoryAddress = ""
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val req = request ?: return true
                        val target = req.url.toString()
                        val watched = isFacebookDiagnosticUrl(target) || isFacebookDiagnosticUrl(view?.url)
                        // Sous-cadres (iframes) : on ne bloque que ce qui est interdit (voir allowsSubFrameLoad), on ne redirige jamais la page.
                        if (!req.isForMainFrame) {
                            val allowed = allowsSubFrameLoad(target)
                            if (!allowed && watched) state.recordDiagnostic("Cadre REFUSÉ · ${diagnosticNavigation(target)}")
                            return !allowed
                        }
                        val decision = decideNavigation(target)
                        if (watched) {
                            // Diagnostic : si NovaStream refuse ici une navigation dont Facebook a besoin (passage vers une application…), elle apparaît.
                            val outcome = when (decision) {
                                NavigationDecision.Load -> "chargée"
                                is NavigationDecision.Upgrade -> "passée en https"
                                is NavigationDecision.External -> "confiée à une autre application"
                                NavigationDecision.Block -> "REFUSÉE"
                            }
                            val gesture = if (req.hasGesture()) " · geste" else ""
                            val redirect = if (req.isRedirect) " · redirection" else ""
                            state.recordDiagnostic("Navigation · ${diagnosticNavigation(target)} · $outcome$gesture$redirect")
                        }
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
                        val facebookPage = isFacebookDiagnosticUrl(url)
                        // Une redirection (www → m…) enchaîne des départs rapprochés : on garde alors les lignes pour voir toute la chaîne.
                        val sameChain = facebookPage && diagnosticStartedAt != 0L && SystemClock.elapsedRealtime() - diagnosticStartedAt < 8000L
                        if (!sameChain) {
                            state.diagnostics = emptyList()
                            lastHistoryAddress = ""
                        }
                        if (facebookPage) {
                            if (!sameChain) {
                                diagnosticStartedAt = SystemClock.elapsedRealtime()
                                state.recordDiagnostic(userAgentDiagnostic)
                            }
                            state.recordDiagnostic("Début chargement · ${Uri.parse(url).host} · +${SystemClock.elapsedRealtime() - diagnosticStartedAt} ms")
                        }
                        state.loading = true
                        state.error = null
                        state.errorDetail = ""
                        state.pageFiles = 0
                        state.pageButtons = 0
                        if (url != null) {
                            state.url = url
                            // Google refuse ses pages de connexion dans un navigateur intégré : on l'explique, sans rien cacher.
                            if (isGoogleSignInUrl(url)) {
                                state.notice = BrowserNotice.GoogleSignIn(state.lastSiteUrl)
                            } else {
                                state.notice = null
                                state.lastSiteUrl = url
                            }
                        }
                    }

                    // Premier affichage de la page : le script du bouton se lance déjà, sans attendre la fin du chargement.
                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                        if (isFacebookDiagnosticUrl(url)) {
                            // Si cette ligne manque dans le diagnostic, le moteur n'a jamais dessiné la page.
                            state.recordDiagnostic("Premier affichage · ${diagnosticAddress(url)} · +${SystemClock.elapsedRealtime() - diagnosticStartedAt} ms")
                        }
                        injectDownloadButtons(view, url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        state.loading = false
                        if (isFacebookDiagnosticUrl(url)) {
                            state.recordDiagnostic("Fin chargement · ${Uri.parse(url).host} · progression=${view?.progress ?: 0}% · +${SystemClock.elapsedRealtime() - diagnosticStartedAt} ms")
                        }
                        if (view != null && isFacebookDiagnosticUrl(url)) {
                            // « Blanche » veut-elle dire « vide » (0 élément) ou « présente mais invisible » ? Trois mesures, chacune
                            // avec le contenu (« Page ») et ce qui est réellement affiché (« Vue »).
                            view.postDelayed({ if (state.webView === view) probeFacebookPage(view, state, "1,5 s") }, 1500L)
                            view.postDelayed({ if (state.webView === view) probeFacebookPage(view, state, "4 s") }, 4000L)
                            view.postDelayed({ if (state.webView === view) probeFacebookPage(view, state, "10 s") }, 10000L)
                        }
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
                        if (url != null && isFacebookDiagnosticUrl(url)) {
                            // Les changements d'adresse faits par la page elle-même (sans rechargement) ne passent pas par onPageStarted.
                            val address = diagnosticAddress(url)
                            if (address != lastHistoryAddress) {
                                lastHistoryAddress = address
                                state.recordDiagnostic("Adresse · $address")
                            }
                        }
                        state.canGoBack = view?.canGoBack() == true
                        state.canGoForward = view?.canGoForward() == true
                    }

                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        val failedRequest = request
                        if (failedRequest != null && (isFacebookDiagnosticUrl(view?.url) || isFacebookDiagnosticUrl(failedRequest.url.toString()))) {
                            val kind = if (failedRequest.isForMainFrame) "page" else "ressource"
                            state.recordDiagnostic("Réseau $kind · ${diagnosticAddress(failedRequest.url.toString())} · ${error?.errorCode ?: "?"} · ${error?.description ?: "erreur"}")
                        }
                        if (request?.isForMainFrame == true) {
                            state.loading = false
                            state.error = BrowserError.NETWORK
                            state.errorDetail = error?.let { "${it.description} (${it.errorCode})" }.orEmpty()
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        // Les erreurs HTTP de ressources secondaires sont normales (images, scripts, publicités). Pour la page
                        // principale, un bandeau l'explique (code, action possible) mais la page reste affichée : elle peut être
                        // lisible malgré le code (page de vérification, de connexion, 404 illustrée).
                        val req = request ?: return
                        val response = errorResponse ?: return
                        if (isFacebookDiagnosticUrl(view?.url) || isFacebookDiagnosticUrl(req.url.toString())) {
                            val kind = if (req.isForMainFrame) "page" else "ressource"
                            state.recordDiagnostic("HTTP ${response.statusCode} $kind · ${diagnosticAddress(req.url.toString())} · ${response.mimeType ?: "MIME inconnu"}")
                        }
                        if (!req.isForMainFrame) return
                        if (isGoogleSignInUrl(req.url.toString())) return // l'avis « Google » est déjà posé
                        if (classifyHttpStatus(response.statusCode) != null) {
                            state.notice = BrowserNotice.Http(response.statusCode, req.url.host.orEmpty())
                        }
                    }

                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                        if (isFacebookDiagnosticUrl(view?.url) || isFacebookDiagnosticUrl(error?.url)) {
                            state.recordDiagnostic("SSL refusé · ${runCatching { Uri.parse(error?.url).host }.getOrNull() ?: "hôte inconnu"} · ${error?.primaryError ?: "erreur inconnue"}")
                        }
                        handler?.cancel() // jamais de « continuer quand même »
                        if (error?.url == view?.url) {
                            state.loading = false
                            state.error = BrowserError.SECURITY
                        }
                    }

                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        // Diagnostic : un processus de rendu tué (mémoire, plantage) donne aussi une page blanche.
                        state.renderGoneCount += 1
                        state.renderGoneInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            "plantage=${detail?.didCrash()} priorité=${detail?.rendererPriorityAtExit()}"
                        } else {
                            "détail indisponible"
                        }
                        val failedView = view ?: return true
                        // Android interdit de réutiliser une WebView dont le processus de rendu est mort.
                        (failedView.parent as? ViewGroup)?.removeView(failedView)
                        failedView.removeJavascriptInterface(DOWNLOAD_BRIDGE_NAME)
                        failedView.destroy()
                        if (state.webView === failedView) {
                            state.popup?.close()
                            state.webView = null
                            state.loading = false
                            state.progress = 0
                            state.canGoBack = false
                            state.canGoForward = false
                            state.error = null
                            state.notice = null
                            // La nouvelle instance rechargera l'adresse courante mémorisée dans state.url.
                            state.webViewGeneration += 1
                        }
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    /**
                     * Fenêtres demandées par la page (window.open, target=_blank). Android les ignore si l'application ne fournit
                     * pas onCreateWindow. Règles : navigateur intégré seulement, page https, geste de la personne (jamais de
                     * publicité surgissante), une seule fenêtre secondaire à la fois.
                     *  - window.open avec dimensions (isDialog) : fenêtre visible, reliée à la page (window.opener), qu'elle ferme avec
                     *    window.close() : c'est ce qu'exigent les connexions « Continuer avec Facebook / Apple / GitHub ».
                     *  - lien target=_blank ou window.open sans dimensions : l'adresse se charge dans la page principale.
                     */
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        if (!allowPopups) return false
                        val source = view ?: return false
                        val message = resultMsg ?: return false
                        val transport = message.obj as? WebView.WebViewTransport ?: return false
                        if (!canOpenSecurePopup(source.url, isUserGesture)) return false
                        if (!isDialog) return openWindowInSource(source, transport, message) { externalLink(it) }
                        if (state.popup != null) return false
                        val popup = createBrowserPopup(
                            context = source.context,
                            openerUrl = source.url,
                            externalLink = { externalLink(it) },
                            onClosed = { closed -> if (state.popup === closed) state.popup = null }
                        )
                        state.popup = popup
                        transport.webView = popup.webView
                        message.sendToTarget()
                        return true
                    }

                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        state.progress = newProgress
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: WebChromeClient.FileChooserParams?
                    ): Boolean {
                        val callback = filePathCallback ?: return false
                        val params = fileChooserParams ?: return false
                        // Un seul sélecteur à la fois : l'ancien est annulé, sinon la page ne pourrait plus en ouvrir.
                        chooser.pending?.onReceiveValue(null)
                        chooser.pending = null
                        val intent = try {
                            params.createIntent()
                        } catch (unavailable: Exception) {
                            return false
                        }
                        chooser.pending = callback
                        try {
                            chooserLauncher.launch(intent)
                        } catch (missing: ActivityNotFoundException) {
                            chooser.pending = null
                            callback.onReceiveValue(null)
                        }
                        return true
                    }

                    // Message de secours du bouton de téléchargement quand le pont n'est pas disponible (même confiance que le pont).
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        val console = consoleMessage
                        if (console != null && (isFacebookDiagnosticUrl(web.url) || isFacebookDiagnosticUrl(console.sourceId()))) {
                            val raw = console.message().orEmpty()
                            if (raw.startsWith(DIAGNOSTIC_PREFIX)) {
                                // Note du script de diagnostic passif : pile d'appels d'une erreur de la page, ou fichier non chargé.
                                state.recordDiagnostic("Pile · " + scrubDiagnosticText(raw.removePrefix(DIAGNOSTIC_PREFIX)))
                                return true
                            }
                            val level = console.messageLevel().name
                            if (console.messageLevel() == ConsoleMessage.MessageLevel.ERROR || console.messageLevel() == ConsoleMessage.MessageLevel.WARNING) {
                                // Adresse complète du script (sans paramètres) : elle permet de retrouver la ligne fautive dans son fichier.
                                state.recordDiagnostic("JS $level · ${diagnosticAddress(console.sourceId())}:${console.lineNumber()} · ${safeDiagnosticMessage(raw)}")
                            }
                        }
                        val text = console?.message()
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
                state.popup?.close()
                state.webView = null
                webView.stopLoading()
                webView.removeJavascriptInterface(DOWNLOAD_BRIDGE_NAME)
                webView.destroy()
                CookieManager.getInstance().flush()
            }
        }
    )
    }
}
