package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.novastream.util.diagnosticAddress
import com.example.novastream.util.tidyJsResult
import kotlinx.coroutines.delay

// Diagnostic provisoire de Facebook dans le navigateur intégré. Il n'est pas fait pour être fusionné tel quel : il sert à
// savoir POURQUOI la page reste blanche. Rien n'est envoyé nulle part ; les lignes ne sortent du téléphone que si la
// personne appuie sur « Copier », et elles ne contiennent jamais de paramètres d'adresse (voir util/Diagnostics.kt).

/**
 * Script passif, lancé au début de chaque page de facebook.com : il ne modifie rien dans la page, il note seulement les
 * erreurs qu'elle rencontre avec leur pile d'appels (adresse complète du script, ligne, colonne) et les fichiers qui n'ont
 * pas pu se charger. Les notes passent par la console de la page, lue dans [NovaWebView].
 */
internal const val FACEBOOK_DIAGNOSTIC_SCRIPT: String = """
(function () {
  try {
    if (window.__novaDiag) { return; }
    window.__novaDiag = true;
    var nativeError = console.error;
    function say(kind, text) {
      try { nativeError.call(console, 'NOVA_DIAG|' + kind + '|' + String(text).slice(0, 1200)); } catch (ignored) { }
    }
    window.addEventListener('error', function (event) {
      try {
        var target = event && event.target;
        if (target && target !== window && target.tagName) {
          if (target.tagName === 'SCRIPT' || target.tagName === 'LINK') {
            say('ressource', target.tagName + ' ' + (target.src || target.href || ''));
          }
          return;
        }
        var stack = (event.error && event.error.stack) ? String(event.error.stack) : '';
        say('erreur', (event.message || '') + ' | ' + (event.filename || '') + ':' + (event.lineno || 0) + ':' + (event.colno || 0) + ' | ' + stack);
      } catch (ignored) { }
    }, true);
    window.addEventListener('unhandledrejection', function (event) {
      try {
        var reason = event && event.reason;
        say('promesse', (reason && reason.stack) ? reason.stack : reason);
      } catch (ignored) { }
    });
  } catch (ignored) { }
})();
"""

/** Lit l'état de la page : « blanche » veut-il dire « vide » ou « présente mais invisible » ? */
internal const val DOM_PROBE_SCRIPT: String = """
(function () {
  try {
    var body = document.body;
    return JSON.stringify({
      etat: document.readyState,
      elements: body ? body.getElementsByTagName('*').length : -1,
      html: document.documentElement ? document.documentElement.outerHTML.length : -1,
      titre: String(document.title || '').slice(0, 40)
    });
  } catch (error) { return 'erreur ' + error.message; }
})()
"""

/**
 * Lit ce qui est réellement affiché : taille et visibilité du corps de la page, premiers éléments, élément au centre de
 * l'écran, champs de saisie visibles. Il sert à distinguer « présente mais cachée » de « présente mais non dessinée ».
 * Aucun texte de la page n'est lu : seulement des tailles, des compteurs et des noms de balises ou de classes.
 */
internal const val VIEW_PROBE_SCRIPT: String = """
(function () {
  try {
    var d = document, b = d.body, h = d.documentElement;
    if (!b || !h) { return 'pas de corps'; }
    function box(el) {
      var r = el.getBoundingClientRect();
      return Math.round(r.left) + ',' + Math.round(r.top) + ' ' + Math.round(r.width) + 'x' + Math.round(r.height);
    }
    function look(el) {
      var s = getComputedStyle(el);
      return s.display + '/' + s.visibility + '/' + s.opacity;
    }
    function name(el) {
      var id = el.id ? '#' + String(el.id).slice(0, 24) : '';
      var cls = '';
      if (typeof el.className === 'string' && el.className.trim()) { cls = '.' + el.className.trim().split(/\s+/)[0].slice(0, 24); }
      return el.tagName + id + cls;
    }
    var w = window.innerWidth, v = window.innerHeight;
    var mid = d.elementFromPoint(w / 2, v / 2);
    var midText = 'aucun';
    if (mid) {
      var ms = getComputedStyle(mid);
      midText = name(mid) + ' ' + ms.position + ' ' + ms.backgroundColor + ' ' + look(mid);
    }
    var fields = d.querySelectorAll('input'), shown = 0;
    for (var i = 0; i < fields.length; i++) {
      var fr = fields[i].getBoundingClientRect();
      if (fr.width > 0 && fr.height > 0 && fields[i].type !== 'hidden') { shown++; }
    }
    var kids = [], skip = { SCRIPT: 1, STYLE: 1, LINK: 1, NOSCRIPT: 1 };
    for (var j = 0; j < b.children.length && kids.length < 4; j++) {
      var c = b.children[j];
      if (skip[c.tagName]) { continue; }
      kids.push(name(c) + ' ' + box(c) + ' ' + look(c));
    }
    var meta = d.querySelector('meta[name=viewport]');
    return JSON.stringify({
      vue: w + 'x' + v + '@' + window.devicePixelRatio,
      meta: meta ? String(meta.getAttribute('content') || '').slice(0, 60) : 'aucune',
      visible: d.visibilityState,
      corps: box(b) + ' ' + look(b),
      racine: box(h) + ' ' + look(h) + ' defil ' + h.scrollWidth + 'x' + h.scrollHeight,
      texte: String(b.innerText || '').length,
      champs: fields.length + '/' + shown,
      centre: midText,
      enfants: kids
    });
  } catch (error) { return 'erreur ' + error.message; }
})()
"""

