package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.novastream.R
import com.example.novastream.util.NavigationDecision
import com.example.novastream.util.allowsSubFrameLoad
import com.example.novastream.util.classifyHttpStatus
import com.example.novastream.util.decideNavigation
import com.example.novastream.util.isGoogleSignInUrl

/**
 * Fenêtre secondaire ouverte par une page avec window.open(…) et des dimensions (connexion Facebook, Apple, GitHub,
 * partage…). Elle s'affiche par-dessus le navigateur et reste reliée à la page qui l'a ouverte (window.opener,
 * postMessage), ce que ces connexions exigent pour se terminer. La page la ferme avec window.close(), ou la personne
 * avec la croix. Une seule à la fois.
 */
class BrowserPopup internal constructor(
    val webView: WebView,
    /** Page qui a ouvert la fenêtre : celle qu'on propose d'ouvrir dans le navigateur du téléphone. */
    val openerUrl: String?,
    private val onClosed: (BrowserPopup) -> Unit
) {
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var loading by mutableStateOf(true)
    var error by mutableStateOf<BrowserError?>(null)
    var errorDetail by mutableStateOf("")
    var notice by mutableStateOf<BrowserNotice?>(null)
    private var closed = false

    /** Ferme la fenêtre et libère son WebView. Sans effet si elle est déjà fermée. */
    fun close() {
        if (closed) return
        closed = true
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.destroy()
        onClosed(this)
    }
}

/**
 * Crée la fenêtre secondaire et son WebView (à relier à la page avec WebViewTransport). Mêmes règles de sécurité que le
 * navigateur : https seulement, ni fichiers de l'app ni contenu mixte, aucun certificat invalide, pas de pont de
 * téléchargement. Les cookies tiers sont permis, comme dans la page principale : les connexions en dépendent.
 */
@SuppressLint("SetJavaScriptEnabled")
internal fun createBrowserPopup(
    context: Context,
    openerUrl: String?,
    externalLink: (String) -> Unit,
    onClosed: (BrowserPopup) -> Unit
): BrowserPopup {
    val web = WebView(context)
    val popup = BrowserPopup(web, openerUrl, onClosed)
    web.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        setGeolocationEnabled(false)
        useWideViewPort = true
        loadWithOverviewMode = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

    web.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val req = request ?: return true
            val target = req.url.toString()
            if (!req.isForMainFrame) return !allowsSubFrameLoad(target)
            return when (val decision = decideNavigation(target)) {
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
            popup.loading = true
            popup.error = null
            popup.errorDetail = ""
            if (url != null) {
                popup.url = url
                popup.notice = if (isGoogleSignInUrl(url)) BrowserNotice.GoogleSignIn(popup.openerUrl) else null
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            popup.loading = false
            if (url != null) popup.url = url
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (url != null) popup.url = url
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (request?.isForMainFrame == true) {
                popup.loading = false
                popup.error = BrowserError.NETWORK
                popup.errorDetail = error?.let { "${it.description} (${it.errorCode})" }.orEmpty()
            }
        }

        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
            val req = request ?: return
            val response = errorResponse ?: return
            if (!req.isForMainFrame) return
            if (isGoogleSignInUrl(req.url.toString())) return // l'avis « Google » est déjà posé
            if (classifyHttpStatus(response.statusCode) != null) {
                popup.notice = BrowserNotice.Http(response.statusCode, req.url.host.orEmpty())
            }
        }

        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
            handler?.cancel() // jamais de « continuer quand même »
            if (error?.url == view?.url) {
                popup.loading = false
                popup.error = BrowserError.SECURITY
            }
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            // Une WebView dont le processus de rendu est mort ne peut plus servir : on ferme la fenêtre.
            popup.close()
            return true
        }
    }

    web.webChromeClient = object : WebChromeClient() {
        override fun onCloseWindow(window: WebView?) {
            popup.close()
        }

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            popup.progress = newProgress
        }
    }
    return popup
}

