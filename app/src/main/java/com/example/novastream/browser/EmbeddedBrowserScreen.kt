package com.example.novastream.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

fun isWebAddressInput(input: String): Boolean {
    val value = input.trim()
    if (value.isBlank() || value.any(Char::isWhitespace)) return false
    val candidate = if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(value)) value else "https://$value"
    val uri = runCatching { android.net.Uri.parse(candidate) }.getOrNull()
    return uri?.host?.contains(".") == true
}

fun resolveWebAddress(input: String): String {
    val value = input.trim()
    if (value.isBlank()) return "https://www.google.com/"
    val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(value)
    val candidate = if (hasScheme) value else "https://$value"
    val parsed = runCatching { android.net.Uri.parse(candidate) }.getOrNull()
    val looksLikeDomain = parsed?.host?.contains(".") == true &&
        !parsed.host.orEmpty().contains(" ")
    return if (looksLikeDomain) candidate
    else "https://www.google.com/search?q=" + android.net.Uri.encode(value)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedBrowserScreen(
    initialUrl: String,
    onClose: () -> Unit
) {
    var address by remember(initialUrl) { mutableStateOf(initialUrl) }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var pageTitle by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(false) }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F4F6))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = Color(0xFF17171B))
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Recherchez ou entrez une URL") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    val target = resolveWebAddress(address)
                    currentUrl = target
                    webView?.loadUrl(target)
                })
            )
            IconButton(onClick = {
                val target = resolveWebAddress(address)
                currentUrl = target
                webView?.loadUrl(target)
            }) {
                Icon(Icons.Filled.Search, contentDescription = "Ouvrir", tint = Color(0xFF17171B))
            }
        }
        if (loading) Text("Chargement…", color = Color(0xFF62626B), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            return false
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            url?.let { currentUrl = it; address = it }
                            loading = true
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            super.onPageFinished(view, url)
                            url?.let { currentUrl = it; address = it }
                            pageTitle = view.title.orEmpty()
                            loading = false
                        }
                    }
                    layoutParams = ViewGroup.LayoutParams(-1, -1)
                    webView = this
                    loadUrl(initialUrl)
                }
            },
            update = { view ->
                if (view.url != currentUrl && currentUrl.isNotBlank()) view.loadUrl(currentUrl)
            }
        )
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (webView?.canGoBack() == true) webView?.goBack() }, enabled = webView?.canGoBack() == true) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Précédent")
            }
            IconButton(onClick = { if (webView?.canGoForward() == true) webView?.goForward() }, enabled = webView?.canGoForward() == true) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "Suivant")
            }
            IconButton(onClick = { webView?.reload() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Actualiser")
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }
}