/** Installe le script passif sur facebook.com seulement (aucun effet ailleurs). Sans WebView assez récent : rien, sans erreur. */
internal fun installFacebookDiagnostics(web: WebView) {
    try {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(
                web,
                FACEBOOK_DIAGNOSTIC_SCRIPT,
                setOf("https://*.facebook.com", "https://facebook.com")
            )
        }
    } catch (unsupported: Throwable) {
        // Pas de pile d'appels sur ce moteur Web : les autres lignes du diagnostic restent disponibles.
    }
}

/**
 * Ajoute au diagnostic deux mesures de la page ([label] : le moment de la mesure) : « Page » (le contenu : nombre d'éléments,
 * taille du code) et « Vue » (ce qui est réellement affiché : tailles, visibilité, élément au centre de l'écran).
 */
internal fun probeFacebookPage(view: WebView, state: BrowserState, label: String) {
    view.evaluateJavascript(DOM_PROBE_SCRIPT) { result ->
        state.recordDiagnostic("Page ($label) · " + tidyJsResult(result))
    }
    view.evaluateJavascript(VIEW_PROBE_SCRIPT) { result ->
        state.recordDiagnostic("Vue ($label) · " + tidyJsResult(result))
    }
}

private fun copyDiagnostic(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    manager?.setPrimaryClip(ClipData.newPlainText("Diagnostic NovaStream", text))
    Toast.makeText(context, "Diagnostic copié", Toast.LENGTH_SHORT).show()
}

/**
 * Encadré affiché en haut d'une page facebook.com : version du moteur Web, lignes de diagnostic (défilables) et deux boutons.
 * « Copier » met tout le texte dans le presse-papiers pour le coller dans la conversation ; « Test WebView nu » ouvre
 * Facebook dans un WebView sans aucun réglage ni script de NovaStream, pour savoir si la page blanche vient de l'application.
 */
@Composable
internal fun FacebookDiagnosticsPanel(
    state: BrowserState,
    engineLine: String,
    onBareTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(true) }
    Surface(
        modifier = modifier.padding(8.dp).fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Diagnostic Facebook (${state.diagnostics.size})",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Réduire" else "Détails") }
            }
            if (expanded) {
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    Text(engineLine, style = MaterialTheme.typography.labelSmall)
                    if (state.renderGoneCount > 0) {
                        Text(
                            "Processus de rendu arrêté ${state.renderGoneCount} fois · ${state.renderGoneInfo}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    state.diagnostics.forEach { line -> Text(line, style = MaterialTheme.typography.labelSmall) }
                }
                Row(Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            val report = buildString {
                                appendLine("NovaStream · diagnostic Facebook")
                                appendLine(engineLine)
                                appendLine("Agent : " + state.webView?.settings?.userAgentString.orEmpty())
                                appendLine("Page : " + diagnosticAddress(state.url))
                                if (state.renderGoneCount > 0) {
                                    appendLine("Processus de rendu arrêté ${state.renderGoneCount} fois · ${state.renderGoneInfo}")
                                }
                                state.diagnostics.forEach { appendLine(it) }
                            }
                            copyDiagnostic(context, report)
                        }
                    ) { Text("Copier") }
                    TextButton(onClick = onBareTest) { Text("Test WebView nu") }
                }
            }
        }
    }
}

/**
 * Reproduit les réglages que le navigateur de NovaStream applique en plus des réglages par défaut (hors scripts, pont et
 * fenêtres multiples), pour savoir si l'un d'eux change ce que Facebook affiche.
 */