/**
 * Fenêtre « onglet » (lien target=_blank, window.open sans dimensions) : l'adresse s'ouvre dans la page principale, après
 * les mêmes vérifications de sécurité, et la fenêtre temporaire (jamais affichée) est libérée. Renvoie faux si la fenêtre
 * n'a pas pu être créée.
 */
internal fun openWindowInSource(
    source: WebView,
    transport: WebView.WebViewTransport,
    message: Message,
    externalLink: (String) -> Unit
): Boolean {
    val container = source.parent as? ViewGroup ?: return false
    val handler = Handler(Looper.getMainLooper())
    val temp = WebView(source.context)
    temp.visibility = View.INVISIBLE
    temp.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(temp, true)

    var disposed = false
    fun dispose() {
        if (disposed) return
        disposed = true
        (temp.parent as? ViewGroup)?.removeView(temp)
        temp.stopLoading()
        temp.destroy()
    }
    // Détruire une WebView dans l'un de ses propres rappels est déconseillé : on le fait juste après.
    fun disposeSoon() {
        handler.post { dispose() }
    }

    temp.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val req = request ?: return true
            if (!req.isForMainFrame) return !allowsSubFrameLoad(req.url.toString())
            val raw = req.url.toString()
            when (val decision = decideNavigation(raw)) {
                NavigationDecision.Load -> source.loadUrl(raw.trim())
                is NavigationDecision.Upgrade -> source.loadUrl(decision.httpsUrl)
                is NavigationDecision.External -> externalLink(decision.url)
                NavigationDecision.Block -> Unit
            }
            disposeSoon()
            return true
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            dispose()
            return true
        }
    }
    temp.webChromeClient = object : WebChromeClient() {
        override fun onCloseWindow(window: WebView?) {
            disposeSoon()
        }
    }
    container.addView(temp, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    transport.webView = temp
    message.sendToTarget()
    // Une fenêtre qui ne va nulle part ne reste pas en mémoire.
    handler.postDelayed({ dispose() }, TAB_WINDOW_LIFETIME_MS)
    return true
}

private const val TAB_WINDOW_LIFETIME_MS = 60_000L

/**
 * Affiche la [popup] sur tout l'écran du navigateur : adresse (cadenas), croix de fermeture, progression, bandeau
 * d'information et erreurs. Retour revient dans la fenêtre puis la ferme ; la page principale reste en dessous, intacte.
 */
@Composable
internal fun BrowserPopupOverlay(
    popup: BrowserPopup,
    onOpenInBrowser: (String?) -> Unit,
    onClearSiteData: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Si l'écran disparaît avec la fenêtre ouverte, son WebView est libéré.
    DisposableEffect(popup) { onDispose { popup.close() } }
    BackHandler { if (popup.webView.canGoBack()) popup.webView.goBack() else popup.close() }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val secure = popup.url.startsWith("https://", ignoreCase = true)
                    Icon(
                        if (secure) Icons.Filled.Lock else Icons.Filled.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = popup.url.removePrefix("https://").substringBefore('/').substringBefore('?'),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = popup::close) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.browser_popup_close))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp)) {
                if (popup.loading) {
                    LinearProgressIndicator(
                        progress = { (popup.progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            val notice = popup.notice
            if (notice != null) {
                BrowserNoticeBar(
                    notice = notice,
                    onDismiss = { popup.notice = null },
                    onRetry = {
                        popup.notice = null
                        popup.webView.reload()
                    },
                    onOpenInBrowser = { address ->
                        onOpenInBrowser(address ?: popup.url)
                        // Dans le navigateur du téléphone, la connexion se refait : cette fenêtre n'a plus de raison d'être.
                        popup.close()
                    },
                    onClearSiteData = {
                        onClearSiteData(popup.url)
                        popup.notice = null
                        popup.webView.reload()
                    },
                    onUpdateEngine = {}
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = { popup.webView }, modifier = Modifier.fillMaxSize())
                val error = popup.error
                if (error != null) {
                    BrowserErrorOverlay(
                        error = error,
                        detail = popup.errorDetail,
                        onRetry = {
                            popup.error = null
                            popup.webView.reload()
                        }
                    )
                }
            }
        }
    }
}
