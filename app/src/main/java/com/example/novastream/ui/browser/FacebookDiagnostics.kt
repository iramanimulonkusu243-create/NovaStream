package com.example.novastream.ui.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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

/** Ajoute au diagnostic le nombre d'éléments de la page affichée ([label] : le moment de la mesure). */
internal fun probeFacebookPage(view: WebView, state: BrowserState, label: String) {
    view.evaluateJavascript(DOM_PROBE_SCRIPT) { result ->
        state.recordDiagnostic("Page ($label) · " + tidyJsResult(result))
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
 * Plein cadre sous la barre du haut : un WebView « nu » (JavaScript et stockage des sites, rien d'autre : ni scripts, ni pont,
 * ni fenêtres multiples, ni réglage de cookies) qui charge Facebook. Si Facebook s'affiche ici mais pas dans le navigateur de
 * NovaStream, un réglage de l'application est en cause ; s'il reste blanc ici aussi, la cause est hors de l'application.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun BareWebViewTest(url: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onClose)
    var probe by remember { mutableStateOf("mesure dans 5 s…") }
    val holder = remember { arrayOfNulls<WebView>(1) }
    LaunchedEffect(Unit) {
        delay(5000L)
        holder[0]?.evaluateJavascript(DOM_PROBE_SCRIPT) { result -> probe = "5 s · " + tidyJsResult(result) }
        delay(6000L)
        holder[0]?.evaluateJavascript(DOM_PROBE_SCRIPT) { result -> probe = "11 s · " + tidyJsResult(result) }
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
        Text("Page : $probe", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = WebViewClient()
                    holder[0] = this
                    loadUrl(url)
                }
            },
            onRelease = { view ->
                holder[0] = null
                view.stopLoading()
                view.destroy()
            }
        )
    }
}