private fun applyNovaStreamSettings(web: WebView) {
    val s = web.settings
    s.databaseEnabled = true
    s.allowFileAccess = false
    s.allowContentAccess = false
    s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    s.setGeolocationEnabled(false)
    s.setSupportZoom(true)
    s.builtInZoomControls = true
    s.displayZoomControls = false
    s.useWideViewPort = true
    s.loadWithOverviewMode = true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) s.safeBrowsingEnabled = true
    CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
}

/**
 * Plein cadre sous la barre du haut : un WebView « nu » (JavaScript et stockage des sites, rien d'autre : ni scripts, ni pont,
 * ni fenêtres multiples, ni réglage de cookies) qui charge Facebook. Si Facebook s'affiche ici mais pas dans le navigateur de
 * NovaStream, un réglage de l'application est en cause ; s'il reste blanc ici aussi, la cause est hors de l'application.
 *
 * Les mesures (début, premier affichage, fin, puis « Page » et « Vue » à 1,5 s, 5 s et 11 s) s'écrivent en haut et se copient
 * avec « Copier ». « Mode logiciel » recharge la page en dessin logiciel (sans carte graphique) pour écarter un défaut
 * d'affichage matériel. Le client de navigation ne fait que noter ces événements : il ne change aucun comportement.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun BareWebViewTest(startUrl: String, engineLine: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val lines = remember { mutableStateListOf<String>() }
    var software by remember { mutableStateOf(false) }
    var novaSettings by remember { mutableStateOf(false) }
    val holder = remember { arrayOfNulls<WebView>(1) }
    val startedAt = remember(software, novaSettings) { SystemClock.elapsedRealtime() }

    fun measure(label: String) {
        val view = holder[0] ?: return
        view.evaluateJavascript(DOM_PROBE_SCRIPT) { result -> lines.add("Page ($label) · " + tidyJsResult(result)) }
        view.evaluateJavascript(VIEW_PROBE_SCRIPT) { result -> lines.add("Vue ($label) · " + tidyJsResult(result)) }
    }
    LaunchedEffect(software, novaSettings) {
        delay(1500L)
        measure("1,5 s")
        delay(3500L)
        measure("5 s")
        delay(6000L)
        measure("11 s")
    }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Test WebView nu : aucun réglage ni script de NovaStream",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClose) { Text("Fermer") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = {
                    val report = buildString {
                        appendLine("NovaStream · test WebView nu (Facebook)")
                        appendLine(engineLine)
                        appendLine("Agent : " + holder[0]?.settings?.userAgentString.orEmpty())
                        appendLine("Mode logiciel : " + (if (software) "oui" else "non"))
                        appendLine("Réglages NovaStream : " + (if (novaSettings) "oui" else "non"))
                        lines.forEach { appendLine(it) }
                    }
                    copyDiagnostic(context, report)
                }
            ) { Text("Copier") }
            TextButton(
                onClick = {
                    lines.clear()
                    software = !software
                }
            ) { Text(if (software) "Mode logiciel : oui" else "Mode logiciel : non") }
            TextButton(
                onClick = {
                    lines.clear()
                    novaSettings = !novaSettings
                }
            ) { Text(if (novaSettings) "Réglages de NovaStream : oui" else "Réglages de NovaStream : non") }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            if (lines.isEmpty()) Text("Mesures à 1,5 s, 5 s et 11 s…", style = MaterialTheme.typography.labelSmall)
            lines.forEach { line -> Text(line, style = MaterialTheme.typography.labelSmall) }
        }
        key(software, novaSettings) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        if (software) setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        if (novaSettings) applyNovaStreamSettings(this)
                        webViewClient = object : WebViewClient() {
                            private fun since(): String = "+" + (SystemClock.elapsedRealtime() - startedAt) + " ms"

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                lines.add("Début · ${diagnosticAddress(url)} · ${since()}")
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                lines.add("Premier affichage · ${diagnosticAddress(url)} · ${since()}")
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                lines.add("Fin · ${diagnosticAddress(url)} · ${since()} · progression=${view?.progress ?: 0}%")
                            }

                            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                val crash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "plantage=${detail?.didCrash()}" else "détail indisponible"
                                lines.add("Processus de rendu arrêté · $crash · ${since()}")
                                return true
                            }
                        }
                        holder[0] = this
                        loadUrl(startUrl)
                    }
                },
                onRelease = { view ->
                    if (holder[0] === view) holder[0] = null
                    try {
                        view.stopLoading()
                        view.destroy()
                    } catch (ignored: Throwable) {
                        // Un moteur de rendu déjà arrêté peut refuser ces appels : sans importance pour un test.
                    }
                }
            )
        }
    }
}
